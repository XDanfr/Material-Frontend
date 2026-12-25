# Material Frontend Plugins

Material Frontend supports a two-tier plugin architecture loaded from `<dataDir>/plugins/<plugin-id>/`:

- **macOS:** `~/Library/Application Support/MaterialFrontend/plugins/`
- **Windows:** `%APPDATA%\MaterialFrontend\plugins\`
- **Linux:** `${XDG_DATA_HOME:-~/.local/share}/material-frontend/plugins/`

You can open this folder, scaffold a working sample plugin, toggle plugins, edit per-plugin settings, and hot-reload plugins from **Settings → Plugins** (available across Library view, Big Screen, and XMB).

## Tier 1: Declarative JSON Manifest Plugins (`plugin.json`)

Zero code required. Drop a folder containing `plugin.json` into `plugins/`:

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

URL templates automatically URL-encode interpolated token values.

## Tier 2: JVM JAR Plugins (`ServiceLoader`)

For full programmatic extensions (custom library sources, custom artwork/metadata scrapers, stateful game actions, or Rich Presence / cloud sync lifecycle listeners):

1. Implement `cc.xdan.frontend.plugins.FrontendPlugin` (see `PluginApi.kt`).
2. Register your class name in `META-INF/services/cc.xdan.frontend.plugins.FrontendPlugin`.
3. Place the compiled `.jar` next to your `plugin.json` (or list relative paths in `"jars": [...]`).

Each JAR plugin loads in its own isolated `URLClassLoader` and is cleanly unloaded on disable or reload. Errors in a plugin are isolated and displayed in **Settings → Plugins** without crashing the app.
