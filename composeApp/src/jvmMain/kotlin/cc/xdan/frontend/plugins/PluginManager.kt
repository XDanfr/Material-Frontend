package cc.xdan.frontend.plugins

import cc.xdan.frontend.data.AppJson
import cc.xdan.frontend.data.AppPaths
import cc.xdan.frontend.data.HostOs
import cc.xdan.frontend.emulators.EmulatorCatalog
import cc.xdan.frontend.emulators.EmulatorDef
import cc.xdan.frontend.emulators.Launchers
import cc.xdan.frontend.model.CustomSystem
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.model.Settings
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.ServiceLoader
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class ResolvedGameAction(
    val pluginId: String,
    val pluginName: String,
    val id: String,
    val label: String,
    val run: () -> Unit,
)

enum class PluginStatus { ACTIVE, DISABLED, PENDING_APPROVAL, MODIFIED, ERROR }

data class LoadedPlugin(
    val dir: File,
    val manifest: PluginManifest,
    val enabled: Boolean,
    val status: PluginStatus = if (enabled) PluginStatus.ACTIVE else PluginStatus.DISABLED,
    val error: String? = null,
    val warnings: List<String> = emptyList(),
    val jarEntryCount: Int = 0,
    val hasJar: Boolean = false,
    val contentHash: String = "",
    val requiresApproval: Boolean = false,
) {
    /** Plain-language capability labels derived purely from manifest + JAR presence (truthful in every state). */
    val capabilities: List<String>
        get() = buildList {
            val hasCommands = manifest.actions.any { it.command.isNotEmpty() } ||
                manifest.hooks.beforeLaunch.any { it.command.isNotEmpty() } ||
                manifest.hooks.afterExit.any { it.command.isNotEmpty() }
            val hasHooks = manifest.hooks.beforeLaunch.isNotEmpty() || manifest.hooks.afterExit.isNotEmpty()
            val hasUrls = manifest.actions.any { !it.url.isNullOrBlank() } ||
                manifest.hooks.beforeLaunch.any { !it.url.isNullOrBlank() } ||
                manifest.hooks.afterExit.any { !it.url.isNullOrBlank() }
            val hasSystemsOrEmus = manifest.platforms.isNotEmpty() || manifest.emulators.isNotEmpty()
            val usesSecrets = PluginManager.referencesSecretSetting(manifest)

            if (hasJar) add(CAP_JVM_CODE)
            if (hasCommands) add(CAP_COMMANDS)
            if (hasHooks) add(CAP_HOOKS)
            if (usesSecrets) add(CAP_SECRETS)
            if (hasUrls) add(CAP_URLS)
            if (hasSystemsOrEmus) add(CAP_EMULATORS)
            if (manifest.accents.isNotEmpty()) add("Adds ${manifest.accents.size} accent(s)")
        }

    companion object {
        const val CAP_COMMANDS = "Runs commands"
        const val CAP_HOOKS = "Runs on game launch/exit"
        const val CAP_JVM_CODE = "Loads JVM code (full access)"
        const val CAP_SECRETS = "Uses saved secrets"
        const val CAP_URLS = "Opens websites"
        const val CAP_EMULATORS = "Adds emulators/systems"

        fun isHighRiskCapability(cap: String): Boolean =
            cap == CAP_JVM_CODE || cap == CAP_COMMANDS || cap == CAP_HOOKS || cap == CAP_SECRETS
    }
}

/**
 * Discovers, validates, and loads Tier 1 (declarative JSON) and Tier 2 (JVM JAR) plugins
 * from [pluginsDir] (`<dataDir>/plugins/<plugin-id>/plugin.json`).
 *
 * Tier 2 JAR plugins load in a separate [URLClassLoader] for class separation and unloading —
 * this is **not** a security sandbox; approved JARs run with full JVM and user-account privileges.
 */
