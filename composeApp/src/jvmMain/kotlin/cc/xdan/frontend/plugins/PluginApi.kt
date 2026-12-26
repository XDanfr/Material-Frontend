package cc.xdan.frontend.plugins

import cc.xdan.frontend.data.HostOs
import cc.xdan.frontend.emulators.EmulatorDef
import cc.xdan.frontend.model.CustomSystem
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.scraper.ScrapeResult
import io.ktor.client.HttpClient
import kotlinx.serialization.Serializable
import java.io.File

const val PLUGIN_API_VERSION = 1

/**
 * Declarative manifest (`<dataDir>/plugins/<id>/plugin.json`) for Tier 1 (declarative JSON)
 * and Tier 2 (JVM JAR via `ServiceLoader<FrontendPlugin>`) plugins.
 * Note: declarative manifests can still invoke OS commands, lifecycle hooks, and URLs,
 * so plugins with executable capabilities require explicit user approval before running.
 */
@Serializable
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String = "1.0.0",
    val apiVersion: Int = PLUGIN_API_VERSION,
    val author: String = "",
    val description: String = "",
    val website: String = "",
    /** Additional systems contributed by this plugin (merged with Settings.customSystems). */
    val platforms: List<CustomSystem> = emptyList(),
    /** Additional standalone emulator definitions for auto-detection and launching. */
    val emulators: List<PluginEmulatorDef> = emptyList(),
    /** Additional named Material 3 accent colour seeds (ARGB hex like "#FF006D77"). */
    val accents: List<PluginAccent> = emptyList(),
    /** Custom game menu actions surfaced in Library DetailPane, Big Screen Manage, and XMB. */
    val actions: List<PluginGameAction> = emptyList(),
    /** Optional shell/URL hooks run around game launch and exit. */
    val hooks: PluginHooks = PluginHooks(),
    /** Per-plugin settings rendered automatically in Settings -> Plugins. */
    val settings: List<PluginSettingSpec> = emptyList(),
    /** Optional relative JAR paths to load; when empty, any `*.jar` directly inside the plugin folder is loaded. */
    val jars: List<String> = emptyList(),
)

@Serializable
data class PluginEmulatorDef(
    val id: String,
    val name: String,
    val platforms: List<String>,
    val binaries: List<String>,
    val macApps: List<String> = emptyList(),
    val flatpak: List<String> = emptyList(),
    val args: String = "\"{rom}\"",
    val website: String = "",
    val note: String? = null,
) {
    fun toEmulatorDef(): EmulatorDef = EmulatorDef(
        id = id,
        name = name,
        platforms = platforms,
        binaries = binaries,
        macApps = macApps,
        flatpak = flatpak,
        args = args,
        website = website,
        note = note,
    )
}

@Serializable
data class PluginAccent(
    val name: String,
    /** Hex colour such as "#FF006D77" or "#006D77" (opaque alpha added if 6 hex digits). */
    val hex: String,
) {
    fun toArgbLong(): Long? {
        val cleaned = hex.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        val value = cleaned.toLongOrNull(16) ?: return null
        return when (cleaned.length) {
            6 -> 0xFF000000L or value
            8 -> value
            else -> null
        }
    }
}

@Serializable
data class PluginGameAction(
    val id: String,
    val label: String,
    /** Open a templated URL in the OS browser/handler (mutually exclusive with [command]). */
    val url: String? = null,
    /** Run a templated executable + arguments list (supports `{rom}`, `{title}`, `{platform}`, `{setting:key}`, etc.). */
    val command: List<String> = emptyList(),
    /** Optional working directory template (defaults to `{romdir}` if it exists). */
    val workingDir: String? = null,
    /** Restrict to specific platform IDs (empty or containing "*" matches all). */
    val platforms: List<String> = emptyList(),
    /** Restrict to specific OSes ("windows", "mac", "linux"; empty matches all). */
    val os: List<String> = emptyList(),
    /** Optional toast shown on completion (blank uses a default message). */
    val toast: String? = null,
)

@Serializable
data class PluginHooks(
    val beforeLaunch: List<PluginHookCommand> = emptyList(),
    val afterExit: List<PluginHookCommand> = emptyList(),
)

@Serializable
data class PluginHookCommand(
    val command: List<String> = emptyList(),
    val url: String? = null,
    val workingDir: String? = null,
    val platforms: List<String> = emptyList(),
    val os: List<String> = emptyList(),
)

@Serializable
enum class PluginSettingKind { TEXT, SECRET, TOGGLE, CHOICE }

@Serializable
data class PluginSettingSpec(
    val key: String,
    val label: String,
    val description: String? = null,
    val kind: PluginSettingKind = PluginSettingKind.TEXT,
    val default: String = "",
    val options: List<String> = emptyList(),
)

// ---------------- Tier 2 JVM JAR Plugin SPI ----------------

/** Runtime context handed to JVM JAR plugins implementing [FrontendPlugin]. */
interface PluginContext {
    val pluginId: String
    val pluginDir: File
    val dataDir: File
    val hostOs: HostOs
    val http: HttpClient
    fun setting(key: String, default: String = ""): String
    fun toast(message: String)
}

/**
 * Main entrypoint for JVM JAR plugins discovered via `java.util.ServiceLoader`.
 * Register implementations in `META-INF/services/cc.xdan.frontend.plugins.FrontendPlugin`.
 */
interface FrontendPlugin {
    val id: String
    fun onLoad(context: PluginContext) {}
    fun onUnload() {}
    fun librarySources(): List<PluginLibrarySource> = emptyList()
    fun scrapers(): List<PluginScraper> = emptyList()
    fun gameActions(): List<PluginGameActionHandler> = emptyList()
    fun lifecycleListeners(): List<PluginLifecycleListener> = emptyList()
}

interface PluginLibrarySource {
    val id: String
    val label: String
    suspend fun scan(context: PluginContext): List<Game>
}

interface PluginScraper {
    val id: String
    val name: String
    fun configured(context: PluginContext): Boolean = true
    suspend fun scrape(game: Game, context: PluginContext): ScrapeResult?
}

interface PluginGameActionHandler {
    val id: String
    val label: String
    fun appliesTo(game: Game): Boolean = true
    suspend fun execute(game: Game, context: PluginContext)
}

interface PluginLifecycleListener {
    suspend fun onBeforeLaunch(game: Game, context: PluginContext) {}
    suspend fun onAfterExit(game: Game, durationSeconds: Long, context: PluginContext) {}
}
