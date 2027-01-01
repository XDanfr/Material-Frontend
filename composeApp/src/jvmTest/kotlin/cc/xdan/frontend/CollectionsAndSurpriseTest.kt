package cc.xdan.frontend

import cc.xdan.frontend.data.AppPaths
import cc.xdan.frontend.data.SettingsMigration
import cc.xdan.frontend.model.CustomCollection
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameKind
import cc.xdan.frontend.model.Settings
import cc.xdan.frontend.ui.bigscreen.buildShelves
import cc.xdan.frontend.ui.library.Collection
import cc.xdan.frontend.ui.library.LibraryQuery
import cc.xdan.frontend.ui.library.QuickFilter
import cc.xdan.frontend.ui.library.SurprisePicker
import cc.xdan.frontend.ui.library.SurprisePool
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Covers Wave 2 custom collections CRUD, shelves, migration safety, Gradle test isolation, and Surprise Me picker. */
class CollectionsAndSurpriseTest {
    @Test fun gradleIsolatesTestDataDirectory() {
        val envDir = System.getenv("MF_DATA_DIR")
        assertNotNull(envDir, "Gradle jvmTest should automatically provide MF_DATA_DIR")
        assertTrue(envDir.isNotBlank(), "MF_DATA_DIR should not be blank")
        assertEquals(
            java.io.File(envDir).canonicalPath,
            AppPaths.root.canonicalPath,
            "AppPaths.root must point to the isolated test-data directory",
        )
    }

    @Test fun customCollectionsCrudAndCleanup() {
        val app = AppController()
        app.library.update {
            listOf(
                Game("g1", "Super Metroid", "snes", path = "/roms/sm.sfc"),
                Game("g2", "Hollow Knight", "steam", kind = GameKind.STEAM, path = "367520"),
            )
        }

        assertNull(app.createCollection("   "), "Blank collection name should be rejected")

        val cozy = app.createCollection("  Cozy Weekend ", 0xFFE8A33DL, "star")
        assertNotNull(cozy)
        assertEquals("Cozy Weekend", cozy.name)
        assertEquals(0xFFE8A33DL, cozy.colorArgb)
        assertEquals("star", cozy.iconName)
        assertEquals(1, app.settings.value.collections.size)

        app.toggleGameInCollection(cozy.id, "g1")
        app.toggleGameInCollection(cozy.id, "g2")
        assertEquals(setOf("g1", "g2"), app.settings.value.collections.first().gameIds)

        app.toggleGameInCollection(cozy.id, "g1")
        assertEquals(setOf("g2"), app.settings.value.collections.first().gameIds)

        app.renameCollection(cozy.id, "  Indie Gems ")
        app.renameCollection(cozy.id, "   ") // blank rename ignored
        assertEquals("Indie Gems", app.settings.value.collections.first().name)

        // Removing a game from library also cleans its ID from collections
        app.removeGames(setOf("g2"))
        assertEquals(emptySet(), app.settings.value.collections.first().gameIds)

        app.deleteCollection(cozy.id)
        assertTrue(app.settings.value.collections.isEmpty())
        app.shutdown()
    }

    @Test fun customCollectionFilteringAndBigScreenShelves() {
        val games = listOf(
            Game("g1", "Chrono Trigger", "snes", path = "/roms/ct.sfc", favorite = true),
            Game("g2", "Celeste", "steam", kind = GameKind.STEAM, path = "504230"),
            Game("g3", "Uninstalled Title", "steam", kind = GameKind.STEAM, path = "999", installed = false),
            Game("g4", "Hidden Title", "snes", path = "/roms/hidden.sfc", hidden = true),
        )
        val rpgs = CustomCollection("c1", "RPGs", 0xFF6750A4L, "star", gameIds = setOf("g1", "g3", "g4"))
        val emptyCol = CustomCollection("c2", "Empty Shelf", 0xFF006A6AL, "folder", gameIds = setOf("g3", "g4"))

        // LibraryQuery.filter excludes hidden games even if in collection, and composes with QuickFilter
        assertEquals(
            listOf("g1", "g3"),
            LibraryQuery.filter(games, Collection.All, "", customCollection = rpgs).map { it.id },
        )
        assertEquals(
            listOf("g1"),
            LibraryQuery.filter(games, Collection.All, "", QuickFilter.INSTALLED, customCollection = rpgs).map { it.id },
        )

        // BigScreen shelves only surface non-empty installed collections
        val shelves = buildShelves(games, listOf(rpgs, emptyCol))
        val rpgShelf = shelves.firstOrNull { it.title == "RPGs" }
        assertNotNull(rpgShelf)
        assertEquals(listOf("g1"), rpgShelf.games.map { it.id })
        assertEquals(0xFF6750A4L, rpgShelf.colorArgb)
        assertFalse(shelves.any { it.title == "Empty Shelf" }, "Empty/uninstalled-only collections should not create BigScreen shelves")
    }

