package cc.xdan.frontend.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import cc.xdan.frontend.AppController
import cc.xdan.frontend.CoreInstallProgress
import cc.xdan.frontend.ScanState
import cc.xdan.frontend.data.AppPaths
import cc.xdan.frontend.emulators.Launchers
import cc.xdan.frontend.model.LibraryView
import cc.xdan.frontend.model.Settings
import cc.xdan.frontend.model.SortOrder
import cc.xdan.frontend.model.ThemeMode
import cc.xdan.frontend.model.UiMode
import cc.xdan.frontend.model.Usage
import cc.xdan.frontend.model.VideoFilter
import cc.xdan.frontend.scraper.ScrapeProgress
import cc.xdan.frontend.model.SeasonalSchedule
import cc.xdan.frontend.ui.theme.LocalApp
import cc.xdan.frontend.ui.theme.curatedPalettes
import kotlinx.coroutines.launch

/*
 * One description of every setting, rendered three ways: the Settings screen (Library view),
 * the Settings tab in Big Screen and the Settings category in XMB. All three read and write the
 * same Settings, so a change anywhere shows everywhere. Complex editors (folders, emulators, cores,
 * API keys, BIOS) are desktop panels; controller modes show what they hold and point to them.
 */

sealed interface SettingItem {
    val key: String
    val title: String
    val subtitle: String?
    val keywords: List<String> get() = emptyList()
}

/** Non-interactive section divider / subheader (e.g. "Danger zone" in About). */
data class HeaderSetting(
    override val key: String,
    override val title: String,
    override val subtitle: String? = null,
    val danger: Boolean = false,
) : SettingItem

data class ToggleSetting(
    override val key: String,
    override val title: String,
    override val subtitle: String?,
    val value: Boolean,
    val onChange: (Boolean) -> Unit,
    val enabled: Boolean = true,
    override val keywords: List<String> = emptyList(),
) : SettingItem

enum class ChoiceStyle { SEGMENTED, ACCENT }

data class ChoiceSetting(
    override val key: String,
    override val title: String,
    override val subtitle: String?,
    val labels: List<String>,
    val selected: Int,
    val onSelect: (Int) -> Unit,
    val style: ChoiceStyle = ChoiceStyle.SEGMENTED,
    val values: List<Long> = emptyList(),
    override val keywords: List<String> = emptyList(),
) : SettingItem {
    val selectedLabel get() = labels.getOrNull(selected) ?: ""
}

data class ActionSetting(
    override val key: String,
    override val title: String,
    override val subtitle: String?,
    val button: String,
    val run: () -> Unit,
    val destructive: Boolean = false,
    val confirm: String? = null,
    val enabled: Boolean = true,
    val busy: Boolean = false,
    val progress: Float? = null,
    val status: String? = null,
    override val keywords: List<String> = emptyList(),
) : SettingItem

data class InfoSetting(
    override val key: String,
    override val title: String,
    override val subtitle: String?,
    override val keywords: List<String> = emptyList(),
) : SettingItem

/** Desktop-only editor; controller modes show [summary] instead. */
data class PanelSetting(
    override val key: String,
    override val title: String,
    override val subtitle: String?,
    val summary: String,
    override val keywords: List<String> = emptyList(),
    val panel: @Composable () -> Unit,
) : SettingItem

data class SettingsGroup(val section: SettingsSection, val items: List<SettingItem>)

/** Curated M3E accent palettes (hex values preserved for backward compatibility). */
val accentSeeds: List<Pair<String, Long>> = curatedPalettes.map { it.name to it.seedArgb }

/** Sections shown for this usage (emulation-only sections hidden for PC-games-only users). */
fun visibleSections(s: Settings): List<SettingsSection> = SettingsSection.entries.filter {
    !(s.usage == Usage.GAMES && it in setOf(SettingsSection.EMULATORS, SettingsSection.CORES, SettingsSection.PLAYBACK, SettingsSection.BIOS))
}

