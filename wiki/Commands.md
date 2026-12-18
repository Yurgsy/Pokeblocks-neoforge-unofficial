# Commands Reference

This page documents every in-game command YUP adds. It is written for **server admins** and **pack makers** who need to give items, inspect plushes, hot-reload config-backed data, rebuild the served resource pack, and pull in new content on demand.

All commands live under a single root literal: **`/yup`**. There is no bare `/yup` executor and no `help` subcommand — every subcommand is registered as its own branch and merged by Brigadier into the one `/yup` tree. The same command set is registered on both loaders (Fabric and NeoForge); neither adds extra subcommands.

> [!NOTE]
> **Permissions:** Every subcommand requires **op / permission level 2** (`hasPermission(2)`), with one exception — `/yup dollinfo` has no permission requirement and is usable by anyone (level 0).

## Command tree at a glance

| Command | Permission | Purpose |
| --- | --- | --- |
| `/yup dollinfo <plush>` | level 0 (anyone) | Print a plush's model flags |
| `/yup give <player> ...` | level 2 | Give a plush (specific / random / by rarity) |
| `/yup decorativegive <player> <decorative> [flags/variants]` | level 2 | Give a decorative block |
| `/yup resourcepack rebuild` | level 2 | Rebuild and re-push the served pack |
| `/yup resourcepack saveexample` | level 2 | Write a worked example sub-pack |
| `/yup reload_rarity` | level 2 | Reload plush rarity overrides |
| `/yup reload_weights` | level 2 | Reload rarity weights from config |
| `/yup recreate_weights` | level 2 | Recreate the rarity weights config with defaults |
| `/yup reload_loot_groups` | level 2 | Reload loot groups |
| `/yup intable <loot_table> <search_string>` | level 2 | Search a loot table for drops |
| `/yup config status` | level 2 | Preview pending config sync |
| `/yup config sync` | level 2 | Apply config sync and reload caches |

The give commands are flat: `give` gives plushes and `decorativegive` gives decorative blocks. They are separate branches, not subcommands of one parent.

## Inspecting plushes

### `/yup dollinfo <plush>`

Prints the given plush's model flags as `flag=true/false` pairs. This is the only command with **no permission requirement** (usable by anyone). The `<plush>` argument is a single word, suggested from the registered plush ids. An unknown id fails with `Plush 'X' is not registered`.

```text
# Inspect a plush's model flags (no op required)
/yup dollinfo applin
```

## Giving items

### `/yup give <player> ...` (op level 2)

`<player>` is a player selector. There are three branches:

- **`random`** — gives a random valid plush across all registered plushes and flag combinations.
- **`rarity <rarity>`** — gives a random plush whose effective rarity equals `<rarity>`. Suggestions are the `PlushRarity` values **except `NONE`**, lowercased.
- **`<plush> [flag1 [flag2 [flag3 [flag4]]]]`** — gives that specific plush with up to four model flags. Flag suggestions only offer the plush's available **true** flags that are not already used. Missing required-flag combinations are rejected.

```text
# Give a specific plush with model flags
/yup give @p applin shiny

# Give a random plush
/yup give @p random

# Give a random plush of a given rarity (rarity != none)
/yup give @p rarity legendary
```

> [!NOTE]
> `/yup give <player> rarity NONE` is explicitly rejected with `Cannot give a plush with rarity NONE`. An unrecognized value fails with `Unknown rarity: X`.

### `/yup decorativegive <player> <decorative> [flag1..flag4]` (op level 2)

`<decorative>` is the decoration definition id, suggested from the registered decorative entries. Each of up to four trailing arguments can be **either**:

- a `ModelFlag` tag-name, **or**
- a non-stackable NBT variant in `key=value` form.

Suggestions include both the flag tag-names and the `nbtKey=value` options for non-stackable variants. An unknown token fails with `Unknown flag or variant: X`; an unsupported flag fails with `Flag 'X' is not supported for <id>`.

```text
# Give a decorative block, with a flag and a non-stackable NBT variant
/yup decorativegive @p applin_basket gigantic color=red
```

## Resource pack admin tools (op level 2)

> [!NOTE]
> These commands manage the server-served resource pack. See [Resource Packs](Resource-Packs) and [Custom Content & Admin Override Packs](Custom-Content-Packs) for the full pack-building workflow.

### `/yup resourcepack rebuild`

Rebuilds the served pack from `config/yup/resourcepack/`, reports `FOUND`/`MISS` for the `custom/` subdirectory, prints the built zip path and its SHA1, then resolves distribution and re-pushes the pack to all online players. It fails if there is nothing to distribute — for example, no custom resources with `include_builtin_assets` off, or `distribution=remote_url` without a usable `remote_url` / `remote_sha1`.

### `/yup resourcepack saveexample`

Writes a fully-worked example sub-pack into `config/yup/resourcepack/example/`. It copies bundled plush and decoration assets (as the example ids `exampleplush` and `exampledeco`), writes six per-id override JSON files plus a `README.txt`, and tells you to run `/yup resourcepack rebuild` (or rejoin) to load it.

The six override files are written under `yup/config/`:

```text
config/yup/resourcepack/example/
├── assets/
│   ├── plushes/...
│   └── decorations/...
├── yup/config/
│   ├── plush_rarity.json
│   ├── ignored_rarity_flags.json
│   ├── rarity_acquisition_divisors.json
│   ├── plush_names.json
│   ├── plush_descriptions.json
│   └── rarity_weights.json
└── README.txt
```

