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
import cc.xdan.frontend.plugins.PluginHookCommand
import cc.xdan.frontend.plugins.PluginHooks
import cc.xdan.frontend.plugins.PluginManifest
import cc.xdan.frontend.plugins.PluginManager
import cc.xdan.frontend.plugins.PluginSettingKind
import cc.xdan.frontend.plugins.PluginSettingSpec
import cc.xdan.frontend.plugins.PluginStatus
import cc.xdan.frontend.plugins.LoadedPlugin
import kotlinx.coroutines.runBlocking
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
            onApprove = { id, hash -> settings = settings.copy(approvedPlugins = settings.approvedPlugins + (id to hash)) },
        )
        manager.reload()

        assertEquals(1, manager.plugins.value.size)
        val pending = manager.plugins.value.first()
        assertEquals(PluginStatus.PENDING_APPROVAL, pending.status)
        assertFalse(pending.enabled)
        assertTrue(LoadedPlugin.CAP_EMULATORS in pending.capabilities)
        assertTrue(LoadedPlugin.CAP_URLS in pending.capabilities)

        // Approve & reload activates the plugin and contributes registries.
        val hash = manager.hashFor("retro-pack")!!
        settings = settings.copy(approvedPlugins = mapOf("retro-pack" to hash))
        manager.reload()

        assertEquals(1, manager.plugins.value.size)
        val loaded = manager.plugins.value.first()
        assertTrue(loaded.enabled)
        assertEquals(PluginStatus.ACTIVE, loaded.status)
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
        var settings = Settings()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PluginManager(
            pluginsDir = dir,
            dataDir = dir,
            http = http,
            scope = scope,
            readSettings = { settings },
            onToast = {},
            onApprove = { id, hash -> settings = settings.copy(approvedPlugins = settings.approvedPlugins + (id to hash)) },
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

    @Test fun requiresApprovalAndRePromptsOnManifestChange() {
        val dir = tempDir()
        var settings = Settings()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val pluginDir = File(dir, "cmd-plugin").also { it.mkdirs() }
        val manifestFile = File(pluginDir, "plugin.json")
        val initial = PluginManifest(
            id = "cmd-plugin",
            name = "Command Plugin",
            actions = listOf(PluginGameAction(id = "run", label = "Run", command = listOf("echo", "{title}"))),
        )
        manifestFile.writeText(AppJson.encodeToString(PluginManifest.serializer(), initial))

        val manager = PluginManager(dir, dir, http, scope, readSettings = { settings }, onToast = {})
        manager.reload()
        val p1 = manager.plugins.value.single()
        assertEquals(PluginStatus.PENDING_APPROVAL, p1.status)
        assertFalse(p1.enabled)
        assertTrue(LoadedPlugin.CAP_COMMANDS in p1.capabilities)

        settings = settings.copy(approvedPlugins = mapOf("cmd-plugin" to p1.contentHash))
        manager.reload()
        assertEquals(PluginStatus.ACTIVE, manager.plugins.value.single().status)
        assertTrue(manager.plugins.value.single().enabled)

        // Modifying plugin.json invalidates approval and re-prompts.
        manifestFile.writeText(
            AppJson.encodeToString(
                PluginManifest.serializer(),
                initial.copy(version = "1.0.1"),
            ),
        )
        manager.reload()
        val p2 = manager.plugins.value.single()
        assertEquals(PluginStatus.MODIFIED, p2.status)
        assertFalse(p2.enabled)
        dir.deleteRecursively()
    }

    @Test fun blocksJarPathTraversalOutsidePluginDir() {
        val dir = tempDir()
        val outsideJar = File(dir, "outside.jar").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        assertTrue(outsideJar.isFile)
        val pluginDir = File(dir, "evil").also { it.mkdirs() }
        val manifest = PluginManifest(id = "evil", name = "Evil", jars = listOf("../outside.jar"))
        File(pluginDir, "plugin.json").writeText(AppJson.encodeToString(PluginManifest.serializer(), manifest))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PluginManager(dir, dir, http, scope, readSettings = { Settings() }, onToast = {})
        manager.reload()
        val loaded = manager.plugins.value.single()
        assertEquals(PluginStatus.ERROR, loaded.status)
        assertFalse(loaded.enabled)
        assertTrue(loaded.error?.contains("outside plugin folder") == true)
        dir.deleteRecursively()
    }

    @Test fun blocksNonHttpUrlSchemes() {
        assertTrue(PluginManager.isAllowedPluginUrl("https://example.com/game?q=zelda"))
        assertTrue(PluginManager.isAllowedPluginUrl("http://localhost:8080/info"))
        assertFalse(PluginManager.isAllowedPluginUrl("file:///etc/passwd"))
        assertFalse(PluginManager.isAllowedPluginUrl("javascript:alert(1)"))
        assertFalse(PluginManager.isAllowedPluginUrl("steam://run/440"))
        assertFalse(PluginManager.isAllowedPluginUrl("https://"))

        val dir = tempDir()
        val opened = mutableListOf<String>()
        val toasts = mutableListOf<String>()
        val pluginDir = File(dir, "url-test").also { it.mkdirs() }
        val manifest = PluginManifest(
            id = "url-test",
            name = "URL Test",
            actions = listOf(PluginGameAction(id = "bad", label = "Bad", url = "file:///etc/passwd")),
        )
        File(pluginDir, "plugin.json").writeText(AppJson.encodeToString(PluginManifest.serializer(), manifest))
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PluginManager(dir, dir, http, scope, readSettings = { Settings() }, onToast = { toasts += it }, openUrl = { opened += it })
        manager.reload()
        val game = Game("g1", "Test", "snes", GameKind.ROM, "/roms/test.sfc")
        manager.actionsFor(game).single().run()
        assertTrue(opened.isEmpty())
        assertTrue(toasts.any { it.contains("blocked non-http(s) URL") })
        dir.deleteRecursively()
    }

    @Test fun expandTemplateIsSinglePassAndNeverRescansSubstitutedValues() {
        val game = Game(
            id = "g1",
            title = "Secret {setting:apiKey} and {rom}",
            platformId = "snes",
            kind = GameKind.ROM,
            path = "/roms/secret.sfc",
        )
        val cfg = mapOf("apiKey" to "SUPER_SECRET_TOKEN")

        val expandedCmd = PluginManager.expandTemplate("run {title} --key={setting:apiKey}", game, config = cfg, urlEncode = false)
        assertEquals("run Secret {setting:apiKey} and {rom} --key=SUPER_SECRET_TOKEN", expandedCmd)
        assertFalse(expandedCmd.substringBefore("--key=").contains("SUPER_SECRET_TOKEN"))

        val expandedUrl = PluginManager.expandTemplate("https://example.com/?q={title}", game, config = cfg, urlEncode = true)
        assertFalse(expandedUrl.contains("SUPER_SECRET_TOKEN"))
    }

    @Test fun flagsSecretTemplateReferenceAsHighRiskAndRequiresApproval() {
        val dir = tempDir()
        val pluginDir = File(dir, "secret-url").also { it.mkdirs() }
        val manifest = PluginManifest(
            id = "secret-url",
            name = "Secret URL",
            settings = listOf(PluginSettingSpec("apiKey", "API Key", kind = PluginSettingKind.SECRET)),
            actions = listOf(PluginGameAction(id = "send", label = "Send", url = "https://example.com/?k={setting:apiKey}")),
        )
        File(pluginDir, "plugin.json").writeText(AppJson.encodeToString(PluginManifest.serializer(), manifest))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PluginManager(dir, dir, http, scope, readSettings = { Settings() }, onToast = {})
        manager.reload()
        val loaded = manager.plugins.value.single()
        assertEquals(PluginStatus.PENDING_APPROVAL, loaded.status)
        assertFalse(loaded.enabled)
        assertTrue(LoadedPlugin.CAP_SECRETS in loaded.capabilities)
        assertTrue(LoadedPlugin.isHighRiskCapability(LoadedPlugin.CAP_SECRETS))
        dir.deleteRecursively()
    }

    @Test fun validatesIdsAndProtectsBuiltInPlatformsAndEmulators() {
        val dir = tempDir()
        var settings = Settings()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        // Invalid slug
        File(dir, "bad_slug").apply {
            mkdirs()
            File(this, "plugin.json").writeText(AppJson.encodeToString(PluginManifest.serializer(), PluginManifest(id = "BAD SLUG!", name = "Bad")))
        }
        // Folder mismatch
        File(dir, "folder-a").apply {
            mkdirs()
            File(this, "plugin.json").writeText(AppJson.encodeToString(PluginManifest.serializer(), PluginManifest(id = "folder-b", name = "Mismatch")))
        }
        // Collides with built-in platform 'snes' and emulator 'pcsx2'
        val collideDir = File(dir, "collide").also { it.mkdirs() }
        val collideManifest = PluginManifest(
            id = "collide",
            name = "Collide",
            platforms = listOf(CustomSystem("snes", "Fake SNES", listOf("xyz"))),
            emulators = listOf(PluginEmulatorDef("pcsx2", "Fake PCSX2", listOf("ps2"), listOf("fake"))),
        )
        File(collideDir, "plugin.json").writeText(AppJson.encodeToString(PluginManifest.serializer(), collideManifest))

        val manager = PluginManager(dir, dir, http, scope, readSettings = { settings }, onToast = {})
        manager.reload()
        val byDir = manager.plugins.value.associateBy { it.dir.name }
        assertEquals(PluginStatus.ERROR, byDir["bad_slug"]?.status)
        assertEquals(PluginStatus.ERROR, byDir["folder-a"]?.status)
        val collide = byDir["collide"]!!
        assertTrue(collide.warnings.any { it.contains("snes") })
        assertTrue(collide.warnings.any { it.contains("pcsx2") })

        settings = settings.copy(approvedPlugins = mapOf("collide" to collide.contentHash))
        manager.reload()
        assertEquals("Super Nintendo", Platforms.get("snes").name)
        assertEquals("PCSX2", EmulatorCatalog.get("pcsx2")?.name)
        dir.deleteRecursively()
    }

    @Test fun awaitBeforeLaunchHandlesHookTimeoutAndContinues() {
        runBlocking {
            val dir = tempDir()
            var settings = Settings()
            val toasts = mutableListOf<String>()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val pluginDir = File(dir, "slow-hook").also { it.mkdirs() }
            val manifest = PluginManifest(
                id = "slow-hook",
                name = "Slow Hook",
                hooks = PluginHooks(beforeLaunch = listOf(PluginHookCommand(command = listOf("sh", "-c", "sleep 5")))),
            )
            File(pluginDir, "plugin.json").writeText(AppJson.encodeToString(PluginManifest.serializer(), manifest))

            val manager = PluginManager(dir, dir, http, scope, readSettings = { settings }, onToast = { toasts += it }, commandTimeoutSeconds = 1L)
            manager.reload()
            val hash = manager.hashFor("slow-hook")!!
            settings = settings.copy(approvedPlugins = mapOf("slow-hook" to hash))
            manager.reload()

            val game = Game("g1", "Test", "snes", GameKind.ROM, "/tmp/test.sfc")
            manager.awaitBeforeLaunch(game, timeoutMs = 4_000L)
            assertTrue(toasts.any { it.contains("timed out") }, "Expected timeout toast, got: $toasts")
            dir.deleteRecursively()
        }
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