@Composable
fun settingsGroups(mode: UiMode): List<SettingsGroup> {
    val app = LocalApp.current
    val s by app.settings.state.collectAsState()
    val pads by app.controllers.controllers.collectAsState()
    val games by app.library.state.collectAsState()
    val loadedPlugins by app.plugins.plugins.collectAsState()
    val pluginsReloading by app.plugins.reloading.collectAsState()
    val scan by app.scan.collectAsState()
    val scanningEmulators by app.scanningEmulators.collectAsState()
    val coreInstall by app.coreInstall.collectAsState()
    val scrape by app.scraper.progress.collectAsState()
    return visibleSections(s).map { section ->
        SettingsGroup(
            section,
            items(
                app = app,
                s = s,
                section = section,
                mode = mode,
                padCount = pads.size,
                gameCount = games.size,
                loadedPlugins = loadedPlugins,
                pluginsReloading = pluginsReloading,
                scan = scan,
                scanningEmulators = scanningEmulators,
                coreInstall = coreInstall,
                scrape = scrape,
            ),
        )
    }
}

private fun items(
    app: AppController,
    s: Settings,
    section: SettingsSection,
    mode: UiMode,
    padCount: Int,
    gameCount: Int,
    loadedPlugins: List<cc.xdan.frontend.plugins.LoadedPlugin>,
    pluginsReloading: Boolean,
    scan: ScanState,
    scanningEmulators: Boolean,
    coreInstall: CoreInstallProgress?,
    scrape: ScrapeProgress,
): List<SettingItem> {
    fun set(fn: (Settings) -> Settings) = app.updateSettings(fn)
    val allAccents = (accentSeeds + app.plugins.contributedAccents()).distinctBy { it.second }
    return when (section) {
        SettingsSection.APPEARANCE -> listOf(
            HeaderSetting("hdrTheme", "Theme & colour"),
            ChoiceSetting(
                "theme", "Light or dark", null, listOf("Automatic", "Light", "Dark", "Black"),
                ThemeMode.entries.indexOf(s.themeMode), { i -> set { it.copy(themeMode = ThemeMode.entries[i]) } },
                keywords = listOf("dark mode", "light mode", "amoled", "black"),
            ),
            ChoiceSetting(
                "accent", "Accent colour", "Used when colour from artwork is off or there's no artwork",
                allAccents.map { it.first }, allAccents.indexOfFirst { it.second == s.seedColor }.coerceAtLeast(0),
                { i -> set { it.copy(seedColor = allAccents[i].second) } }, ChoiceStyle.ACCENT, allAccents.map { it.second },
                keywords = listOf("seed", "palette", "color"),
            ),
            ToggleSetting(
                "vibrantPalette", "Vibrant Expressive palette", "Richer tonal contrast across surfaces, badges, and highlights",
                s.vibrantPalette, { v -> set { it.copy(vibrantPalette = v) } },
                keywords = listOf("expressive", "palette", "contrast", "vibrant"),
            ),
            ToggleSetting(
                "artworkColour", "Colour from artwork", "Dynamically tint the interface from the focused game's box art",
                s.colorFromArtwork, { v -> set { it.copy(colorFromArtwork = v) } },
                keywords = listOf("dynamic", "monet", "material you", "color"),
            ),
            ToggleSetting(
                "ambientBackdrop", "Ambient artwork backdrop", "Crossfading blurred hero glow behind the Library view",
                s.ambientBackdrop, { v -> set { it.copy(ambientBackdrop = v) } },
                keywords = listOf("backdrop", "blur", "ambient", "glow"),
            ),
            HeaderSetting("hdrArtwork", "Artwork"),
            ChoiceSetting(
                "heroStyle", "Hero art", "The wide artwork behind games", listOf("Sharp", "Blurred"), if (s.blurredHeroes) 1 else 0,
                { i -> set { it.copy(blurredHeroes = i == 1) } },
                keywords = listOf("banner", "background", "blur"),
            ),
            ChoiceSetting(
                "logoPin", "Logo position", "On wide art · games you've set yourself keep their own",
                listOf("Match Steam") + cc.xdan.frontend.model.LogoPin.steamPins.map { it.label },
                s.logoPin?.let { cc.xdan.frontend.model.LogoPin.steamPins.indexOf(it) + 1 } ?: 0,
                { i -> set { it.copy(logoPin = if (i == 0) null else cc.xdan.frontend.model.LogoPin.steamPins[i - 1]) } },
                keywords = listOf("pin", "alignment"),
            ),
            ActionSetting(
                "logoPinReset", "Reset logo position",
                if (s.logoPin == null) "Already using each game's default" else "Back to each game's Steam default",
                "Reset", { set { it.copy(logoPin = null) } },
            ),
            ToggleSetting(
                "animatedArtwork", "Animated artwork", "Play moving covers, heroes and logos · off with reduced motion",
                s.animatedArtwork, { v -> set { it.copy(animatedArtwork = v) } },
                keywords = listOf("gif", "webp", "apng"),
            ),
            HeaderSetting("hdrMotion", "Motion & extras"),
            ToggleSetting(
                "reduceMotion", "Reduce motion", "Use the standard (non-bouncy) motion scheme",
                s.reduceMotion, { v -> set { it.copy(reduceMotion = v) } },
                keywords = listOf("animation", "accessibility", "spring"),
            ),
            ToggleSetting(
                "seasonalTouches", "Seasonal Touches", "Material snow and frosted button accents · auto-on in December, auto-off Jan 1",
                s.seasonalTouches, { v -> set { it.copy(seasonalTouches = v, seasonalTouchesPeriod = SeasonalSchedule.seasonPeriod()) } },
                keywords = listOf("snow", "winter", "holiday"),
            ),
        )
        SettingsSection.BEHAVIOUR -> listOf(
            HeaderSetting("hdrIdentity", "Identity"),
            when (mode) {
                UiMode.BIGSCREEN -> ActionSetting(
                    "userName", "Your name",
                    s.userName.ifBlank { app.steamName?.let { "Using your Steam name: $it" } ?: "Used in the Home greeting" },
                    if (s.userName.isBlank()) "Set" else "Change", { app.nameEntry.value = true },
                    keywords = listOf("greeting", "profile"),
                )
                else -> PanelSetting(
                    "userName", "Your name", "Used in the Big Screen greeting. Leave blank to use your Steam name.",
                    s.userName.ifBlank { app.steamName ?: "Not set" },
                    keywords = listOf("greeting", "profile"),
                ) {
                    CommitTextField(
                        value = s.userName,
                        onCommit = { v -> set { it.copy(userName = v.take(32)) } },
                        label = "Name",
                        placeholder = app.steamName,
                        maxLength = 32,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            HeaderSetting("hdrStartup", "Startup & window"),
            ChoiceSetting(
                "startMode", "Open in", "The layout the app starts in", listOf("Library", "Big Screen", "XMB"),
                UiMode.entries.indexOf(s.defaultMode), { i -> set { it.copy(defaultMode = UiMode.entries[i], startFullscreen = UiMode.entries[i] != UiMode.LIST) } },
                keywords = listOf("startup", "default mode", "launch"),
            ),
            ToggleSetting(
                "startFullscreen", "Start in fullscreen", null, s.startFullscreen, { v -> set { it.copy(startFullscreen = v) } },
                keywords = listOf("window", "kiosk"),
            ),
            ToggleSetting(
                "launchAnimation", "Launch animation", "The logo animation when the app opens",
                s.launchAnimation, { v -> set { it.copy(launchAnimation = v) } },
                keywords = listOf("splash", "startup"),
            ),
            ToggleSetting(
                "pauseInBackground", "Pause games in the background", "When another app is in front, the built-in player pauses",
                s.pauseInBackground, { v -> set { it.copy(pauseInBackground = v) } },
                keywords = listOf("focus", "alt-tab"),
            ),
            ToggleSetting(
                "minimise", "Minimise while an external emulator runs", null,
                s.minimizeOnExternalLaunch, { v -> set { it.copy(minimizeOnExternalLaunch = v) } },
                keywords = listOf("minimize", "hide"),
            ),
        )
        SettingsSection.THEME -> when (mode) {
            UiMode.LIST -> listOf(
                ChoiceSetting("libraryView", "Layout", null, listOf("Grid", "List"), LibraryView.entries.indexOf(s.libraryView),
                    { i -> set { it.copy(libraryView = LibraryView.entries[i]) } }),
                ChoiceSetting("sort", "Sort by", null, SortOrder.entries.map { it.label }, SortOrder.entries.indexOf(s.sort),
                    { i -> set { it.copy(sort = SortOrder.entries[i]) } }),
            )
            UiMode.BIGSCREEN -> listOf(
                ToggleSetting("bsClock", "Show clock", null, s.bigScreenClock, { v -> set { it.copy(bigScreenClock = v) } }),
                ChoiceSetting("spotlight", "Spotlight shows", "Pick games for 'Chosen' from a game's More… menu",
                    cc.xdan.frontend.model.SpotlightMode.entries.map { it.label }, s.spotlight.ordinal,
                    { i -> set { it.copy(spotlight = cc.xdan.frontend.model.SpotlightMode.entries[i]) } }),
                ToggleSetting("showGreeting", "Greeting", "A hello for the time of day above the spotlight", s.showGreeting, { v -> set { it.copy(showGreeting = v) } }),
                ToggleSetting("greetingName", "Include your name", if (s.userName.isNotBlank()) "Uses \"${s.userName}\"" else app.steamName?.let { "Uses your Steam name, $it" } ?: "Set your name in Behaviour",
                    s.greetingName, { v -> set { it.copy(greetingName = v) } }),
                ToggleSetting("bsHints", "Show button hints", null, s.bigScreenHints, { v -> set { it.copy(bigScreenHints = v) } }),
            )
            UiMode.XMB -> listOf(
                ChoiceSetting("xmbBackground", "Background", "Shifts with the time of day",
                    cc.xdan.frontend.model.XmbBackground.entries.map { it.label },
                    cc.xdan.frontend.model.XmbBackground.entries.indexOf(if (s.xmbWaves) s.xmbBackground else cc.xdan.frontend.model.XmbBackground.OFF),
                    { i -> val b = cc.xdan.frontend.model.XmbBackground.entries[i]; set { it.copy(xmbBackground = b, xmbWaves = b != cc.xdan.frontend.model.XmbBackground.OFF) } }),
                ToggleSetting("xmbHints", "Show button hints", null, s.xmbHints, { v -> set { it.copy(xmbHints = v) } }),
            )
        }
        SettingsSection.LIBRARY -> listOf(
            HeaderSetting("hdrSources", "Sources"),
            PanelSetting("folders", "Game folders", "Folders that hold your games",
                if (s.romFolders.isEmpty()) "No folders yet" else "${s.romFolders.size} folder(s)",
                keywords = listOf("roms", "directories", "paths")) { RomFoldersPanel() },
            ToggleSetting("steam", "Import Steam library", "Installed games and non-Steam shortcuts", s.importSteam, { v -> set { it.copy(importSteam = v) } }),
            ToggleSetting("gamelists", "Use existing ES-DE / Pegasus metadata", null, s.importGamelists, { v -> set { it.copy(importGamelists = v) } }),
            ToggleSetting("notInstalled", "Show games you own but haven't installed", "Steam · greyed out, with Install", s.showNotInstalled, { v -> set { it.copy(showNotInstalled = v) } }),
            HeaderSetting("hdrLaunchers", "Other launchers"),
            ToggleSetting("launchers", "Import other launchers", "Turn on to choose which launchers to include below", s.importLaunchers, { v -> set { it.copy(importLaunchers = v) } }),
        ) + cc.xdan.frontend.data.LauncherSources.Source.entries.map { src ->
            ToggleSetting(
                key = "launcher-${src.id}",
                title = src.label,
                subtitle = if (s.importLaunchers) null else "Enable “Import other launchers” above to change",
                value = src.id !in s.disabledLaunchers,
                onChange = { v -> set { it.copy(disabledLaunchers = if (v) it.disabledLaunchers - src.id else it.disabledLaunchers + src.id) } },
                enabled = s.importLaunchers,
                keywords = listOf("launcher", "store", "import"),
            )
        } + listOf(
            HeaderSetting("hdrScanning", "Scanning"),
            ToggleSetting("rescanStartup", "Look for new games at start-up", null, s.rescanOnStartup, { v -> set { it.copy(rescanOnStartup = v) } }),
            ActionSetting(
                key = "rescan",
                title = "Rescan library",
                subtitle = if (scan.running) scan.current.ifBlank { "Scanning…" } else "$gameCount games",
                button = if (scan.running) "Scanning…" else "Rescan",
                run = { app.rescan() },
                busy = scan.running,
                status = if (scan.running) scan.current.ifBlank { "Scanning…" } else null,
                keywords = listOf("refresh", "scan", "games"),
            ),
        )
        SettingsSection.EMULATORS -> listOf(
            PanelSetting("emulators", "Standalone emulators", "Detected and added emulators",
                "${s.emulators.count { it.enabled }} enabled") { EmulatorsPanel() },
            ActionSetting(
                key = "scanEmulators",
                title = "Scan for emulators",
                subtitle = if (scanningEmulators) "Looking for installed emulators…" else null,
                button = if (scanningEmulators) "Scanning…" else "Scan",
                run = { app.scanEmulators() },
                busy = scanningEmulators,
                status = if (scanningEmulators) "Scanning…" else null,
                keywords = listOf("detect", "auto"),
            ),
        )
        SettingsSection.CORES -> {
            val currentInstall = coreInstall
            val installing = currentInstall != null && !currentInstall.finished
            val installFrac = if (installing && currentInstall.total > 0) {
                (currentInstall.done + currentInstall.fraction) / currentInstall.total.toFloat()
            } else null
            listOf(
                PanelSetting("cores", "Cores", "Run retro systems inside the app", "Manage cores") { CoresPanel() },
                ActionSetting(
                    key = "installCores",
                    title = "Install recommended cores",
                    subtitle = if (installing) {
                        "Installing ${currentInstall.current ?: "core"} (${currentInstall.done + 1}/${currentInstall.total})"
                    } else null,
                    button = if (installing) "Installing…" else "Install",
                    run = { app.installCores(recommendedCores().filter { !cc.xdan.frontend.emulators.CoreCatalog.isInstalled(it.id) }.map { it.id }) },
                    busy = installing,
                    progress = installFrac,
                    status = if (installing) currentInstall.current else null,
                    keywords = listOf("libretro", "download"),
                ),
            )
        }
        SettingsSection.PLAYBACK -> listOf(
            ChoiceSetting("videoFilter", "Video", null, VideoFilter.entries.map { it.label }, VideoFilter.entries.indexOf(s.videoFilter),
                { i -> set { it.copy(videoFilter = VideoFilter.entries[i]) } },
                keywords = listOf("shader", "crt", "scanlines", "pixel")),
            ToggleSetting("integer", "Integer scaling", "Pixel-perfect sizes; may leave borders", s.integerScale, { v -> set { it.copy(integerScale = v) } }),
            ToggleSetting("gpuInApp", "Run GPU cores in the app", "N64, PSP, Dreamcast and PS1 HW cores use OpenGL inside the app (new). Off = launch them through RetroArch.", s.gpuCoresInApp, { v -> set { it.copy(gpuCoresInApp = v) } }),
            ToggleSetting("rewind", "Rewind", "Keeps a short history in memory", s.rewind, { v -> set { it.copy(rewind = v) } }),
            ToggleSetting("autoSave", "Auto-save state on exit", "Resume exactly where you left off", s.autoSaveState, { v -> set { it.copy(autoSaveState = v) } }),
        )
        SettingsSection.CONTROLLERS -> listOf(
            HeaderSetting("hdrDevices", "Devices"),
            InfoSetting("pads", "Connected", if (padCount == 0) "No controllers — plug one in any time" else "$padCount controller(s)"),
            PanelSetting("padList", "Controllers", null, "$padCount connected") { ControllersPanel() },
            ToggleSetting("nintendo", "Nintendo-style confirm", "Right button confirms, bottom goes back", s.nintendoConfirm, { v -> set { it.copy(nintendoConfirm = v) } }),
            ToggleSetting("autoBig", "Open Big Screen when a controller connects", null, s.bigScreenOnController, { v -> set { it.copy(bigScreenOnController = v) } }),
            HeaderSetting("hdrControls", "Controls"),
        ) + cc.xdan.frontend.input.UiBindings.actions.map { (nav, label) ->
            val keys = listOfNotNull(s.uiKeyBindings[nav.name]?.let { cc.xdan.frontend.input.UiBindings.keyName(it) }) +
                cc.xdan.frontend.input.UiBindings.defaultKeys[nav].orEmpty().filter { k -> k.keyCode !in s.uiKeyBindings.filterKeys { it != nav.name }.values }
                    .map { cc.xdan.frontend.input.UiBindings.keyName(it.keyCode) }
            val pad = s.uiPadBindings[nav.name]?.let { runCatching { cc.xdan.frontend.input.Pad.valueOf(it) }.getOrNull() }
            ActionSetting("bind-${nav.name}", "Control: $label",
                keys.distinct().joinToString(" / ") + (pad?.let { " · " + cc.xdan.frontend.input.UiBindings.padName(it, app.controllers.activeFamily.value) } ?: ""),
                "Change", { app.startBinding(nav, label) },
                keywords = listOf("remap", "keybind", "button"))
        } + listOf(
            ActionSetting("bindReset", "Reset controls", "Back to the default keys and buttons", "Reset",
                { set { it.copy(uiKeyBindings = emptyMap(), uiPadBindings = emptyMap()) } }, destructive = true),
        )
        SettingsSection.SCRAPING -> {
            val scrapeFrac = if (scrape.running && scrape.total > 0) scrape.done.toFloat() / scrape.total.toFloat() else null
            listOf(
                PanelSetting("keys", "Accounts and keys", "SteamGridDB, Steam Web API, RetroAchievements, and IGDB",
                    if (s.scraper.steamGridDbKey.isBlank()) "Free sources only" else "SteamGridDB added",
                    keywords = listOf("api key", "steamgriddb", "igdb", "twitch", "retroachievements", "artwork")) { ScraperPanel() },
                ToggleSetting("heroes", "Download hero art", "Wide banners for Big Screen and details", s.scraper.downloadHeroes, { v -> set { it.copy(scraper = it.scraper.copy(downloadHeroes = v)) } }),
                ToggleSetting("autoScrape", "Fetch artwork for new games", null, s.scraper.autoScrapeNew, { v -> set { it.copy(scraper = it.scraper.copy(autoScrapeNew = v)) } }),
                ActionSetting(
                    key = "scrapeMissing",
                    title = "Fetch missing artwork",
                    subtitle = if (scrape.running) "Fetching ${scrape.done}/${scrape.total}" + (scrape.current?.let { " · $it" } ?: "") else null,
                    button = if (scrape.running) "Fetching…" else "Fetch",
                    run = { app.scraper.scrape(app.library.value) },
                    busy = scrape.running,
                    progress = scrapeFrac,
                    status = if (scrape.running) "${scrape.done}/${scrape.total}" else null,
                    keywords = listOf("scrape", "covers", "metadata"),
                ),
            )
        }
        SettingsSection.PLUGINS -> listOf(
            PanelSetting(
                "pluginsList",
                "Installed plugins",
                "Declarative (plugin.json) and JVM JAR extensions in ${AppPaths.plugins.name}/",
                if (loadedPlugins.isEmpty()) "None installed" else "${loadedPlugins.count { it.enabled }} active · ${loadedPlugins.size} total",
                keywords = listOf("extensions", "addons", "jar", "manifest"),
            ) { PluginsPanel() },
            ActionSetting(
                key = "pluginsReload",
                title = "Reload plugins",
                subtitle = if (pluginsReloading) "Reloading plugins…" else "Re-scan ${AppPaths.plugins.name}/ without restarting",
                button = if (pluginsReloading) "Reloading…" else "Reload",
                run = {
                    app.plugins.reloadAsync {
                        app.refreshRunnable()
                        app.toast("Reloaded ${app.plugins.plugins.value.size} plugin(s)")
                    }
                },
                busy = pluginsReloading,
            ),
            ActionSetting(
                key = "pluginsSample",
                title = "Create sample plugin",
                subtitle = "Adds HowLongToBeat, PCGamingWiki & Winter Frost accent",
                button = "Create",
                run = {
                    app.scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        app.plugins.createSamplePlugin()
                        app.refreshRunnable()
                        app.toast("Created sample plugin in web-lookups/plugin.json")
                    }
                },
                enabled = !pluginsReloading,
            ),
            ActionSetting("pluginsFolder", "Open plugins folder", AppPaths.plugins.path, "Open", { Launchers.reveal(AppPaths.plugins) }),
        )
        SettingsSection.BIOS -> listOf(
            PanelSetting("bios", "BIOS files", "Only systems in your library are listed", s.biosDir ?: AppPaths.system.path,
                keywords = listOf("firmware", "dumps")) { BiosPanel() },
        )
        SettingsSection.ABOUT -> listOf(
            InfoSetting("version", "Material Frontend", "Version 0.2.1 (work in progress) · by XDan"),
            ActionSetting("site", "xdan.cc", null, "Open", { Launchers.openUri("https://xdan.cc") }),
            ActionSetting("setupAgain", "Run setup again", "Everything else stays as it is", "Start", { app.runSetupAgain() }),
            HeaderSetting("hdrDanger", "Danger zone", "Actions below reset settings or remove library data", danger = true),
            ActionSetting("resetSettings", "Reset settings", "Default settings; your library is kept", "Reset", { app.resetSettings() }, true,
                "All settings — folders, emulators, keys, appearance — go back to their defaults."),
            ActionSetting("clearLibrary", "Clear library", "Files on disk aren't touched; a rescan brings games back", "Clear", { app.clearLibrary() }, true,
                "Favourites, play time and edited titles are stored in the library and will be lost."),
            ActionSetting("resetAll", "Reset everything", "Settings, library, downloaded artwork, core options", "Reset all", { app.resetEverything() }, true,
                "This also deletes downloaded artwork and saved core options. Saves, save states, installed cores, BIOS files and your games are kept."),
        )
    }
}
