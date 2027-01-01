package cc.xdan.frontend

import cc.xdan.frontend.data.SettingsMigration
import cc.xdan.frontend.model.SeasonalSchedule
import cc.xdan.frontend.model.Settings
import java.time.LocalDate
import java.time.Month
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Verifies automatic Dec 1 enable / Jan 1 disable schedule for Seasonal Touches snow. */
class SeasonalScheduleTest {

    @Test
    fun decemberIsDefaultOnAndUsesDecPeriod() {
        val dec1 = LocalDate.of(2026, Month.DECEMBER, 1)
        val dec25 = LocalDate.of(2026, Month.DECEMBER, 25)
        val dec31 = LocalDate.of(2026, Month.DECEMBER, 31)

        assertTrue(SeasonalSchedule.isSeasonalTouchesSeason(dec1))
        assertTrue(SeasonalSchedule.isSeasonalTouchesSeason(dec25))
        assertTrue(SeasonalSchedule.isSeasonalTouchesSeason(dec31))

        assertEquals("2026-dec", SeasonalSchedule.seasonPeriod(dec1))
        assertEquals("2026-dec", SeasonalSchedule.seasonPeriod(dec31))

        assertTrue(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = null, storedPeriod = null, today = dec1))
        assertTrue(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = null, storedPeriod = null, today = dec25))
    }

    @Test
    fun jan1AutoDisablesLegacyAndDecemberSettings() {
        val jan1 = LocalDate.of(2027, Month.JANUARY, 1)

        assertFalse(SeasonalSchedule.isSeasonalTouchesSeason(jan1))
        assertEquals("2027-off", SeasonalSchedule.seasonPeriod(jan1))

        // Fresh install on Jan 1
        assertFalse(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = null, storedPeriod = null, today = jan1))
        // Legacy settings.json where seasonalTouches=true and seasonalTouchesPeriod=null
        assertFalse(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = true, storedPeriod = null, today = jan1))
        // Previous December period stored as enabled
        assertFalse(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = true, storedPeriod = "2026-dec", today = jan1))

        // Migration also auto-disables legacy JSON on Jan 1
        val legacyJson = """{ "seasonalTouches": true }"""
        val migrated = SettingsMigration.decodeAndMigrate(legacyJson, today = jan1)
        assertFalse(migrated.seasonalTouches)
    }

    @Test
    fun manualToggleOnInJanuaryStaysOnForOffSeasonPeriod() {
        val jan1 = LocalDate.of(2027, Month.JANUARY, 1)
        val jul15 = LocalDate.of(2027, Month.JULY, 15)
        val nov30 = LocalDate.of(2027, Month.NOVEMBER, 30)
        val period = SeasonalSchedule.seasonPeriod(jan1)

        assertEquals("2027-off", period)
        assertTrue(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = true, storedPeriod = period, today = jan1))
        assertTrue(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = true, storedPeriod = period, today = jul15))
        assertTrue(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = true, storedPeriod = period, today = nov30))

        val migrated = SettingsMigration.migrate(
            Settings(seasonalTouches = true, seasonalTouchesPeriod = period),
            today = jul15,
        )
        assertTrue(migrated.seasonalTouches)
    }

    @Test
    fun manualToggleOffInDecemberStaysOffForThatDecember() {
        val dec5 = LocalDate.of(2026, Month.DECEMBER, 5)
        val dec25 = LocalDate.of(2026, Month.DECEMBER, 25)
        val period = SeasonalSchedule.seasonPeriod(dec5)

        assertEquals("2026-dec", period)
        assertFalse(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = false, storedPeriod = period, today = dec5))
        assertFalse(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = false, storedPeriod = period, today = dec25))
    }

    @Test
    fun nextDecemberAutoReEnablesRegardlessOfPriorPeriodOverrides() {
        val dec1Next = LocalDate.of(2027, Month.DECEMBER, 1)

        assertEquals("2027-dec", SeasonalSchedule.seasonPeriod(dec1Next))
        assertTrue(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = false, storedPeriod = "2027-off", today = dec1Next))
        assertTrue(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = false, storedPeriod = "2026-dec", today = dec1Next))
        assertTrue(SeasonalSchedule.resolveSeasonalTouches(storedEnabled = false, storedPeriod = null, today = dec1Next))

        val migrated = SettingsMigration.migrate(
            Settings(seasonalTouches = false, seasonalTouchesPeriod = "2027-off"),
            today = dec1Next,
        )
        assertTrue(migrated.seasonalTouches)
    }
}