```text
# Resource pack admin tools (op level 2)
/yup resourcepack rebuild
/yup resourcepack saveexample
```

## Hot-reload commands (op level 2)

All of these take no arguments and apply changes without a server restart. See [Configuration](Configuration) for the underlying config files.

| Command | Effect | Message |
| --- | --- | --- |
| `/yup reload_rarity` | Reloads the JSON config files (see below). | `Reloaded plush rarities, ignored flags and acquisition divisors. …` |
| `/yup reload_weights` | Reloads the JSON config files (see below). | `Reloaded rarity weights. …` |
| `/yup recreate_weights` | Resets `rarity_weights.json` to the bundled default (the previous file is backed up to `config/yup/.sync/backups/`), then reloads. A hidden file isn't created. | `rarity_weights.json reset to the bundled default. …` |
| `/yup reload_loot_groups` | Reloads the JSON config files (see below) and reports the group count. | `Reloaded loot groups. …`, `N loot group(s) loaded.` |

All four reload every JSON config file together (`plush_rarity.json`, `ignored_rarity_flags.json`,
`rarity_acquisition_divisors.json`, `plush_names.json`, `plush_descriptions.json`,
`rarity_weights.json`, `loot_groups.json`) so the loot and tooltip caches stay consistent. They also
rebuild the served resource pack and re-send it to connected players when the values clients see
changed. A file that can't be used (for example broken JSON) keeps its previous values. Problems
(skipped entries, unusable files) are listed in chat, up to 10 lines, and in the server log.

Loot rolls use the new values at once: which plush or decorative a chest gives is decided when the
chest is opened. Which loot tables get a pool (a group's `loot_tables`) and the drop chances are set
when the loot tables load, so changes to those apply after `/reload`.

```text
# Hot-reload config-backed data without a restart
/yup reload_rarity
/yup reload_weights
/yup recreate_weights
/yup reload_loot_groups
```

## Searching loot tables

### `/yup intable <loot_table> <search_string>` (op level 2)

`<loot_table>` is a resource location suggested from the server's reloadable loot-table registry (substring match anywhere in the id). `<search_string>` is a greedy string. The command searches the table's entries for the string. For every `yup:random_plush` entry (the pools YUP injects and any datapack's), it searches what that entry can roll under the current config, matching the item id, plush or decorative id and flags. It prints clickable chat results:

- **Vanilla entries** suggest a `/give @s <name>` command.
- **YUP rolls** run the matching give command (`/yup give` or `/yup decorativegive`).

It returns the number of matches found.

```text
# Search what YUP/vanilla items a loot table can drop (clickable give links)
/yup intable minecraft:chests/simple_dungeon shiny
```

## Config sync (op level 2)

Both config subcommands run with `force=true`, so they work even when `auto_update_configs` is turned **off**. This is intentional: admins who keep auto-updates off can still pull in new content on demand. Frozen files are always respected (skipped). See [Configuration](Configuration) for `auto_update_configs` and frozen files.

### `/yup config status`

Runs a forced sync **preview** (nothing is applied). It prints the current `auto_update_configs` mode (yellow if off, green otherwise) and lists the pending `+new` / `~changed` / overwritten / skipped files. It then tells you to run `config sync` to apply.

### `/yup config sync`

Applies a forced sync, then reloads every config-backed cache — plush rarity overrides / ignored flags / acquisition divisors, plush name / description overrides, rarity weights, and loot groups — like the reload commands above, so changes take effect without a restart. Frozen files are respected; it reports the applied `+new` / `~changed` / overwritten / skipped files.

```text
# Preview vs apply config sync (works even with auto_update_configs off)
/yup config status
/yup config sync
```

## Related pages

- [Configuration](Configuration)
- [Resource Packs](Resource-Packs)
- [Custom Content & Admin Override Packs](Custom-Content-Packs)
- [Commands](Commands)

## Where to look in code

- `common/src/main/java/net/yurgsy/yup/command/ModCommands.java` — registers all 9 command classes.
- `common/src/main/java/net/yurgsy/yup/command/PlushInfoCMD.java` — `dollinfo`; the only subcommand without a permission requirement.
- `common/src/main/java/net/yurgsy/yup/command/PlushGiveCMD.java` — `give random|rarity|<plush>+flags` (perm 2).
- `common/src/main/java/net/yurgsy/yup/command/DecorativeGiveCMD.java` — `decorativegive` flags + `key=value` NBT variants (perm 2).
- `common/src/main/java/net/yurgsy/yup/command/ResourcePackCMD.java` — `resourcepack rebuild|saveexample` (perm 2).
- `common/src/main/java/net/yurgsy/yup/command/ReloadRarityCMD.java` — `reload_rarity` (perm 2).
- `common/src/main/java/net/yurgsy/yup/command/ReloadWeightsCMD.java` — `reload_weights`, `recreate_weights` (perm 2).
- `common/src/main/java/net/yurgsy/yup/command/ReloadLootGroupsCMD.java` — `reload_loot_groups` (perm 2).
- `common/src/main/java/net/yurgsy/yup/command/IntableSearchCMD.java` — `intable <loot_table> <search_string>` (perm 2).
- `common/src/main/java/net/yurgsy/yup/command/ConfigSyncCMD.java` — `config status|sync` (perm 2, `force=true`).
- `fabric/src/main/java/net/yurgsy/yup/YupFabric.java`, `neoforge/src/main/java/net/yurgsy/yup/YupNeoForge.java` — loader glue; both delegate to `ModCommands`.
