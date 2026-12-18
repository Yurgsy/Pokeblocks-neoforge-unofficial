# Changelog

Newest release first. Add notes under `## [ Unreleased ] `, grouped as Added, Changed,
Fixed and Removed. `tools/bump_version.py` turns that section into the release. 
The original Pokeblocks changelog is in `archive/docs/CHANGELOG-pokeblocks.md`.

## [Unreleased]

## [0.1.2] - 2026-12-17

### Added
- `yup:random_plush` can now include decoratives
- `/yup intable` to list what a tables `yup:random_plush` entries can roll

### Changed
- Adjust how loot spawns in chest to reduce need for reload
- `yup:random_plush` with nothing to pick drops nothing instead of a blank plush

### Fixed
- Loot tables at server start used the bundled `loot_groups.json` 
- `yup:random_plush` no longer rebuilds the whole plush list on every roll

## [0.1.1] - 2026-12-17

### Added
- `[resourcepack] self_host_port` in `config.toml`
- Resource packs can override `loot_groups.json` too (a pack's group replaces the one with the same name)

### Changed
- `kick_on_decline` now defaults to `false`
- Bad commands and configs give feedback in chat too.
- A broken config files now use previous configs.
- All reload commands reload every config file and re-send the server pack when tooltip values changed
- `/yup recreate_weights` backs up the old file and restores the bundled default
- Tooltip rarity honors `ignored_rarity_flags.json`

### Fixed
- Worlds opened to LAN advertise the host's LAN address for the resource pack instead of `127.0.0.1`
- The self-hosted pack server terminates properly
- NeoForge: stomping a plushie no longer crashes your game
- Weight `0` in `rarity_weights.json` now blocks from loot
- Resolve several issues with syncing of config and resources that could cause problems.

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
