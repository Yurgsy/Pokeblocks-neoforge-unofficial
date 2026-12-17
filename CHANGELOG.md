# Changelog

Newest release first. Add notes under `## [ Unreleased ] `, grouped as Added, Changed,
Fixed and Removed. `tools/bump_version.py` turns that section into the release. 
The original Pokeblocks changelog is in `archive/docs/CHANGELOG-pokeblocks.md`.

## [Unreleased]

### Added
- `[resourcepack] self_host_port` in `config.toml`: a fixed port for the self-hosted pack server, `0` still picks any free port.
- Resource packs can override `loot_groups.json` too (a pack's group replaces the one with the same name)

### Changed
- `kick_on_decline` now defaults to `false`
- Config entries with a mistyped flag are skipped with a warning instead of quietly changing a different variant; `/yup give` rejects unknown flags
- A broken config file keeps its previous values on reload (bundled default on server start), and the log says why
- Reload commands list config problems in chat (skipped entries, unusable files), up to 10 lines
- All reload commands reload every config file and re-send the server pack when tooltip values changed
- `/yup recreate_weights` backs up the old file and restores the bundled default
- Tooltip rarity honors `ignored_rarity_flags.json`, like loot does

### Fixed
- Worlds opened to LAN advertise the host's LAN address for the resource pack instead of `127.0.0.1`
- The self-hosted pack server terminates properly
- Changed process of pack rebuild on server to avoid gap in any files served.
- NeoForge: stomping a plushie no longer crashes your game
- Weight `0` in `rarity_weights.json` keeps that tier out of loot, as the file says
- Config sync no longer adds a duplicate bundled entry when yours lists the flags in another order
- Config parsing works on Turkish/Azeri system languages
- `config.toml`: `#` inside quoted values, comment lines inside lists, out-of-range `drop_chance`, case of file names in `frozen_files`/`show_files`/`hide_files`
- One failing step at server start no longer skips the rest
- Singleplayer and LAN hosts use the world's own config for tooltips and loot

## [0.1.0] - 2026-12-15

First YUP! Unlimited Plushies! release, forked from Pokeblocks 2.0.0 by MrShawn. Removes a lot, will break things if you treat it like an update to Pokeblocks.

### Changed
- Renamed to "YUP! Unlimited Plushies!" (mod id `yup`). Dolls are now plushes: the item is `yup:plush`
- Datapack ids, item predicates, etc, are all yup or plush instead of pokeblocks or pokedolls etc.
- Plush files are named `plush_<id>[__<flags>]`, with the flags after a double underscore in
  alphabetical order (`plush_eiscue__noice_shiny_texture.png`). In server packs, plushes go in
  `assets/plushes/` (`dolls/` and `figurines/` still work.)
- Figurines are regular plushes now, no more figurines

### Removed
- Pokedoll Phone and dig sites
- Laser pointer
- Doll surgery and trapped dolls
- Figurine companions
- Poke Coin and raid items
- pokeblock_* cube blocks.
- Forge support
- Compendiums kinda
- Plushes dying when you squish them too much (why was that a thing)

### Fixed
- Pack format number for base pack
- Z fight issues
- Chunk saving triggering when you squish a fella