class PluginManager(
    private val pluginsDir: File = AppPaths.plugins,
    private val dataDir: File = AppPaths.root,
    private val http: HttpClient,
    private val scope: CoroutineScope,
    private val readSettings: () -> Settings,
    private val onToast: (String) -> Unit,
    private val hostOs: HostOs = HostOs.current,
    private val openUrl: (String) -> Unit = Launchers::openUri,
    private val onApprove: ((pluginId: String, hash: String) -> Unit)? = null,
    private val commandTimeoutSeconds: Long = 15L,
) {
    private data class ActiveJarRuntime(
        val pluginId: String,
        val pluginName: String,
        val classLoader: URLClassLoader,
        val context: PluginContext,
        val instances: List<FrontendPlugin>,
        val scrapers: List<PluginScraper>,
        val librarySources: List<PluginLibrarySource>,
        val gameActions: List<PluginGameActionHandler>,
        val lifecycleListeners: List<PluginLifecycleListener>,
    )

    private val _plugins = MutableStateFlow<List<LoadedPlugin>>(emptyList())
    val plugins: StateFlow<List<LoadedPlugin>> = _plugins.asStateFlow()

    private val _reloading = MutableStateFlow(false)
    val reloading: StateFlow<Boolean> = _reloading.asStateFlow()

    private val reloadInFlight = AtomicBoolean(false)
    private val reloadQueued = AtomicBoolean(false)
    private val pendingCallbacks = ConcurrentLinkedQueue<() -> Unit>()

    @Volatile private var activeJars: List<ActiveJarRuntime> = emptyList()

    /** Reloads plugins on [Dispatchers.IO] without blocking the UI thread. Coalesces concurrent calls. */
    fun reloadAsync(onDone: (() -> Unit)? = null) {
        if (onDone != null) pendingCallbacks.add(onDone)
        if (!reloadInFlight.compareAndSet(false, true)) {
            reloadQueued.set(true)
            return
        }
        _reloading.value = true
        scope.launch(Dispatchers.IO) {
            try {
                do {
                    reloadQueued.set(false)
                    runCatching { reload() }
                        .onFailure { System.err.println("Plugin reload failed: ${it.message}") }
                } while (reloadQueued.getAndSet(false))
            } finally {
                reloadInFlight.set(false)
                _reloading.value = false
                while (true) {
                    val cb = pendingCallbacks.poll() ?: break
                    runCatching { cb() }
                }
            }
        }
    }

    @Synchronized
    fun reload() {
        unloadJars()
        pluginsDir.mkdirs()

        val settings = readSettings()
        val disabled = settings.disabledPlugins
        val approved = settings.approvedPlugins
        val seenIds = mutableSetOf<String>()
        val discovered = mutableListOf<LoadedPlugin>()
        val newRuntimes = mutableListOf<ActiveJarRuntime>()

        val subdirs = pluginsDir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name.lowercase() }.orEmpty()
        for (dir in subdirs) {
            val manifestFile = File(dir, "plugin.json")
            if (!manifestFile.isFile) continue

            val dirHasAnyJar = dir.listFiles()?.any { it.extension.equals("jar", ignoreCase = true) } == true
            val manifest = runCatching {
                AppJson.decodeFromString(PluginManifest.serializer(), manifestFile.readText())
            }.getOrElse { err ->
                discovered += LoadedPlugin(
                    dir = dir,
                    manifest = PluginManifest(id = dir.name, name = dir.name, description = "Invalid plugin.json"),
                    enabled = false,
                    status = PluginStatus.ERROR,
                    error = err.message ?: "Failed to parse plugin.json",
                    hasJar = dirHasAnyJar,
                )
                continue
            }

            // ID & folder validation
            if (manifest.id.isBlank() || !PLUGIN_ID_REGEX.matches(manifest.id)) {
                discovered += LoadedPlugin(
                    dir = dir,
                    manifest = manifest.copy(id = dir.name),
                    enabled = false,
                    status = PluginStatus.ERROR,
                    error = "Invalid plugin id '${manifest.id}' (use lowercase letters, digits, '.', '-', '_'; max 64 chars)",
                    hasJar = manifest.jars.isNotEmpty() || dirHasAnyJar,
                )
                continue
            }
            if (manifest.id != dir.name) {
                discovered += LoadedPlugin(
                    dir = dir,
                    manifest = manifest,
                    enabled = false,
                    status = PluginStatus.ERROR,
                    error = "Plugin id '${manifest.id}' must match folder name '${dir.name}'",
                    hasJar = manifest.jars.isNotEmpty() || dirHasAnyJar,
                )
                continue
            }
            if (!seenIds.add(manifest.id)) {
                discovered += LoadedPlugin(
                    dir = dir,
                    manifest = manifest,
                    enabled = false,
                    status = PluginStatus.ERROR,
                    error = "Duplicate plugin id '${manifest.id}'",
                    hasJar = manifest.jars.isNotEmpty() || dirHasAnyJar,
                )
                continue
            }
            if (manifest.apiVersion !in 1..PLUGIN_API_VERSION) {
                discovered += LoadedPlugin(
                    dir = dir,
                    manifest = manifest,
                    enabled = false,
                    status = PluginStatus.ERROR,
                    error = "Requires plugin API v${manifest.apiVersion} (this build supports v1..v$PLUGIN_API_VERSION)",
                    hasJar = manifest.jars.isNotEmpty() || dirHasAnyJar,
                )
                continue
            }

            // JAR resolution with strict canonical path containment
            val (jarFiles, jarResolveError) = resolveJarFiles(dir, manifest)
            if (jarResolveError != null) {
                discovered += LoadedPlugin(
                    dir = dir,
                    manifest = manifest,
                    enabled = false,
                    status = PluginStatus.ERROR,
                    error = jarResolveError,
                    hasJar = manifest.jars.isNotEmpty() || jarFiles.isNotEmpty(),
                )
                continue
            }

            // Warnings for built-in platform/emulator collisions (built-ins always win)
            val warnings = buildList {
                manifest.platforms.forEach { p ->
                    if (p.id in Platforms.builtInIds) {
                        add("Platform '${p.id}' collides with a built-in system and will be ignored")
                    } else if (Platforms.normalize(p.id) in Platforms.builtInAliases) {
                        add("Platform alias '${p.id}' collides with a built-in alias; built-in wins")
                    }
                }
                manifest.emulators.forEach { e ->
                    if (e.id in EmulatorCatalog.builtInIds) {
                        add("Emulator '${e.id}' collides with a built-in emulator and will be ignored")
                    }
                }
            }

            val hasJar = jarFiles.isNotEmpty()
            val needsApproval = requiresApproval(manifest, jarFiles)
            val hash = computeContentHash(manifestFile, jarFiles)
            val approvedHash = approved[manifest.id]

            val status: PluginStatus
            val shouldLoad: Boolean
            when {
                needsApproval && approvedHash == null -> {
                    status = PluginStatus.PENDING_APPROVAL
                    shouldLoad = false
                }
                needsApproval && approvedHash != hash -> {
                    status = PluginStatus.MODIFIED
                    shouldLoad = false
                }
                manifest.id in disabled -> {
                    status = PluginStatus.DISABLED
                    shouldLoad = false
                }
                else -> {
                    status = PluginStatus.ACTIVE
                    shouldLoad = true
                }
            }

            var loadError: String? = null
            var jarCount = 0

            if (shouldLoad && jarFiles.isNotEmpty()) {
                var loader: URLClassLoader? = null
                val initialized = mutableListOf<FrontendPlugin>()
                try {
                    val urls = jarFiles.map { it.toURI().toURL() }.toTypedArray()
                    val createdLoader = URLClassLoader(urls, PluginManager::class.java.classLoader)
                    loader = createdLoader
                    val context = buildContext(manifest.id, dir)
                    val loaded = ServiceLoader.load(FrontendPlugin::class.java, createdLoader).toList()

                    // Validate provider IDs match manifest id (or <manifest.id>.<suffix>) and are unique.
                    val providerIds = mutableSetOf<String>()
                    for (instance in loaded) {
                        val pid = instance.id
                        if (pid != manifest.id && !pid.startsWith("${manifest.id}.")) {
                            throw IllegalStateException("JAR plugin id '$pid' does not match manifest id '${manifest.id}'")
                        }
                        if (!providerIds.add(pid)) {
                            throw IllegalStateException("Duplicate JAR plugin id '$pid'")
                        }
                    }

                    // Initialize each provider; clean up already-initialized ones on failure.
                    for (instance in loaded) {
                        instance.onLoad(context)
                        initialized += instance
                    }

                    // Snapshot SPI discovery calls at load time and guard each against plugin exceptions.
                    val scrapers = initialized.flatMap { plugin ->
                        runCatching { plugin.scrapers() }
                            .onFailure { System.err.println("Plugin scrapers() failed (${manifest.id}/${plugin.id}): ${it.message}") }
                            .getOrDefault(emptyList())
                    }
                    val sources = initialized.flatMap { plugin ->
                        runCatching { plugin.librarySources() }
                            .onFailure { System.err.println("Plugin librarySources() failed (${manifest.id}/${plugin.id}): ${it.message}") }
                            .getOrDefault(emptyList())
                    }
                    val actions = initialized.flatMap { plugin ->
                        runCatching { plugin.gameActions() }
                            .onFailure { System.err.println("Plugin gameActions() failed (${manifest.id}/${plugin.id}): ${it.message}") }
                            .getOrDefault(emptyList())
                    }
                    val listeners = initialized.flatMap { plugin ->
                        runCatching { plugin.lifecycleListeners() }
                            .onFailure { System.err.println("Plugin lifecycleListeners() failed (${manifest.id}/${plugin.id}): ${it.message}") }
                            .getOrDefault(emptyList())
                    }

                    jarCount = initialized.size
                    newRuntimes += ActiveJarRuntime(
                        pluginId = manifest.id,
                        pluginName = manifest.name,
                        classLoader = createdLoader,
                        context = context,
                        instances = initialized,
                        scrapers = scrapers,
                        librarySources = sources,
                        gameActions = actions,
                        lifecycleListeners = listeners,
                    )
                } catch (err: Throwable) {
                    initialized.asReversed().forEach { plugin -> runCatching { plugin.onUnload() } }
                    runCatching { loader?.close() }
                    loadError = "JVM plugin error: ${err.message ?: err::class.simpleName}"
                }
            }

            val finalStatus = if (loadError != null) PluginStatus.ERROR else status
            discovered += LoadedPlugin(
                dir = dir,
                manifest = manifest,
                enabled = shouldLoad && loadError == null,
                status = finalStatus,
                error = loadError,
                warnings = warnings,
                jarEntryCount = jarCount,
                hasJar = hasJar,
                contentHash = hash,
                requiresApproval = needsApproval,
            )
        }

        activeJars = newRuntimes
        _plugins.value = discovered
        syncRegistries(settings)
    }

    /** Approves the current manifest+JAR hash for [pluginId] and returns it, or null if not found. */
    fun hashFor(pluginId: String): String? =
        _plugins.value.firstOrNull { it.manifest.id == pluginId }?.contentHash?.takeIf { it.isNotBlank() }

    fun syncRegistries(settings: Settings = readSettings()) {
        Platforms.setCustom(settings.customSystems + contributedPlatforms())
        EmulatorCatalog.setPluginEmulators(contributedEmulators())
    }

    fun shutdown() {
        unloadJars()
    }

    private fun unloadJars() {
        val current = activeJars
        activeJars = emptyList()
        current.forEach { rt ->
            rt.instances.asReversed().forEach { plugin -> runCatching { plugin.onUnload() } }
            runCatching { rt.classLoader.close() }
        }
    }

    /** Resolves JAR files while enforcing canonical containment inside [dir]. */
    private fun resolveJarFiles(dir: File, manifest: PluginManifest): Pair<List<File>, String?> {
        val rootPath = dir.canonicalFile.toPath()
        if (manifest.jars.isNotEmpty()) {
            val resolved = mutableListOf<File>()
            for (raw in manifest.jars) {
                val candidate = File(dir, raw)
                val canonical = runCatching { candidate.canonicalFile }.getOrElse {
                    return emptyList<File>() to "Invalid JAR path '$raw'"
                }
                val targetPath = canonical.toPath()
                if (!targetPath.startsWith(rootPath) || targetPath == rootPath) {
                    return emptyList<File>() to "Blocked JAR path outside plugin folder: '$raw'"
                }
                if (!canonical.isFile || !canonical.extension.equals("jar", ignoreCase = true)) {
                    return emptyList<File>() to "Declared JAR not found: '$raw'"
                }
                resolved += canonical
            }
            return resolved to null
        }

        val discovered = dir.listFiles().orEmpty()
            .filter { it.extension.equals("jar", ignoreCase = true) }
            .sortedBy { it.name }
            .mapNotNull { file ->
                val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return@mapNotNull null
                val targetPath = canonical.toPath()
                if (targetPath.startsWith(rootPath) && targetPath != rootPath && canonical.isFile) canonical else null
            }
        return discovered to null
    }

    private fun buildContext(pluginId: String, dir: File): PluginContext = object : PluginContext {
        override val pluginId: String = pluginId
        override val pluginDir: File = dir
        override val dataDir: File = this@PluginManager.dataDir
        override val hostOs: HostOs = this@PluginManager.hostOs
        override val http: HttpClient = this@PluginManager.http
        override fun setting(key: String, default: String): String =
            readSettings().pluginConfigs[pluginId]?.get(key)?.takeIf { it.isNotBlank() } ?: default
        override fun toast(message: String) = onToast(message)
    }

    private fun activePlugins(): List<LoadedPlugin> = _plugins.value.filter { it.enabled && it.error == null }

    fun contributedPlatforms(): List<CustomSystem> =
        activePlugins().flatMap { p -> p.manifest.platforms.filter { it.id !in Platforms.builtInIds } }

    fun contributedEmulators(): List<EmulatorDef> =
        activePlugins().flatMap { p -> p.manifest.emulators.filter { it.id !in EmulatorCatalog.builtInIds }.map { it.toEmulatorDef() } }

    fun contributedAccents(): List<Pair<String, Long>> =
        activePlugins().flatMap { p ->
            p.manifest.accents.mapNotNull { accent -> accent.toArgbLong()?.let { accent.name to it } }
        }

    fun activeScrapers(): List<Pair<PluginScraper, PluginContext>> =
        activeJars.flatMap { rt -> rt.scrapers.map { it to rt.context } }

    suspend fun scanLibrarySources(): List<Game> = withContext(Dispatchers.IO) {
        activeJars.flatMap { rt ->
            rt.librarySources.flatMap { source ->
                runCatching {
                    withTimeoutOrNull(SCAN_TIMEOUT_MS) { source.scan(rt.context) }
                        ?: run {
                            System.err.println("Plugin library scan timeout (${rt.pluginId}/${source.id})")
                            emptyList()
                        }
                }.onFailure {
                    System.err.println("Plugin library scan (${rt.pluginId}/${source.id}): ${it.message}")
                }.getOrDefault(emptyList())
            }
        }
    }

    fun actionsFor(game: Game): List<ResolvedGameAction> = buildList {
        val osKey = hostOsKey(hostOs)
        activePlugins().forEach { loaded ->
            val pluginId = loaded.manifest.id
            val pluginName = loaded.manifest.name
            val cfg = readSettings().pluginConfigs[pluginId].orEmpty()
            val defaults = loaded.manifest.settings.associate { it.key to it.default }
            val mergedConfig = defaults + cfg
            loaded.manifest.actions.forEach { action ->
                if (matchesTarget(action.platforms, action.os, game.platformId, osKey)) {
                    add(
                        ResolvedGameAction(
                            pluginId = pluginId,
                            pluginName = pluginName,
                            id = action.id,
                            label = action.label,
                            run = { executeManifestAction(pluginName, action, game, mergedConfig) },
                        ),
                    )
                }
            }
        }
        activeJars.forEach { rt ->
            rt.gameActions.forEach { handler ->
                if (runCatching { handler.appliesTo(game) }.getOrDefault(false)) {
                    add(
                        ResolvedGameAction(
                            pluginId = rt.pluginId,
                            pluginName = rt.pluginName,
                            id = handler.id,
                            label = handler.label,
                            run = {
                                scope.launch(Dispatchers.IO) {
                                    runCatching {
                                        val completed = withTimeoutOrNull(ACTION_TIMEOUT_MS) {
                                            handler.execute(game, rt.context)
                                            true
                                        } ?: false
                                        if (!completed) onToast("${rt.pluginName} (${handler.label}) timed out")
                                    }.onFailure { onToast("${rt.pluginName} (${handler.label}): ${it.message}") }
                                }
                            },
                        ),
                    )
                }
            }
        }
    }

    fun hasBeforeLaunch(game: Game): Boolean {
        if (activeJars.any { it.lifecycleListeners.isNotEmpty() }) return true
        val osKey = hostOsKey(hostOs)
        return activePlugins().any { loaded ->
            loaded.manifest.hooks.beforeLaunch.any { matchesTarget(it.platforms, it.os, game.platformId, osKey) }
        }
    }

    /** Runs before-launch hooks and listeners sequentially with a bounded timeout; failures never block launching. */
    suspend fun awaitBeforeLaunch(game: Game, timeoutMs: Long = BEFORE_LAUNCH_TIMEOUT_MS) = withContext(Dispatchers.IO) {
        val osKey = hostOsKey(hostOs)
        val hooks = activePlugins().mapNotNull { loaded ->
            val cmds = loaded.manifest.hooks.beforeLaunch.filter { matchesTarget(it.platforms, it.os, game.platformId, osKey) }
            if (cmds.isEmpty()) null else Triple(loaded.manifest, cmds, effectiveConfig(loaded.manifest))
        }
        val listeners = activeJars.flatMap { rt -> rt.lifecycleListeners.map { it to rt.context } }
        if (hooks.isEmpty() && listeners.isEmpty()) return@withContext

        val completed = withTimeoutOrNull(timeoutMs) {
            hooks.forEach { (manifest, cmds, cfg) ->
                cmds.forEach { cmd ->
                    runCatching { runHook(manifest.name, cmd, game, durationSeconds = 0L, config = cfg) }
                        .onFailure { System.err.println("Plugin beforeLaunch hook (${manifest.id}): ${it.message}") }
                }
            }
            listeners.forEach { (listener, ctx) ->
                runCatching { listener.onBeforeLaunch(game, ctx) }
                    .onFailure { System.err.println("Plugin beforeLaunch (${ctx.pluginId}): ${it.message}") }
            }
            true
        } ?: false
        if (!completed) {
            System.err.println("Plugin beforeLaunch timed out after ${timeoutMs}ms for ${game.title}")
            onToast("A before-launch plugin hook timed out — continuing launch")
        }
    }

    fun onBeforeLaunch(game: Game) {
        scope.launch(Dispatchers.IO) { awaitBeforeLaunch(game) }
    }

    fun onAfterExit(game: Game, durationSeconds: Long) {
        val osKey = hostOsKey(hostOs)
        val hooks = activePlugins().mapNotNull { loaded ->
            val cmds = loaded.manifest.hooks.afterExit.filter { matchesTarget(it.platforms, it.os, game.platformId, osKey) }
            if (cmds.isEmpty()) null else Triple(loaded.manifest, cmds, effectiveConfig(loaded.manifest))
        }
        val listeners = activeJars.flatMap { rt -> rt.lifecycleListeners.map { it to rt.context } }
        if (hooks.isEmpty() && listeners.isEmpty()) return

        scope.launch(Dispatchers.IO) {
            hooks.forEach { (manifest, cmds, cfg) ->
                cmds.forEach { cmd -> runHook(manifest.name, cmd, game, durationSeconds = durationSeconds, config = cfg) }
            }
            listeners.forEach { (listener, ctx) ->
                runCatching {
                    val done = withTimeoutOrNull(AFTER_EXIT_TIMEOUT_MS) {
                        listener.onAfterExit(game, durationSeconds, ctx)
                        true
                    } ?: false
                    if (!done) System.err.println("Plugin afterExit timeout (${ctx.pluginId})")
                }.onFailure { System.err.println("Plugin afterExit (${ctx.pluginId}): ${it.message}") }
            }
        }
    }

    private fun effectiveConfig(manifest: PluginManifest): Map<String, String> =
        manifest.settings.associate { it.key to it.default } + readSettings().pluginConfigs[manifest.id].orEmpty()

    private fun executeManifestAction(
        pluginName: String,
        action: PluginGameAction,
        game: Game,
        config: Map<String, String>,
    ) {
        val urlTemplate = action.url?.takeIf { it.isNotBlank() }
        if (urlTemplate != null) {
            val resolved = expandTemplate(urlTemplate, game, durationSeconds = 0L, config = config, urlEncode = true)
            if (!isAllowedPluginUrl(resolved)) {
                System.err.println("Plugin URL blocked ($pluginName/${action.id}): $resolved")
                onToast("$pluginName: blocked non-http(s) URL")
                return
            }
            runCatching { openUrl(resolved) }
                .onSuccess { action.toast?.takeIf { it.isNotBlank() }?.let(onToast) }
                .onFailure { onToast("$pluginName: couldn't open URL (${it.message})") }
            return
        }
        if (action.command.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            runCommand(
                pluginName = pluginName,
                label = action.label,
                command = action.command,
                workingDir = action.workingDir,
                game = game,
                durationSeconds = 0L,
                config = config,
                successToast = action.toast,
            )
        }
    }

    private fun runHook(
        pluginName: String,
        hook: PluginHookCommand,
        game: Game,
        durationSeconds: Long,
        config: Map<String, String>,
    ) {
        val urlTemplate = hook.url?.takeIf { it.isNotBlank() }
        if (urlTemplate != null) {
            val resolved = expandTemplate(urlTemplate, game, durationSeconds, config, urlEncode = true)
            if (!isAllowedPluginUrl(resolved)) {
                System.err.println("Plugin hook URL blocked ($pluginName): $resolved")
                return
            }
            runCatching { openUrl(resolved) }
            return
        }
        if (hook.command.isEmpty()) return
        runCommand(pluginName, "hook", hook.command, hook.workingDir, game, durationSeconds, config, successToast = null)
    }

    private fun runCommand(
        pluginName: String,
        label: String,
        command: List<String>,
        workingDir: String?,
        game: Game,
        durationSeconds: Long,
        config: Map<String, String>,
        successToast: String?,
    ) {
        val args = command.map { expandTemplate(it, game, durationSeconds, config, urlEncode = false) }
        val wd = workingDir?.takeIf { it.isNotBlank() }
            ?.let { File(expandTemplate(it, game, durationSeconds, config, urlEncode = false)) }
            ?.takeIf { it.isDirectory }
            ?: File(game.path).parentFile?.takeIf { it.isDirectory }
        var proc: Process? = null
        try {
            val started = ProcessBuilder(args).apply {
                wd?.let { directory(it) }
                redirectErrorStream(true)
            }.start()
            proc = started
            // Drain merged output in a daemon thread with a bounded tail buffer so pipes never deadlock.
            val tail = StringBuilder()
            val drainer = Thread({
                runCatching {
                    val buf = CharArray(2048)
                    started.inputStream.bufferedReader().use { reader ->
                        while (true) {
                            val n = reader.read(buf)
                            if (n < 0) break
                            synchronized(tail) {
                                tail.append(buf, 0, n)
                                if (tail.length > MAX_OUTPUT_TAIL) {
                                    tail.delete(0, tail.length - MAX_OUTPUT_TAIL)
                                }
                            }
                        }
                    }
                }
            }, "mf-plugin-drain").apply {
                isDaemon = true
                start()
            }
            val finished = started.waitFor(commandTimeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                destroyProcessTree(started)
                drainer.join(500)
                onToast("$pluginName ($label) timed out after ${commandTimeoutSeconds}s and was stopped")
            } else {
                drainer.join(500)
                if (started.exitValue() == 0) {
                    successToast?.takeIf { it.isNotBlank() }?.let(onToast)
                } else {
                    val lastLine = synchronized(tail) { tail.toString() }.lineSequence().lastOrNull { it.isNotBlank() }
                    val detail = lastLine?.take(120)?.let { " — $it" }.orEmpty()
                    onToast("$pluginName ($label) exited with code ${started.exitValue()}$detail")
                }
            }
        } catch (ie: InterruptedException) {
            proc?.let(::destroyProcessTree)
            Thread.currentThread().interrupt()
            throw CancellationException("Plugin command interrupted", ie)
        } catch (err: Throwable) {
            proc?.takeIf { it.isAlive }?.let(::destroyProcessTree)
            onToast("$pluginName ($label) failed: ${err.message}")
        }
    }

    private fun destroyProcessTree(proc: Process) {
        runCatching { proc.descendants().forEach { it.destroy() } }
        proc.destroy()
        if (!runCatching { proc.waitFor(2, TimeUnit.SECONDS) }.getOrDefault(false)) {
            runCatching { proc.descendants().forEach { it.destroyForcibly() } }
            proc.destroyForcibly()
        }
    }

    /** Scaffolds a ready-to-use example plugin (`web-lookups`) so users can explore and edit plugins immediately. */
    fun createSamplePlugin(): File = installTemplate("web-lookups")

    /** Installs one of the built-in starter plugin templates into [pluginsDir], approves its hash, and reloads. */
    fun installTemplate(templateId: String): File {
        val tpl = BuiltInPluginTemplates.firstOrNull { it.id == templateId }
            ?: throw IllegalArgumentException("Unknown plugin template: $templateId")
        val dir = File(pluginsDir, tpl.id).also { it.mkdirs() }
        val file = File(dir, "plugin.json")
        file.writeText(AppJson.encodeToString(PluginManifest.serializer(), tpl.manifest))
        if (requiresApproval(tpl.manifest, emptyList())) {
            val hash = computeContentHash(file, emptyList())
            onApprove?.invoke(tpl.id, hash)
        }
        reload()
        return file
    }

    /** Removes a plugin folder from disk and reloads the registry. Returns true if removed. */
    fun removePlugin(pluginId: String): Boolean {
        val loaded = _plugins.value.firstOrNull { it.manifest.id == pluginId } ?: return false
        val target = loaded.dir
        // Safety guard: only delete directories strictly inside pluginsDir.
        val rootPath = pluginsDir.canonicalFile.toPath()
        val targetPath = target.canonicalFile.toPath()
        if (!targetPath.startsWith(rootPath) || targetPath == rootPath) return false
        val deleted = target.deleteRecursively()
        reload()
        return deleted
    }

    companion object {
        const val SCAN_TIMEOUT_MS = 30_000L
        const val ACTION_TIMEOUT_MS = 30_000L
        const val BEFORE_LAUNCH_TIMEOUT_MS = 5_000L
        const val AFTER_EXIT_TIMEOUT_MS = 10_000L
        private const val MAX_OUTPUT_TAIL = 8 * 1024

        val PLUGIN_ID_REGEX = Regex("^[a-z0-9][a-z0-9._-]{0,63}$")
        private val allowedUrlSchemes = setOf("http", "https")
        private val templateToken = Regex("\\{(id|title|rom|romdir|romname|platform|platformName|playTime|duration|setting:([^}]+))\\}")

        data class PluginTemplate(
            val id: String,
            val title: String,
            val summary: String,
            val badge: String,
            val manifest: PluginManifest,
        )

        val BuiltInPluginTemplates: List<PluginTemplate> = listOf(
            PluginTemplate(
                id = "web-lookups",
                title = "Game Lookup Links",
                summary = "HowLongToBeat, PCGamingWiki & SteamDB quick links in every game menu + Winter Frost accent.",
                badge = "Actions + Accent",
                manifest = PluginManifest(
                    id = "web-lookups",
                    name = "Game Lookup Links",
                    version = "1.0.0",
                    author = "Material Frontend",
                    description = "Adds HowLongToBeat, PCGamingWiki, and SteamDB quick actions to every game menu plus a Winter Frost accent colour.",
                    accents = listOf(PluginAccent("Winter Frost", "#FF3B7EA1")),
                    actions = listOf(
                        PluginGameAction(id = "hltb", label = "HowLongToBeat", url = "https://howlongtobeat.com/?q={title}"),
                        PluginGameAction(id = "pcgw", label = "PCGamingWiki", url = "https://www.pcgamingwiki.com/w/index.php?search={title}"),
                        PluginGameAction(id = "steamdb", label = "Search SteamDB", url = "https://steamdb.info/search/?a=all&q={title}"),
                    ),
                ),
            ),
            PluginTemplate(
                id = "fantasy-consoles",
                title = "Fantasy Consoles Pack",
                summary = "Adds PICO-8 (.p8, .p8.png) & TIC-80 (.tic) custom platforms with emulator definitions.",
                badge = "Platforms + Emulators",
                manifest = PluginManifest(
                    id = "fantasy-consoles",
                    name = "Fantasy Consoles Pack",
                    version = "1.0.0",
                    author = "Material Frontend",
                    description = "Adds PICO-8 and TIC-80 fantasy consoles as first-class platforms with launcher presets.",
                    platforms = listOf(
                        cc.xdan.frontend.model.CustomSystem("pico8", "PICO-8", listOf("p8", "png")),
                        cc.xdan.frontend.model.CustomSystem("tic80", "TIC-80", listOf("tic")),
                    ),
                    emulators = listOf(
                        PluginEmulatorDef("pico8_bin", "PICO-8", listOf("pico8"), listOf("pico8", "pico8.exe"), args = "-run \"{rom}\""),
                        PluginEmulatorDef("tic80_bin", "TIC-80", listOf("tic80"), listOf("tic80", "tic80.exe"), args = "--fs=\"{romdir}\" --cmd=\"load {rom}&run\""),
                    ),
                ),
            ),
            PluginTemplate(
                id = "expressive-accents",
                title = "Expressive Accents Pack",
                summary = "Curated Material 3 Expressive accents: Matcha Leaf, Sunset Peach, Midnight Plum & Oceanic Teal.",
                badge = "4 Accents",
                manifest = PluginManifest(
                    id = "expressive-accents",
                    name = "Expressive Accents Pack",
                    version = "1.0.0",
                    author = "Material Frontend",
                    description = "Adds four seasonal & expressive Material 3 seed colours to Theme settings.",
                    accents = listOf(
                        PluginAccent("Matcha Leaf", "#FF5B8A5A"),
                        PluginAccent("Sunset Peach", "#FFE07A5F"),
                        PluginAccent("Midnight Plum", "#FF7E57C2"),
                        PluginAccent("Oceanic Teal", "#FF1E8E8E"),
                    ),
                ),
            ),
            PluginTemplate(
                id = "protondb-lookup",
                title = "ProtonDB & Deck Check",
                summary = "Quickly check Steam Deck & Linux compatibility ratings on ProtonDB for any PC or Steam title.",
                badge = "Action",
                manifest = PluginManifest(
                    id = "protondb-lookup",
                    name = "ProtonDB & Deck Check",
                    version = "1.0.0",
                    author = "Material Frontend",
                    description = "Adds a ProtonDB compatibility search action for PC, Steam, and Port titles.",
                    actions = listOf(
                        PluginGameAction(
                            id = "protondb",
                            label = "Check ProtonDB",
                            url = "https://www.protondb.com/search?q={title}",
                            platforms = listOf("pc", "steam"),
                        ),
                    ),
                ),
            ),
        )

        fun referencesSecretSetting(manifest: PluginManifest): Boolean {
            val secretKeys = manifest.settings.filter { it.kind == PluginSettingKind.SECRET }.map { it.key }.toSet()
            if (secretKeys.isEmpty()) return false
            val templates = buildList {
                manifest.actions.forEach { a ->
                    a.url?.let(::add)
                    a.workingDir?.let(::add)
                    addAll(a.command)
                }
                (manifest.hooks.beforeLaunch + manifest.hooks.afterExit).forEach { h ->
                    h.url?.let(::add)
                    h.workingDir?.let(::add)
                    addAll(h.command)
                }
            }
            return templates.any { tpl ->
                templateToken.findAll(tpl).any { m ->
                    m.groupValues[1].startsWith("setting:") && m.groupValues[2] in secretKeys
                }
            }
        }

        fun requiresApproval(manifest: PluginManifest, jarFiles: List<File>): Boolean =
            jarFiles.isNotEmpty() ||
                manifest.actions.any { it.command.isNotEmpty() } ||
                manifest.hooks.beforeLaunch.isNotEmpty() ||
                manifest.hooks.afterExit.isNotEmpty() ||
                manifest.emulators.isNotEmpty() ||
                referencesSecretSetting(manifest)

        fun computeContentHash(manifestFile: File, jarFiles: List<File>): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val baseDir = manifestFile.parentFile?.canonicalFile
            digest.update("manifest:".toByteArray(StandardCharsets.UTF_8))
            if (manifestFile.isFile) digest.update(manifestFile.readBytes())
            jarFiles
                .map { jar ->
                    val canonical = runCatching { jar.canonicalFile }.getOrDefault(jar)
                    val rel = if (baseDir != null) {
                        runCatching { canonical.relativeTo(baseDir).invariantSeparatorsPath }.getOrDefault(canonical.name)
                    } else canonical.name
                    rel to canonical
                }
                .sortedBy { it.first }
                .forEach { (rel, jar) ->
                    digest.update("\njar:$rel:".toByteArray(StandardCharsets.UTF_8))
                    digest.update(jar.readBytes())
                }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        fun isAllowedPluginUrl(raw: String): Boolean = runCatching {
            val uri = URI(raw)
            val scheme = uri.scheme?.lowercase() ?: return false
            scheme in allowedUrlSchemes && !uri.host.isNullOrBlank()
        }.getOrDefault(false)

        fun hostOsKey(os: HostOs = HostOs.current): String = when (os) {
            HostOs.WINDOWS -> "windows"
            HostOs.MAC -> "mac"
            HostOs.LINUX -> "linux"
        }

        fun matchesTarget(platforms: List<String>, osList: List<String>, platformId: String, osKey: String): Boolean {
            val platOk = platforms.isEmpty() || "*" in platforms || platformId in platforms
            val osOk = osList.isEmpty() || osList.any { it.equals(osKey, ignoreCase = true) }
            return platOk && osOk
        }

        /** Single-pass template expansion — substituted values are never rescanned. */
        fun expandTemplate(
            template: String,
            game: Game,
            durationSeconds: Long = 0L,
            config: Map<String, String> = emptyMap(),
            urlEncode: Boolean = false,
        ): String {
            val file = File(game.path)
            val platformName = Platforms.get(game.platformId).name
            fun enc(v: String) = if (urlEncode) URLEncoder.encode(v, StandardCharsets.UTF_8) else v
            return templateToken.replace(template) { m ->
                when (val token = m.groupValues[1]) {
                    "id" -> enc(game.id)
                    "title" -> enc(game.title)
                    "rom" -> enc(game.path)
                    "romdir" -> enc(file.parent.orEmpty())
                    "romname" -> enc(file.nameWithoutExtension)
                    "platform" -> enc(game.platformId)
                    "platformName" -> enc(platformName)
                    "playTime" -> (durationSeconds.takeIf { it > 0 } ?: game.playTimeSeconds).toString()
                    "duration" -> durationSeconds.toString()
                    else -> {
                        if (token.startsWith("setting:")) enc(config[m.groupValues[2]].orEmpty())
                        else m.value
                    }
                }
            }
        }
    }
}
