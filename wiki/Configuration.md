# Configuration

This page is for **server admins** running YUP and for **pack makers** who want to tune
rarities, loot, and plush names and descriptions. It covers the on-disk config layout, the `config.toml` settings
that control how YUP keeps its bundled config and override files up to date, the managed JSON
files you can edit, and the in-game commands for previewing and applying updates.

For pack-related topics see [Resource Packs](Resource-Packs) and
[Custom Content & Admin Override Packs](Custom-Content-Packs). For the full command list see
[Commands](Commands).

---

## Where the config lives

YUP stores everything under one folder in your server directory:

```
<serverDir>/config/yup/
├── config.toml                     # the main settings file (this page)
├── plush_rarity.json               # managed JSON override files (see below)
├── plush_names.json
├── plush_descriptions.json
├── rarity_weights.json
├── loot_groups.json
└── .sync/                          # hidden working dir — leave it alone
    ├── baseline/                   # last-synced snapshots (used for 3-way merge)
    ├── backups/                    # timestamped pre-update backups
    └── last_sync_report.txt        # what the most recent sync did
```

There is also one **client-only** file, `config/yup/client.properties`, in each player's game
directory (not the server's). It holds settings a player decides for their own machine and is never
synced from the server. Today it has a single key:

| Key | Default | Meaning |
|---|---|---|
| `chunk_mesh_plushes` | `true` | Draw still plushes as part of the chunk mesh (cheap, like ordinary blocks). Set to `false` to force every placed plush back onto the per-frame renderer, for shader packs or drivers that misbehave, or to compare the two. Re-read on F3+T. |

`config.toml` is created automatically on first run. On later runs, any **missing** keys or sections
are appended in place — your existing edits are never lost during an upgrade. The file uses a simple
TOML-ish format with the sections `[config_sync]`, `[creative]`, `[resourcepack]`, and `[loot]`.
Section names and keys are case-insensitive.

> **Note:** The `.sync/` folder is internal bookkeeping. The `baseline/` snapshots are what make the
> non-destructive `merge` mode possible. Don't delete or hand-edit anything in `.sync/` — doing so can
> make a later update re-apply changes you already had.

---

## The `[config_sync]` section

This section controls how YUP reconciles its **bundled defaults** (shipped in the jar) with
**your live files** when the mod updates.

```toml
# config/yup/config.toml
[config_sync]
# merge (default) | overwrite | off
auto_update_configs = merge
backup_before_update = true
frozen_files = [
]
show_files = [
]
hide_files = [
]
```

### `auto_update_configs` — update mode

Accepts exactly one of three values (case-insensitive). **Default: `merge`.**

| Value | Behavior |
|-------|----------|
| `merge` | **(default, recommended)** Non-destructive three-way merge of the bundled defaults against your live file using a baseline snapshot. New default entries are added and upstream changes to untouched entries are applied, while **your custom entries and your deliberate deletions are preserved.** After a successful pass the baseline advances to the current bundled default. |
| `overwrite` | On **every startup**, each managed file is replaced wholesale with the mod's bundled default, **discarding your edits**. A timestamped backup is taken first when `backup_before_update` is `true`. |
| `off` | Managed files are **never** auto-updated on startup. Pull updates manually with `/yup config sync`. |

For convenience, a few aliases are also accepted and mapped to the modes above:

- `true` → `merge`
- `replace` → `overwrite`
- `false`, `none`, `frozen` → `off`

Any unrecognized value falls back to the default (`merge`).

> **Note:** `overwrite` is the admin footgun — it clobbers your customizations on every startup.
> YUP logs a `WARN` at startup whenever the mode is `overwrite`. Prefer `merge` unless you
> specifically want every file reset to stock on each launch.

When `off` is set, the baseline is intentionally **not** advanced. That means when you later switch
back to `merge` (or run a manual sync), every change accumulated while you were off is replayed
cleanly — nothing is skipped.

### `backup_before_update` — pre-update backups

**Default: `true`.** When enabled, a timestamped backup is taken before a `merge` or `overwrite`
rewrites a file. Backups are written to:

```
config/yup/.sync/backups/<file>.<yyyyMMdd-HHmmss>.bak
```

### `frozen_files` — per-file opt-out

**Default: `[]`.** A list of individual files to exclude from auto-update (whether the mode is
`merge` or `overwrite`) while every other file keeps updating. Use this for a file you've heavily
customized. Matching is case-insensitive on the file name.

```toml
# Heavily customized plush_rarity.json — keep it, but let everything else update:
[config_sync]
auto_update_configs = merge
frozen_files = [
  "plush_rarity.json"
]
```

A frozen file is skipped **and** its baseline is not advanced — so if you unfreeze it later, all the
accumulated changes are replayed at once.

### `show_files` / `hide_files` — per-file visibility

Both **default to `[]`.** These control whether a managed file is written into the
`config/yup/` folder at all. The decision precedence is:

1. `hide_files` wins first (force-hidden),
2. then `show_files` (force-shown),
3. then the file's built-in shown-by-default flag,
4. and any unmanaged file defaults to shown.

```toml
# Reveal a hidden-by-default file so you can edit it:
[config_sync]
show_files = [
  "rarity_acquisition_divisors.json",
  "ignored_rarity_flags.json"
]

# Hide a shown-by-default file (its bundled default still applies):
hide_files = [
  "loot_groups.json"
]
```

> **Note:** Hiding a file only removes clutter — it does **not** change game balance. Hidden files are
> simply kept out of the folder; their bundled defaults still load at runtime. YUP always reads
> the on-disk file if present, otherwise falls back to the jarred default. So balance never drifts when
> a file is hidden, and you can reveal it any time by adding it to `show_files`.

---

## Managed JSON files

These are the override files `ConfigSync` owns. Each has a default visibility and a merge strategy.
**Two files are hidden by default** (`rarity_acquisition_divisors.json` and
`ignored_rarity_flags.json`) — their defaults still apply; reveal them via `show_files` to edit.
Note that `sounds.json` is **not** a managed config — it is a vanilla resource-pack asset.

| File | Shown by default | What it controls |
|------|:---:|------------------|
| `plush_rarity.json` | yes | Per-variant rarity overrides. |
| `rarity_weights.json` | yes | Loot weight per rarity tier. |
| `loot_groups.json` | yes | Routes specific plushes into their own loot pools. |
| `plush_names.json` | yes | Custom plush display names. |
| `plush_descriptions.json` | yes | Plush flavor text (tooltip and compendium). |
| `rarity_acquisition_divisors.json` | **hidden** | Extra rarity penalty by how a variant is obtained. |
| `ignored_rarity_flags.json` | **hidden** | Flags ignored when computing rarity. |

### `plush_rarity.json`

A JSON array of `"id [flags...] rarity"` entries, where `id` is the plush id. The **last token is the rarity**.
This file was called `doll_rarity.json` before the rename.

```json
[
  "bulbasaur common",
  "bulbasaur posed rare",
  "calyrex animated legendary"
]
```

### `rarity_weights.json`

A JSON object mapping each rarity name to an integer loot weight. **Higher = more common; `0` excludes
that tier from loot.** Shipped defaults:

```json
{
  "_comment": "Rarity weights for loot table generation. Higher values = more common in loot. Set to 0 to exclude from loot tables.",
  "none": 5, "common": 500, "uncommon": 300, "rare": 150,
  "epic": 70, "legendary": 30, "shiny": 5, "gigantic": 0
}
```

### `ignored_rarity_flags.json`

A JSON array. A **single token** is a blanket flag ignored for *every* plush; **two or more tokens**
(a plush id followed by flags) ignore those flags for *one* plush, when computing rarity.

```json
[
  "noice",
  "eiscue noice"
]
```

### `rarity_acquisition_divisors.json` *(hidden by default)*

A JSON array of `"id [flags...] divisor"` entries. The divisor is an extra rarity penalty
reflecting how a variant is obtained — it divides the effective loot weight.

```json
[
  "sinistea antique 100"
]
```

### `plush_names.json`

A JSON array of `"id Display Name"` entries giving plushes custom display names, keyed by the plush id
(e.g. `"doncheadle DonCheadle"`). Plushes without an entry get a name derived from their id. This file
replaces the old `pokedoll_names.json` and `figurine_names.json` (same format); the old file names
are not read.

### `plush_descriptions.json`

A JSON array of `"id description text"` entries (split on the first whitespace), keyed by the plush
id. The text is shown in the plush's item tooltip and on its detail page in the
[Plush Compendium](Compendiums); plushes without an entry get a generic blurb in the compendium. This
file replaces the old `pokedoll_descriptions.json` and `figurine_descriptions.json` (same format); the
old file names are not read.

### `loot_groups.json`

Routes specific plushes into their own loot pools that are injected only into targeted loot tables (for
example, archaeology suspicious sand/gravel). Any plush placed in a group is removed from the default
global loot pool. Each group (or tier) lists its plushes under the `"plushes"` key.

A resource pack's `yup/config/loot_groups.json` replaces groups with the same name and adds new ones.

### Mistakes in these files

- **One bad entry** (a mistyped flag, an unknown rarity, a divisor below 1, a non-number weight) is
  skipped on its own, with a log warning naming the file, the entry and the reason; the other entries
  still load. An entry with a mistyped flag is skipped rather than read without the flag, so a typo
  can't quietly change a different variant.
- **A broken file** (not valid JSON, or the wrong shape, such as an object where an array belongs):
  on a reload the values loaded before stay in effect; on server start the bundled default is used
  until it is fixed. Either way the log says why, and reload commands list the problems in chat.
- `merge` mode also detects invalid JSON, logs an error and leaves the file untouched (reported as
  skipped) rather than corrupting it. Fix the JSON or delete the file to regenerate the default.
- Ids, flags, rarities and file names in these files are case-insensitive.

---

## Manual sync commands

Both subcommands require **permission level 2 (op)**. They run with `force=true`, so they work even
when `auto_update_configs = off` — a forced `off` runs **once** as a non-destructive `merge`. Frozen
files are still respected.

```
# Preview pending config changes without writing anything (op only):
/yup config status

# Apply pending updates and hot-reload caches (works even when auto-update is off):
/yup config sync
```

- **`/yup config status`** is a dry run. It shows the current auto-update mode (green normally,
  yellow when `off`) and previews what would change.
- **`/yup config sync`** applies pending changes and then hot-reloads every config file. Loot rolls
  use the new values at once; changes to a loot group's `loot_tables` or a `drop_chance` apply after
  `/reload`. **No server restart required.**

To edit a hidden file, add it to `show_files` so it gets written to the folder, then run a sync (or
restart) to have it created.

---

## Other `config.toml` sections (quick reference)

These live in the same file and are documented in detail on their own pages:

- **`[creative]`** — `show_incomplete_items` (default `false`). When `true`, items whose feature is
  still unfinished (currently the [Plush Compendium](Compendiums)) appear in the creative tab, with a
  tooltip warning that the feature may not be fully working.
- **`[resourcepack]`** — `kick_on_decline` (default `false`), `include_builtin_assets` (default `true`;
  bundles the mod's own plush assets into the served pack so outdated clients still see plushes added by
  newer server-side mod updates), `delta_serving` (default `true`; joining players negotiate a small
  per-player pack holding only what their install is missing), `distribution` = `self_host | remote_url`
  (default `self_host`), `self_host_address`, `self_host_port` (default `0` = any free port; set a
  fixed, forwarded port for a public server), `remote_url`, `remote_sha1`.
  See [Resource Packs](Resource-Packs).
- **`[loot]`** — `drop_chance` (default `0.33`; a value that can't be parsed as a number also falls
  back to `0.33`), `loot_tables`, `excluded_flags` (defaults `gigantic`, `noice`), `excluded_plushes`
  (default `placeholder`; was `excluded_dolls`).

---

## Where to look in code

- `common/src/main/java/net/yurgsy/yup/config/YupConfig.java` — config path, `reload()`
  defaults, `auto_update_configs` parse, `KeyDef` defaults/comments,
  `show_files`/`hide_files`/`frozen_files` parse, missing-key patching (`patchMissingKeys`).
- `common/src/main/java/net/yurgsy/yup/config/ConfigUpdateMode.java` — `merge|overwrite|off`
  enum and alias parsing.
- `common/src/main/java/net/yurgsy/yup/config/ConfigSync.java` — `MANAGED` file list with
  shown-by-default flags and merge strategies, `isFileShown` precedence, startup logging, hidden-file
  / baseline-not-advanced semantics, and the backup directory.
- `common/src/main/java/net/yurgsy/yup/config/YupConfigFiles.java` — writes a file only
  when shown; jar fallback so hidden files keep their defaults.
- `common/src/main/java/net/yurgsy/yup/command/ConfigSyncCMD.java` —
  `/yup config status|sync`, permission level 2, `force=true`, `reloadAll`.
- `common/src/main/java/net/yurgsy/yup/client/YupClientConfig.java` — the client-only
  `client.properties` file and its `chunk_mesh_plushes` key.
- `common/src/main/java/net/yurgsy/yup/YupLog.java` — the side-effect-free `yup`
  SLF4J logger used by all config loaders.
- Per-file loaders in `common/src/main/java/net/yurgsy/yup/item/` (`PlushRarityOverrides`,
  `RarityWeightConfig`, `PlushRarityIgnoredFlags`, `PlushRarityAcquisitionDivisors`,
  `PlushNameOverrides`, `PlushDescriptionOverrides`) and
  `item/loot/LootGroupConfig.java`.
- Bundled defaults in `common/src/main/resources/assets/yup/`.
