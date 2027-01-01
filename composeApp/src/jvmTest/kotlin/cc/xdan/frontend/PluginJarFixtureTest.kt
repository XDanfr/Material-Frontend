package cc.xdan.frontend

import cc.xdan.frontend.data.AppJson
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.Settings
import cc.xdan.frontend.plugins.PluginManifest
import cc.xdan.frontend.plugins.PluginManager
import cc.xdan.frontend.plugins.PluginStatus
import cc.xdan.frontend.scraper.createHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.tools.ToolProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tier 2 JVM JAR plugin fixture tests (compiled dynamically at test time so no binary JARs sit in git).
 * Covers load/unload, library source, scraper, game action, lifecycle listener, throwing partial load
 * cleanup, and manifest/JAR id mismatch rejection.
 */
class PluginJarFixtureTest {
    private val http = createHttpClient()

    private fun buildJar(targetJar: File, sources: Map<String, String>, serviceClasses: List<String>) {
        val compiler = ToolProvider.getSystemJavaCompiler()
            ?: error("JDK compiler not available for Tier 2 plugin fixture test")
        val workDir = Files.createTempDirectory("mf-jar-build").toFile()
        val srcDir = File(workDir, "src").also { it.mkdirs() }
        val outDir = File(workDir, "out").also { it.mkdirs() }

        val srcFiles = sources.map { (name, code) ->
            File(srcDir, name).also {
                it.parentFile?.mkdirs()
                it.writeText(code)
            }
        }
        val cp = System.getProperty("java.class.path")
        val args = listOf("-cp", cp, "-d", outDir.absolutePath) + srcFiles.map { it.absolutePath }
        val rc = compiler.run(null, null, null, *args.toTypedArray())
        assertEquals(0, rc, "Fixture Java compilation failed")

        JarOutputStream(targetJar.outputStream()).use { jos ->
            outDir.walkTopDown().filter { it.isFile }.forEach { f ->
                val rel = f.relativeTo(outDir).invariantSeparatorsPath
                jos.putNextEntry(JarEntry(rel))
                jos.write(f.readBytes())
                jos.closeEntry()
            }
            jos.putNextEntry(JarEntry("META-INF/services/cc.xdan.frontend.plugins.FrontendPlugin"))
            jos.write((serviceClasses.joinToString("\n") + "\n").toByteArray())
            jos.closeEntry()
        }
        workDir.deleteRecursively()
    }

    @Test fun loadsRunsAndUnloadsTier2JarPlugin() {
        runBlocking {
        val root = Files.createTempDirectory("mf-tier2-ok").toFile()
        val pluginDir = File(root, "fixture-jar").also { it.mkdirs() }
        val marker = File(root, "events.log")
        val jar = File(pluginDir, "fixture.jar")

        val javaCode = """
            package testfixture;
            import cc.xdan.frontend.model.*;
            import cc.xdan.frontend.plugins.*;
            import cc.xdan.frontend.scraper.ScrapeResult;
            import kotlin.coroutines.Continuation;
            import java.io.*;
            import java.nio.file.*;
            import java.util.*;

            public class FixturePlugin implements FrontendPlugin {
                private void log(String s) {
                    try {
                        Files.writeString(
                            Path.of("${marker.absolutePath.replace("\\", "\\\\")}"),
                            s + "\n",
                            StandardOpenOption.CREATE,
                            StandardOpenOption.APPEND
                        );
                    } catch (IOException e) { throw new RuntimeException(e); }
                }

                @Override public String getId() { return "fixture-jar"; }
                @Override public void onLoad(PluginContext context) { log("load:" + context.getPluginId()); }
                @Override public void onUnload() { log("unload"); }

                @Override public List<PluginLibrarySource> librarySources() {
                    return List.of(new PluginLibrarySource() {
                        @Override public String getId() { return "src"; }
                        @Override public String getLabel() { return "Fixture Source"; }
                        @Override public Object scan(PluginContext ctx, Continuation<? super List<Game>> cont) {
                            Game g = new Game(
                                "fx-1", "Fixture Game", "snes", GameKind.ROM, "/fx/game.sfc",
                                0L, null, 0L, null, 0L, 0, false, false, null, null,
                                new GameMeta(), new GameAssets(), false, false, null, null, null, null, null, true, Set.of(), List.of(), null
                            );
                            return List.of(g);
                        }
                    });
                }

                @Override public List<PluginScraper> scrapers() {
                    return List.of(new PluginScraper() {
                        @Override public String getId() { return "scr"; }
                        @Override public String getName() { return "Fixture Scraper"; }
                        @Override public boolean configured(PluginContext ctx) { return true; }
                        @Override public Object scrape(Game game, PluginContext ctx, Continuation<? super ScrapeResult> cont) {
                            return new ScrapeResult("Scraped Title", new GameMeta(), null, null, null, null);
                        }
                    });
                }

                @Override public List<PluginGameActionHandler> gameActions() {
                    return List.of(new PluginGameActionHandler() {
                        @Override public String getId() { return "act"; }
                        @Override public String getLabel() { return "Fixture Action"; }
                        @Override public boolean appliesTo(Game game) { return true; }
                        @Override public Object execute(Game game, PluginContext ctx, Continuation<? super kotlin.Unit> cont) {
                            log("action:" + game.getId());
                            return kotlin.Unit.INSTANCE;
                        }
                    });
                }

                @Override public List<PluginLifecycleListener> lifecycleListeners() {
                    return List.of(new PluginLifecycleListener() {
                        @Override public Object onBeforeLaunch(Game game, PluginContext ctx, Continuation<? super kotlin.Unit> cont) {
                            log("before:" + game.getId());
                            return kotlin.Unit.INSTANCE;
                        }
                        @Override public Object onAfterExit(Game game, long durationSeconds, PluginContext ctx, Continuation<? super kotlin.Unit> cont) {
                            log("after:" + durationSeconds);
                            return kotlin.Unit.INSTANCE;
                        }
                    });
                }
            }
        """.trimIndent()

        buildJar(jar, mapOf("testfixture/FixturePlugin.java" to javaCode), listOf("testfixture.FixturePlugin"))
        File(pluginDir, "plugin.json").writeText(
            AppJson.encodeToString(PluginManifest.serializer(), PluginManifest(id = "fixture-jar", name = "Fixture JAR")),
        )

        var settings = Settings()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PluginManager(root, root, http, scope, readSettings = { settings }, onToast = {})

        // Starts pending approval until explicitly approved.
        manager.reload()
        val pending = manager.plugins.value.single()
        assertEquals(PluginStatus.PENDING_APPROVAL, pending.status)
        assertTrue(pending.hasJar)
        assertFalse(marker.exists())

        // Approve and reload.
        settings = settings.copy(approvedPlugins = mapOf("fixture-jar" to pending.contentHash))
        manager.reload()
        val loaded = manager.plugins.value.single()
        assertEquals(PluginStatus.ACTIVE, loaded.status)
        assertTrue(loaded.enabled)
        assertEquals(1, loaded.jarEntryCount)

        // Library source
        val scanned = manager.scanLibrarySources()
        assertEquals(listOf("Fixture Game"), scanned.map { it.title })

        // Scraper
        assertEquals(listOf("Fixture Scraper"), manager.activeScrapers().map { it.first.name })

        // Action
        val game = scanned.single()
        val actions = manager.actionsFor(game)
        assertEquals(listOf("Fixture Action"), actions.map { it.label })
        actions.single().run()

        // Lifecycle
        manager.awaitBeforeLaunch(game)
        manager.onAfterExit(game, 42L)
        Thread.sleep(200)

        // Shutdown calls onUnload
        manager.shutdown()
        val events = marker.readLines()
        assertTrue("load:fixture-jar" in events, "Events: $events")
        assertTrue("action:fx-1" in events, "Events: $events")
        assertTrue("before:fx-1" in events, "Events: $events")
        assertTrue("after:42" in events, "Events: $events")
        assertTrue("unload" in events, "Events: $events")
        root.deleteRecursively()
        }
    }

