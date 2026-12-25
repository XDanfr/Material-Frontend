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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.util.ServiceLoader
import java.util.concurrent.TimeUnit

data class ResolvedGameAction(
    val pluginId: String,
    val pluginName: String,
    val id: String,
    val label: String,
    val run: () -> Unit,
)

data class LoadedPlugin(
    val dir: File,
    val manifest: PluginManifest,
    val enabled: Boolean,
    val error: String? = null,
    val jarEntryCount: Int = 0,
) {
    val capabilities: List<String>
        get() = buildList {
            if (manifest.platforms.isNotEmpty()) add("${manifest.platforms.size} system(s)")
            if (manifest.emulators.isNotEmpty()) add("${manifest.emulators.size} emulator(s)")
            if (manifest.accents.isNotEmpty()) add("${manifest.accents.size} accent(s)")
            if (manifest.actions.isNotEmpty()) add("${manifest.actions.size} action(s)")
            if (manifest.hooks.beforeLaunch.isNotEmpty() || manifest.hooks.afterExit.isNotEmpty()) add("lifecycle hooks")
            if (jarEntryCount > 0) add("$jarEntryCount JVM extension(s)")
        }
}

/**
 * Discovers, validates, loads, and isolates Tier 1 (declarative JSON) and Tier 2 (JVM JAR) plugins
 * from [pluginsDir] (`<dataDir>/plugins/<plugin-id>/plugin.json`).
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
) {
    private data class ActiveJarRuntime(
        val pluginId: String,
        val classLoader: URLClassLoader,
        val context: PluginContext,
        val instances: List<FrontendPlugin>,
    )

    private val _plugins = MutableStateFlow<List<LoadedPlugin>>(emptyList())
    val plugins: StateFlow<List<LoadedPlugin>> = _plugins.asStateFlow()

    @Volatile private var activeJars: List<ActiveJarRuntime> = emptyList()

    @Synchronized
    fun reload() {
        unloadJars()
        pluginsDir.mkdirs()

        val settings = readSettings()
        val disabled = settings.disabledPlugins
        val discovered = mutableListOf<LoadedPlugin>()
        val newRuntimes = mutableListOf<ActiveJarRuntime>()

        val subdirs = pluginsDir.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name.lowercase() }.orEmpty()
        for (dir in subdirs) {
            val manifestFile = File(dir, "plugin.json")
            if (!manifestFile.isFile) continue

            val manifest = runCatching {
                AppJson.decodeFromString(PluginManifest.serializer(), manifestFile.readText())
            }.getOrElse { err ->
                discovered += LoadedPlugin(
                    dir = dir,
                    manifest = PluginManifest(id = dir.name, name = dir.name, description = "Invalid plugin.json"),
                    enabled = false,
                    error = err.message ?: "Failed to parse plugin.json",
                )
                continue
            }

            if (manifest.id.isBlank()) {
                discovered += LoadedPlugin(dir, manifest.copy(id = dir.name), enabled = false, error = "Plugin id must not be blank")
                continue
            }
            if (manifest.apiVersion > PLUGIN_API_VERSION) {
                discovered += LoadedPlugin(
                    dir,
                    manifest,
                    enabled = false,
                    error = "Requires plugin API v${manifest.apiVersion} (this build supports up to v$PLUGIN_API_VERSION)",
                )
                continue
            }

            val isEnabled = manifest.id !in disabled
            var loadError: String? = null
            var jarCount = 0

            if (isEnabled) {
                val jarFiles = resolveJarFiles(dir, manifest)
                if (jarFiles.isNotEmpty()) {
                    runCatching {
                        val urls = jarFiles.map { it.toURI().toURL() }.toTypedArray()
                        val loader = URLClassLoader(urls, PluginManager::class.java.classLoader)
                        val context = buildContext(manifest.id, dir)
                        val loaded = ServiceLoader.load(FrontendPlugin::class.java, loader).toList()
                        loaded.forEach { it.onLoad(context) }
                        jarCount = loaded.size
                        newRuntimes += ActiveJarRuntime(manifest.id, loader, context, loaded)
                    }.onFailure { err ->
                        loadError = "JVM plugin error: ${err.message ?: err::class.simpleName}"
                    }
                }
            }

            discovered += LoadedPlugin(
                dir = dir,
                manifest = manifest,
                enabled = isEnabled && loadError == null,
                error = loadError,
                jarEntryCount = jarCount,
            )
        }

        activeJars = newRuntimes
        _plugins.value = discovered
        syncRegistries(settings)
    }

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
            rt.instances.forEach { plugin -> runCatching { plugin.onUnload() } }
            runCatching { rt.classLoader.close() }
        }
    }

    private fun resolveJarFiles(dir: File, manifest: PluginManifest): List<File> {
        if (manifest.jars.isNotEmpty()) {
            return manifest.jars.map { File(dir, it) }.filter { it.isFile && it.extension.equals("jar", ignoreCase = true) }
        }
        return dir.listFiles()?.filter { it.isFile && it.extension.equals("jar", ignoreCase = true) }?.sortedBy { it.name }.orEmpty()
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
        activePlugins().flatMap { it.manifest.platforms }

    fun contributedEmulators(): List<EmulatorDef> =
        activePlugins().flatMap { p -> p.manifest.emulators.map { it.toEmulatorDef() } }

    fun contributedAccents(): List<Pair<String, Long>> =
        activePlugins().flatMap { p ->
            p.manifest.accents.mapNotNull { accent -> accent.toArgbLong()?.let { accent.name to it } }
        }

    fun activeScrapers(): List<Pair<PluginScraper, PluginContext>> =
        activeJars.flatMap { rt -> rt.instances.flatMap { it.scrapers() }.map { it to rt.context } }

    suspend fun scanLibrarySources(): List<Game> = withContext(Dispatchers.IO) {
        activeJars.flatMap { rt ->
            rt.instances.flatMap { plugin ->
                plugin.librarySources().flatMap { source ->
                    runCatching { source.scan(rt.context) }
                        .onFailure { System.err.println("Plugin library scan (${rt.pluginId}/${source.id}): ${it.message}") }
                        .getOrDefault(emptyList())
                }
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
            val name = _plugins.value.firstOrNull { it.manifest.id == rt.pluginId }?.manifest?.name ?: rt.pluginId
            rt.instances.forEach { plugin ->
                plugin.gameActions().forEach { handler ->
                    if (runCatching { handler.appliesTo(game) }.getOrDefault(false)) {
                        add(
                            ResolvedGameAction(
                                pluginId = rt.pluginId,
                                pluginName = name,
                                id = handler.id,
                                label = handler.label,
                                run = {
                                    scope.launch(Dispatchers.IO) {
                                        runCatching { handler.execute(game, rt.context) }
                                            .onFailure { onToast("$name (${handler.label}): ${it.message}") }
                                    }
                                },
                            ),
                        )
                    }
                }
            }
        }
    }

    fun onBeforeLaunch(game: Game) {
        val osKey = hostOsKey(hostOs)
        val hooks = activePlugins().mapNotNull { loaded ->
            val cmds = loaded.manifest.hooks.beforeLaunch.filter { matchesTarget(it.platforms, it.os, game.platformId, osKey) }
            if (cmds.isEmpty()) null else Triple(loaded.manifest, cmds, effectiveConfig(loaded.manifest))
        }
        val listeners = activeJars.flatMap { rt -> rt.instances.flatMap { it.lifecycleListeners() }.map { it to rt.context } }
        if (hooks.isEmpty() && listeners.isEmpty()) return

        scope.launch(Dispatchers.IO) {
            hooks.forEach { (manifest, cmds, cfg) ->
                cmds.forEach { cmd -> runHook(manifest.name, cmd, game, durationSeconds = 0L, config = cfg) }
            }
            listeners.forEach { (listener, ctx) ->
                runCatching { listener.onBeforeLaunch(game, ctx) }
                    .onFailure { System.err.println("Plugin beforeLaunch (${ctx.pluginId}): ${it.message}") }
            }
        }
    }

    fun onAfterExit(game: Game, durationSeconds: Long) {
        val osKey = hostOsKey(hostOs)
        val hooks = activePlugins().mapNotNull { loaded ->
            val cmds = loaded.manifest.hooks.afterExit.filter { matchesTarget(it.platforms, it.os, game.platformId, osKey) }
            if (cmds.isEmpty()) null else Triple(loaded.manifest, cmds, effectiveConfig(loaded.manifest))
        }
        val listeners = activeJars.flatMap { rt -> rt.instances.flatMap { it.lifecycleListeners() }.map { it to rt.context } }
        if (hooks.isEmpty() && listeners.isEmpty()) return

        scope.launch(Dispatchers.IO) {
            hooks.forEach { (manifest, cmds, cfg) ->
                cmds.forEach { cmd -> runHook(manifest.name, cmd, game, durationSeconds = durationSeconds, config = cfg) }
            }
            listeners.forEach { (listener, ctx) ->
                runCatching { listener.onAfterExit(game, durationSeconds, ctx) }
                    .onFailure { System.err.println("Plugin afterExit (${ctx.pluginId}): ${it.message}") }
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
        runCatching {
            val proc = ProcessBuilder(args).apply {
                wd?.let { directory(it) }
                redirectErrorStream(true)
            }.start()
            val finished = proc.waitFor(15, TimeUnit.SECONDS)
            if (!finished) {
                onToast("$pluginName ($label) is running in the background")
            } else if (proc.exitValue() == 0) {
                successToast?.takeIf { it.isNotBlank() }?.let(onToast)
            } else {
                onToast("$pluginName ($label) exited with code ${proc.exitValue()}")
            }
        }.onFailure { err ->
            onToast("$pluginName ($label) failed: ${err.message}")
        }
    }

    /** Scaffolds a ready-to-use example plugin (`web-lookups`) so users can explore and edit plugins immediately. */
    fun createSamplePlugin(): File {
        val dir = File(pluginsDir, "web-lookups").also { it.mkdirs() }
        val sample = PluginManifest(
            id = "web-lookups",
            name = "Web Lookups & Frost Accent",
            version = "1.0.0",
            author = "Material Frontend",
            description = "Adds HowLongToBeat & PCGamingWiki quick actions to every game menu plus a Winter Frost accent colour.",
            accents = listOf(
                PluginAccent("Winter Frost", "#FF3B7EA1"),
            ),
            actions = listOf(
                PluginGameAction(
                    id = "hltb",
                    label = "HowLongToBeat",
                    url = "https://howlongtobeat.com/?q={title}",
                ),
                PluginGameAction(
                    id = "pcgw",
                    label = "PCGamingWiki",
                    url = "https://www.pcgamingwiki.com/w/index.php?search={title}",
                ),
            ),
        )
        val file = File(dir, "plugin.json")
        file.writeText(AppJson.encodeToString(PluginManifest.serializer(), sample))
        reload()
        return file
    }

    companion object {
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

        private val settingToken = Regex("\\{setting:([^}]+)\\}")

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
            var out = template
                .replace("{id}", enc(game.id))
                .replace("{title}", enc(game.title))
                .replace("{rom}", enc(game.path))
                .replace("{romdir}", enc(file.parent.orEmpty()))
                .replace("{romname}", enc(file.nameWithoutExtension))
                .replace("{platform}", enc(game.platformId))
                .replace("{platformName}", enc(platformName))
                .replace("{playTime}", durationSeconds.takeIf { it > 0 }?.toString() ?: game.playTimeSeconds.toString())
                .replace("{duration}", durationSeconds.toString())
            out = settingToken.replace(out) { m -> enc(config[m.groupValues[1]].orEmpty()) }
            return out
        }
    }
}
