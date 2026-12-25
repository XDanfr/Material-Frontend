package cc.xdan.frontend

import cc.xdan.frontend.data.AppJson
import cc.xdan.frontend.data.HostOs
import cc.xdan.frontend.emulators.EmulatorCatalog
import cc.xdan.frontend.model.CustomSystem
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.Platforms
import cc.xdan.frontend.model.Settings
import cc.xdan.frontend.plugins.PLUGIN_API_VERSION
import cc.xdan.frontend.plugins.PluginAccent
import cc.xdan.frontend.plugins.PluginEmulatorDef
import cc.xdan.frontend.plugins.PluginGameAction
import cc.xdan.frontend.plugins.PluginManifest
import cc.xdan.frontend.plugins.PluginManager
import cc.xdan.frontend.plugins.PluginSettingKind
import cc.xdan.frontend.plugins.PluginSettingSpec
import cc.xdan.frontend.scraper.createHttpClient
import cc.xdan.frontend.ui.components.SeasonalSnowPalette
import cc.xdan.frontend.ui.components.SeasonalSnowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PluginManagerTest {
    private val http = createHttpClient()

    private fun tempDir(): File = Files.createTempDirectory("mf-plugins-test").toFile()

    @Test fun loadsManifestContributesSystemsEmulatorsAccentsAndActions() {
        val dir = tempDir()
        var settings = Settings(
            pluginConfigs = mapOf("retro-pack" to mapOf("wikiHost" to "wiki.example.org")),
        )
        val openedUrls = mutableListOf<String>()
        val toasts = mutableListOf<String>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        val pluginDir = File(dir, "retro-pack").also { it.mkdirs() }
        val manifest = PluginManifest(
            id = "retro-pack",
            name = "Retro Pack",
            version = "1.2.0",
            author = "XDan",
            platforms = listOf(CustomSystem("pico8", "PICO-8", listOf("p8", "png"))),
            emulators = listOf(
                PluginEmulatorDef("pico8_bin", "PICO-8", listOf("pico8"), listOf("pico8"), args = "-run \"{rom}\""),
            ),
            accents = listOf(PluginAccent("Glacier", "#2E7D9B")),
            actions = listOf(
                PluginGameAction(
                    id = "wiki",
                    label = "Open Wiki",
                    url = "https://{setting:wikiHost}/search?q={title}&sys={platform}",
                    platforms = listOf("pico8", "snes"),
                    os = listOf("mac"),
                    toast = "Opened wiki",
                ),
                PluginGameAction(
                    id = "win-only",
                    label = "Windows Tool",
                    url = "https://example.com/{id}",
                    os = listOf("windows"),
                ),
            ),
            settings = listOf(
                PluginSettingSpec("wikiHost", "Wiki host", kind = PluginSettingKind.TEXT, default = "fallback.org"),
            ),
        )
        File(pluginDir, "plugin.json").writeText(AppJson.encodeToString(PluginManifest.serializer(), manifest))

        val manager = PluginManager(
            pluginsDir = dir,
            dataDir = dir,
            http = http,
            scope = scope,
            readSettings = { settings },
            onToast = { toasts += it },
            hostOs = HostOs.MAC,
            openUrl = { openedUrls += it },
        )
        manager.reload()

        assertEquals(1, manager.plugins.value.size)
        val loaded = manager.plugins.value.first()
        assertTrue(loaded.enabled)
        assertNull(loaded.error)

        // Platform, emulator, and accent registries reflect plugin contributions.
        assertEquals("PICO-8", Platforms.get("pico8").name)
        assertNotNull(EmulatorCatalog.get("pico8_bin"))
        assertEquals(listOf("Glacier" to 0xFF2E7D9BL), manager.contributedAccents())

        // OS + platform filtering & template expansion with plugin settings.
        val picoGame = Game(id = "g1", title = "Celeste Classic", platformId = "pico8", kind = GameKind.ROM, path = "/roms/celeste.p8")
        val actions = manager.actionsFor(picoGame)
        assertEquals(listOf("Open Wiki"), actions.map { it.label })
        actions.first().run()
        assertEquals(listOf("https://wiki.example.org/search?q=Celeste+Classic&sys=pico8"), openedUrls)
        assertEquals(listOf("Opened wiki"), toasts)

        // Non-matching platform gets no action.
        val ps2Game = Game(id = "g2", title = "Shadow", platformId = "ps2", kind = GameKind.ROM, path = "/roms/s.iso")
        assertTrue(manager.actionsFor(ps2Game).isEmpty())

        // Disabling plugin clears its contributions cleanly.
        settings = settings.copy(disabledPlugins = setOf("retro-pack"))
        manager.reload()
        assertFalse(manager.plugins.value.first().enabled)
        assertNull(EmulatorCatalog.get("pico8_bin"))
        assertTrue(manager.contributedAccents().isEmpty())
        assertTrue(manager.actionsFor(picoGame).isEmpty())

        dir.deleteRecursively()
    }

    @Test fun isolatesMalformedManifestsAndApiVersionMismatches() {
        val dir = tempDir()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        File(dir, "broken").apply { mkdirs(); File(this, "plugin.json").writeText("{ not valid json") }
        File(dir, "future").apply {
            mkdirs()
            File(this, "plugin.json").writeText(
                AppJson.encodeToString(
                    PluginManifest.serializer(),
                    PluginManifest(id = "future", name = "Future", apiVersion = PLUGIN_API_VERSION + 5),
                ),
            )
        }

        val manager = PluginManager(
            pluginsDir = dir,
            dataDir = dir,
            http = http,
            scope = scope,
            readSettings = { Settings() },
            onToast = {},
        )
        manager.reload()

        assertEquals(2, manager.plugins.value.size)
        assertTrue(manager.plugins.value.all { !it.enabled && it.error != null })
        dir.deleteRecursively()
    }

    @Test fun createSamplePluginScaffoldsValidWorkingPlugin() {
        val dir = tempDir()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PluginManager(
            pluginsDir = dir,
            dataDir = dir,
            http = http,
            scope = scope,
            readSettings = { Settings() },
            onToast = {},
        )
        val file = manager.createSamplePlugin()
        assertTrue(file.isFile)
        assertEquals(1, manager.plugins.value.size)
        assertTrue(manager.plugins.value.first().enabled)
        assertEquals(3, manager.plugins.value.first().manifest.actions.size)
        assertEquals(1, manager.contributedAccents().size)
        dir.deleteRecursively()
    }

    @Test fun installsAllBuiltInTemplatesAndRemovesCleanly() {
        val dir = tempDir()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PluginManager(
            pluginsDir = dir,
            dataDir = dir,
            http = http,
            scope = scope,
            readSettings = { Settings() },
            onToast = {},
        )
        PluginManager.BuiltInPluginTemplates.forEach { tpl ->
            val file = manager.installTemplate(tpl.id)
            assertTrue(file.isFile, "Expected plugin.json for ${tpl.id}")
        }
        assertEquals(PluginManager.BuiltInPluginTemplates.size, manager.plugins.value.size)
        assertTrue(manager.plugins.value.all { it.enabled && it.error == null })
        assertTrue(manager.contributedAccents().size >= 5)
        assertEquals("PICO-8", Platforms.get("pico8").name)
        assertNotNull(EmulatorCatalog.get("tic80_bin"))

        assertTrue(manager.removePlugin("fantasy-consoles"))
        assertEquals(PluginManager.BuiltInPluginTemplates.size - 1, manager.plugins.value.size)
        assertNull(EmulatorCatalog.get("tic80_bin"))
        dir.deleteRecursively()
    }

    @Test fun seasonalSnowPhysicsBuildsWhereFlakesLandOverflowsAndShakes() {
        val state = SeasonalSnowState(enabled = true, reducedMotion = false, initialPalette = SeasonalSnowPalette.Empty)
        val surface = state.registerSurface(insetPx = 10f, maxDepthPx = 10f, catchChance = 1f, seed = 5)
        state.updateBounds(surface, 100f, 200f, 500f, 260f, 1440f, 900f, visible = true, density = 1f)
        assertEquals(0f, surface.totalMass, 0.001f)
        assertTrue(state.tryLandFlake(160f, 194f, 202f, 4f, 0, 1440f, 900f, 1f))
        repeat(6) { state.stepPhysics(0.05f, 1440f, 900f, 1f) }
        assertTrue(surface.totalMass > 0f)
        assertEquals(0f, surface.bins.last(), 0.001f)
        repeat(45) { state.tryLandFlake(160f, 180f, 201f, 5f, 1, 1440f, 900f, 1f) }
        repeat(6) { state.stepPhysics(0.016f, 1440f, 900f, 1f) }
        assertTrue(state.shedActive.any { it })
        val before = surface.totalMass
        state.shakeSurface(surface, density = 1f, strength = 0.5f)
        assertTrue(surface.totalMass < before && surface.totalMass > 0f)
    }
}
