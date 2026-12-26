# Material Frontend Plugins

Material Frontend supports a two-tier plugin architecture loaded from `<dataDir>/plugins/<plugin-id>/`:

- **macOS:** `~/Library/Application Support/MaterialFrontend/plugins/`
- **Windows:** `%APPDATA%\MaterialFrontend\plugins\`
- **Linux:** `${XDG_DATA_HOME:-~/.local/share}/material-frontend/plugins/`

You can open this folder, scaffold a working sample plugin, toggle plugins, edit per-plugin settings, and hot-reload plugins from **Settings → Plugins** (available across Library view, Big Screen, and XMB).

## Tier 1: Declarative JSON Manifest Plugins (`plugin.json`)

Declarative configuration — no Kotlin/Java code required, though manifests can still declare OS commands, lifecycle hooks, emulators, and URL actions. Plugins with JARs, command actions, hooks, or emulator binaries start pending approval in **Settings → Plugins** and are re-prompted whenever their manifest or JAR contents change. Drop a folder matching the plugin `id` (slug format `[a-z0-9][a-z0-9._-]{0,63}`) containing `plugin.json` into `plugins/`:

```json
{
  "id": "web-lookups",
  "name": "Web Lookups & Frost Accent",
  "version": "1.0.0",
  "apiVersion": 1,
  "author": "You",
  "description": "Adds HowLongToBeat & PCGamingWiki actions plus a custom accent.",
  "platforms": [
    { "id": "pico8", "name": "PICO-8", "extensions": ["p8", "png"] }
  ],
  "emulators": [
    {
      "id": "pico8_bin",
      "name": "PICO-8",
      "platforms": ["pico8"],
      "binaries": ["pico8"],
      "args": "-run \"{rom}\""
    }
  ],
  "accents": [
    { "name": "Winter Frost", "hex": "#FF3B7EA1" }
  ],
  "settings": [
    {
      "key": "wikiHost",
      "label": "Wiki host",
      "kind": "TEXT",
      "default": "www.pcgamingwiki.com"
    }
  ],
  "actions": [
    {
      "id": "hltb",
      "label": "HowLongToBeat",
      "url": "https://howlongtobeat.com/?q={title}"
    },
    {
      "id": "pcgw",
      "label": "PCGamingWiki",
      "url": "https://{setting:wikiHost}/w/index.php?search={title}"
    }
  ],
  "hooks": {
    "beforeLaunch": [],
    "afterExit": []
  }
}
```

### Template Tokens

Supported in action `url`, `command`, `workingDir`, and lifecycle `hooks`:

- `{id}`, `{title}`, `{rom}`, `{romdir}`, `{romname}`
- `{platform}`, `{platformName}`
- `{playTime}`, `{duration}` (seconds for `afterExit` hooks)
- `{setting:<key>}` — reads the user's configured value from **Settings → Plugins**

URL templates automatically URL-encode interpolated token values. Only `http://` and `https://` URLs are allowed for plugin actions and hooks.

> **Security note on settings:** Secret plugin settings (`"kind": "SECRET"`) are masked in the UI, but they are stored in plaintext inside `settings.json` (with owner-only permissions on macOS/Linux). Do not enter credentials you are uncomfortable storing locally on disk.

## Tier 2: JVM JAR Plugins (`ServiceLoader`)

For full programmatic extensions (custom library sources, custom artwork/metadata scrapers, stateful game actions, or Rich Presence / cloud sync lifecycle listeners):

1. Implement `cc.xdan.frontend.plugins.FrontendPlugin` (see `PluginApi.kt`).
2. Register your class name in `META-INF/services/cc.xdan.frontend.plugins.FrontendPlugin`.
3. Place the compiled `.jar` next to your `plugin.json` (or list relative paths inside the plugin folder in `"jars": [...]` — paths outside the plugin directory are rejected).
4. Ensure each `FrontendPlugin.id` matches the manifest `id` (or starts with `<manifest.id>.`).

> **Trust warning:** Each JAR plugin loads in a separate `URLClassLoader` for class separation and unloading — **not** a security sandbox. Tier 2 plugins run with full JVM and operating-system privileges of your user account. Only install and approve plugins from sources you trust. Errors thrown by plugins are caught and displayed in **Settings → Plugins** without crashing the app.