    @Test fun partialJarLoadFailureUnloadsFirstProviderAndRejectsMismatch() {
        val root = Files.createTempDirectory("mf-tier2-fail").toFile()
        val pluginDir = File(root, "partial-fail").also { it.mkdirs() }
        val marker = File(root, "partial.log")
        val jar = File(pluginDir, "partial.jar")

        val first = """
            package testfail;
            import cc.xdan.frontend.plugins.*;
            import java.io.*;
            import java.nio.file.*;
            public class FirstPlugin implements FrontendPlugin {
                private void log(String s) {
                    try {
                        Files.writeString(
                            Path.of("${marker.absolutePath.replace("\\", "\\\\")}"),
                            s + "\n",
                            StandardOpenOption.CREATE,
                            StandardOpenOption.APPEND
                        );
                    } catch (IOException e) { throw new RuntimeException(e); }
                }
                @Override public String getId() { return "partial-fail.one"; }
                @Override public void onLoad(PluginContext ctx) { log("first-load"); }
                @Override public void onUnload() { log("first-unload"); }
            }
        """.trimIndent()
        val second = """
            package testfail;
            import cc.xdan.frontend.plugins.*;
            public class SecondPlugin implements FrontendPlugin {
                @Override public String getId() { return "partial-fail.two"; }
                @Override public void onLoad(PluginContext ctx) { throw new RuntimeException("boom"); }
            }
        """.trimIndent()

        buildJar(
            jar,
            mapOf("testfail/FirstPlugin.java" to first, "testfail/SecondPlugin.java" to second),
            listOf("testfail.FirstPlugin", "testfail.SecondPlugin"),
        )
        File(pluginDir, "plugin.json").writeText(
            AppJson.encodeToString(PluginManifest.serializer(), PluginManifest(id = "partial-fail", name = "Partial Fail")),
        )

        val mismatchDir = File(root, "mismatch").also { it.mkdirs() }
        val mismatchJar = File(mismatchDir, "mismatch.jar")
        val mismatch = """
            package testmis;
            import cc.xdan.frontend.plugins.*;
            public class WrongIdPlugin implements FrontendPlugin {
                @Override public String getId() { return "spoofed-id"; }
            }
        """.trimIndent()
        buildJar(mismatchJar, mapOf("testmis/WrongIdPlugin.java" to mismatch), listOf("testmis.WrongIdPlugin"))
        File(mismatchDir, "plugin.json").writeText(
            AppJson.encodeToString(PluginManifest.serializer(), PluginManifest(id = "mismatch", name = "Mismatch")),
        )

        var settings = Settings()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = PluginManager(root, root, http, scope, readSettings = { settings }, onToast = {})
        manager.reload()
        val hashes = manager.plugins.value.associate { it.manifest.id to it.contentHash }
        settings = settings.copy(approvedPlugins = hashes)
        manager.reload()

        val byId = manager.plugins.value.associateBy { it.manifest.id }
        assertEquals(PluginStatus.ERROR, byId["partial-fail"]?.status)
        assertTrue(byId["partial-fail"]?.error?.contains("boom") == true)
        assertEquals(listOf("first-load", "first-unload"), marker.readLines())

        assertEquals(PluginStatus.ERROR, byId["mismatch"]?.status)
        assertTrue(byId["mismatch"]?.error?.contains("does not match manifest id") == true)
        root.deleteRecursively()
    }
}
