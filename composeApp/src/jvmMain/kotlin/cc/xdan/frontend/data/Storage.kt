package cc.xdan.frontend.data

import cc.xdan.frontend.model.CURRENT_SCHEMA_VERSION
import cc.xdan.frontend.model.Game
import cc.xdan.frontend.model.SeasonalSchedule
import cc.xdan.frontend.model.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermission
import java.time.LocalDate

enum class HostOs { WINDOWS, MAC, LINUX;
    companion object {
        val current: HostOs = System.getProperty("os.name").lowercase().let {
            when {
                it.contains("win") -> WINDOWS
                it.contains("mac") || it.contains("darwin") -> MAC
                else -> LINUX
            }
        }
        val arch: String = System.getProperty("os.arch").lowercase().let {
            if (it.contains("aarch64") || it.contains("arm64")) "arm64" else "x86_64"
        }
    }
}

object AppPaths {
    /** MF_DATA_DIR / -Dmf.dataDir override (portable installs, tests). */
    val root: File = (System.getProperty("mf.dataDir") ?: System.getenv("MF_DATA_DIR"))?.let(::File) ?: when (HostOs.current) {
        HostOs.WINDOWS -> File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "MaterialFrontend")
        HostOs.MAC -> File(System.getProperty("user.home"), "Library/Application Support/MaterialFrontend")
        HostOs.LINUX -> File(System.getenv("XDG_DATA_HOME") ?: (System.getProperty("user.home") + "/.local/share"), "material-frontend")
    }.also { it.mkdirs() }

    val cores = dir("cores")
    val system = dir("system")
    val saves = dir("saves")
    val states = dir("states")
    val media = dir("media")
    val cache = dir("cache")
    val plugins = dir("plugins")
    val settingsFile = File(root, "settings.json")
    val libraryFile = File(root, "library.json")
    val windowFile = File(root, "window.json")

    private fun dir(name: String) = File(root, name).also { it.mkdirs() }
}

val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
    coerceInputValues = true
}

/** Versioned settings migration: upgrades legacy JSON payloads without losing user data. */
object SettingsMigration {
    private const val LEGACY_PRE_BRAND_SEED = 0xFF5B5BD6L
    private const val BRAND_VIOLET_SEED = 0xFF6750A4L

    fun migrate(raw: Settings, today: LocalDate = LocalDate.now()): Settings {
        var s = raw
        if (s.seedColor == LEGACY_PRE_BRAND_SEED) {
            s = s.copy(seedColor = BRAND_VIOLET_SEED)
        }
        val effectiveSeasonal = SeasonalSchedule.resolveSeasonalTouches(
            storedEnabled = s.seasonalTouches,
            storedPeriod = s.seasonalTouchesPeriod,
            today = today,
        )
        if (effectiveSeasonal != s.seasonalTouches) {
            s = s.copy(seasonalTouches = effectiveSeasonal)
        }
        if (s.schemaVersion < CURRENT_SCHEMA_VERSION) {
            s = s.copy(schemaVersion = CURRENT_SCHEMA_VERSION)
        }
        return s
    }

    /** Decode settings JSON safely (including legacy v0/v1 JSON without schemaVersion) and migrate. */
    fun decodeAndMigrate(json: String, today: LocalDate = LocalDate.now()): Settings =
        migrate(AppJson.decodeFromString(Settings.serializer(), json), today)

    /** Decode library JSON safely, preserving all fields and cleaning any duplicate/blank tags. */
    fun decodeLibrary(json: String): List<Game> =
        AppJson.decodeFromString(ListSerializer(Game.serializer()), json).map { g ->
            val cleanedTags = g.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            val cleanedNotes = g.notes?.takeIf { it.isNotBlank() }
            if (cleanedTags == g.tags && cleanedNotes == g.notes) g else g.copy(tags = cleanedTags, notes = cleanedNotes)
        }
}

/** A JSON-file-backed StateFlow that writes atomically, debounced. */
@OptIn(FlowPreview::class)
open class JsonStore<T>(
    private val file: File,
    private val serializer: KSerializer<T>,
    default: () -> T,
    scope: CoroutineScope,
    private val migrateOnLoad: (T) -> T = { it },
) {
    private val _state = MutableStateFlow(load()?.let(migrateOnLoad) ?: default())
    val state: StateFlow<T> = _state.asStateFlow()
    val value: T get() = _state.value

    init {
        _state.drop(1).debounce(400).onEach { save(it) }.launchIn(CoroutineScope(scope.coroutineContext + Dispatchers.IO))
    }

    open fun update(fn: (T) -> T) = _state.update(fn)

    private fun load(): T? = runCatching {
        if (file.exists()) AppJson.decodeFromString(serializer, file.readText()) else null
    }.onFailure { System.err.println("Failed to read $file: ${it.message}") }.getOrNull()

    @Synchronized
    fun save(value: T = _state.value) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(AppJson.encodeToString(serializer, value))
            setOwnerOnlyPermissions(tmp)
            moveReplacing(tmp, file)
            setOwnerOnlyPermissions(file)
        }.onFailure { System.err.println("Failed to write $file: ${it.message}") }
    }

    private fun setOwnerOnlyPermissions(target: File) {
        runCatching {
            Files.setPosixFilePermissions(
                target.toPath(),
                setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
            )
        }
    }
}

@kotlinx.serialization.Serializable
data class WindowBounds(
    val width: Int = 1440,
    val height: Int = 900,
    val x: Int? = null,
    val y: Int? = null,
    val maximized: Boolean = false,
)

object WindowBoundsStore {
    fun load(file: File = AppPaths.windowFile): WindowBounds? = runCatching {
        if (file.isFile) AppJson.decodeFromString(WindowBounds.serializer(), file.readText()) else null
    }.getOrNull()

    @Synchronized
    fun save(bounds: WindowBounds, file: File = AppPaths.windowFile) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(AppJson.encodeToString(WindowBounds.serializer(), bounds))
            moveReplacing(tmp, file)
        }.onFailure { System.err.println("Failed to write $file: ${it.message}") }
    }
}

private fun moveReplacing(src: File, dst: File) {
    try {
        Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

class SettingsStore(scope: CoroutineScope) :
    JsonStore<Settings>(AppPaths.settingsFile, Settings.serializer(), { Settings() }, scope, { SettingsMigration.migrate(it) }) {

    override fun update(fn: (Settings) -> Settings) {
        super.update { prev ->
            val next = fn(prev)
            if (next.seasonalTouches != prev.seasonalTouches && next.seasonalTouchesPeriod == prev.seasonalTouchesPeriod) {
                next.copy(seasonalTouchesPeriod = SeasonalSchedule.seasonPeriod())
            } else {
                next
            }
        }
    }
}

class LibraryStore(scope: CoroutineScope) :
    JsonStore<List<Game>>(AppPaths.libraryFile, ListSerializer(Game.serializer()), { emptyList() }, scope) {

    fun get(id: String): Game? = value.firstOrNull { it.id == id }

    fun updateGame(id: String, fn: (Game) -> Game) = update { list -> list.map { if (it.id == id) fn(it) else it } }

    fun upsertAll(games: List<Game>) = update { list ->
        val byId = list.associateBy { it.id }.toMutableMap()
        games.forEach { byId[it.id] = it }
        byId.values.toList()
    }

    fun remove(ids: Set<String>) = update { list -> list.filterNot { it.id in ids } }
}