    @Test fun customCollectionsMigrationRoundTrip() {
        val withCollections = Settings(
            onboardingComplete = true,
            collections = listOf(
                CustomCollection("c1", "Couch Co-op", 0xFFC2185BL, "gamepad", setOf("g1", "g2")),
            ),
        )
        val encoded = cc.xdan.frontend.data.AppJson.encodeToString(Settings.serializer(), withCollections)
        val decoded = SettingsMigration.decodeAndMigrate(encoded)
        assertEquals(withCollections.collections, decoded.collections)
    }

    @Test fun surprisePickerDeterminismAndEdgeCases() {
        // Empty library -> null
        assertNull(SurprisePicker.pick(emptyList(), SurprisePool.CURRENT, random = Random(42)))

        // Only uninstalled or hidden games -> null
        val unplayable = listOf(
            Game("u1", "Not Installed", "steam", kind = GameKind.STEAM, path = "1", installed = false),
            Game("h1", "Hidden", "snes", path = "/h.sfc", installed = true, hidden = true),
        )
        assertNull(SurprisePicker.pick(unplayable, SurprisePool.CURRENT, random = Random(42)))

        val mixed = listOf(
            Game("p1", "Played Game", "snes", path = "/1.sfc", installed = true, lastPlayed = 1000L, playTimeSeconds = 600L, favorite = false),
            Game("u1", "Uninstalled Game", "steam", kind = GameKind.STEAM, path = "1", installed = false, favorite = true),
            Game("h1", "Hidden Game", "snes", path = "/h.sfc", installed = true, hidden = true, favorite = true),
            Game("f1", "Fav Unplayed", "gba", path = "/2.gba", installed = true, favorite = true),
            Game("n1", "Fresh Unplayed", "nes", path = "/3.nes", installed = true, favorite = false),
        )

        // Determinism with seeded Random + installed-only filter
        val first = SurprisePicker.pick(mixed, SurprisePool.CURRENT, random = Random(123))
        val second = SurprisePicker.pick(mixed, SurprisePool.CURRENT, random = Random(123))
        assertNotNull(first)
        assertEquals(first.id, second?.id)
        assertTrue(first.installed && !first.hidden)

        // Never picks uninstalled or hidden across many seeds
        repeat(40) { seed ->
            val picked = SurprisePicker.pick(mixed, SurprisePool.CURRENT, random = Random(seed))
            assertNotNull(picked)
            assertTrue(picked.id in setOf("p1", "f1", "n1"))
        }

        // UNPLAYED pool only picks installed unplayed games
        repeat(20) { seed ->
            val picked = SurprisePicker.pick(mixed, SurprisePool.UNPLAYED, random = Random(seed))
            assertNotNull(picked)
            assertTrue(picked.id in setOf("f1", "n1"))
        }

        // FAVORITES pool only picks installed non-hidden favourites
        repeat(20) { seed ->
            val picked = SurprisePicker.pick(mixed, SurprisePool.FAVORITES, random = Random(seed))
            assertEquals("f1", picked?.id)
        }

        // excludeId avoids repeating when > 1 candidate exists
        val reroll = SurprisePicker.pick(mixed, SurprisePool.UNPLAYED, excludeId = "f1", random = Random(99))
        assertEquals("n1", reroll?.id)

        // When only 1 eligible game exists, excludeId still returns it
        val sole = SurprisePicker.pick(mixed, SurprisePool.FAVORITES, excludeId = "f1", random = Random(99))
        assertEquals("f1", sole?.id)
    }
}
