package cc.xdan.frontend

import cc.xdan.frontend.data.SettingsMigration
import cc.xdan.frontend.model.CURRENT_SCHEMA_VERSION
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.GameMeta
import cc.xdan.frontend.model.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ensures legacy settings & library JSON migrate cleanly without losing user data. */
class MigrationTest {
    @Test fun migratesLegacySettingsJsonWithoutSchemaVersion() {
        val legacyJson = """
            {
              "onboardingComplete": true,
              "themeMode": "DARK",
              "seedColor": 4284177366,
              "romFolders": [{ "path": "/games/roms" }],
              "unknownFutureField": "should-be-ignored"
            }
        """.trimIndent()
        // 4284177366 == 0xFF5B5BD6 (pre-branding legacy purple seed)
        val migrated = SettingsMigration.decodeAndMigrate(legacyJson)
        assertEquals(CURRENT_SCHEMA_VERSION, migrated.schemaVersion)
        assertTrue(migrated.onboardingComplete)
        assertEquals(ThemeMode.DARK, migrated.themeMode)
        assertEquals(0xFF6750A4L, migrated.seedColor, "Legacy seed migrates to Arcade Violet")
        assertEquals(listOf("/games/roms"), migrated.romFolders.map { it.path })
        assertTrue(migrated.ambientBackdrop, "New ambientBackdrop defaults to true")
        assertTrue(migrated.vibrantPalette, "New vibrantPalette defaults to true")
        assertEquals(emptyList(), migrated.collections, "Legacy settings without collections default to emptyList")
    }

    @Test fun decodesLegacyLibraryAndNormalizesTagsAndNotes() {
        val legacyLibrary = """
            [
              {
                "id": "old-1",
                "title": "Chrono Trigger",
                "platformId": "snes",
                "path": "/roms/snes/ct.sfc",
                "favorite": true
              },
              {
                "id": "new-2",
                "title": "Metroid Prime",
                "platformId": "gc",
                "path": "/roms/gc/mp.rvz",
                "tags": ["  Sci-Fi ", "sci-fi", "", "Classic"],
                "notes": "   "
              }
            ]
        """.trimIndent()
        val games = SettingsMigration.decodeLibrary(legacyLibrary)
        assertEquals(2, games.size)
        assertEquals(emptyList(), games[0].tags)
        assertNull(games[0].notes)
        assertEquals(listOf("Sci-Fi", "Classic"), games[1].tags)
        assertNull(games[1].notes)
    }

    @Test fun controllerTagNotesAndMetadataMutations() {
        if (System.getenv("MF_DATA_DIR") == null) return
        val app = AppController()
        app.library.update { listOf(Game("m1", "Demo Game", "snes", path = "/roms/demo.sfc")) }

        app.addTag("m1", "  Co-op ")
        app.addTag("m1", "co-op") // duplicate (case-insensitive) ignored
        app.addTag("m1", "Backlog")
        assertEquals(listOf("Co-op", "Backlog"), app.library.get("m1")!!.tags)

        app.removeTag("m1", "CO-OP")
        assertEquals(listOf("Backlog"), app.library.get("m1")!!.tags)

        app.setNotes("m1", "Use CRT shader")
        assertEquals("Use CRT shader", app.library.get("m1")!!.notes)

        app.updateMetadata(
            id = "m1",
            title = "Demo Game DX",
            meta = GameMeta(developer = "Retro Studio", releaseYear = 1995, genres = listOf("RPG")),
            tags = listOf("Completed", "completed", "Masterpiece"),
            notes = "100% cleared",
        )
        val updated = app.library.get("m1")!!
        assertEquals("Demo Game DX", updated.title)
        assertTrue(updated.titleLocked)
        assertEquals("Retro Studio", updated.meta.developer)
        assertEquals(1995, updated.meta.releaseYear)
        assertEquals(listOf("Completed", "Masterpiece"), updated.tags)
        assertEquals("100% cleared", updated.notes)
        app.shutdown()
    }
}
