# Changelog

Newest release first. While you work, add notes under `## [Unreleased]`, grouped as Added, Changed,
Fixed and Removed. `tools/bump_version.py` turns that section into the release (see
`docs/RELEASING.md`). The original Pokeblocks changelog is in `archive/docs/CHANGELOG-pokeblocks.md`.

## [Unreleased]

First YUP! Unlimited Plushies! release, forked from Pokeblocks 2.0.0 by MrShawn. It doesn't load
Pokeblocks worlds or configs: plushies placed or held in a Pokeblocks world are lost.

### Changed
- Renamed to YUP! Unlimited Plushies! (mod id `yup`). Dolls are now plushes: the item is `yup:plush`
  (`{id:"yup:plush", plush:"applin"}`), commands are under `/yup` (`/yup give` replaces
  `/pokeblocks pokegive`), and the config is in `config/yup/` (`plush_rarity.json`,
  `plush_names.json`, `plush_descriptions.json`).
- Datapack ids: the `yup:random_plush` loot function, the `yup:plush` item predicate, the
  `yup:gigantic_plush` and `yup:throwable_plush` recipe types, and `"plush"` fields in recipes and
  loot JSON.
- Plush files are named `plush_<id>[__<flags>]`, with the flags after a double underscore in
  alphabetical order (`plush_eiscue__noice_shiny_texture.png`). Server packs that use the old names
  (`pokedoll_` prefix, single-underscore flags) are renamed when the pack is built, and
  `tools/migrate_plush_names.py` renames files on disk. In server packs, plushes go in
  `assets/plushes/`; `dolls/` and `figurines/` still work.
- Figurines are regular plushes now, and they drop from loot like the others.
- Right-clicking a plush only squeaks it.

### Removed
- Pokedoll Phone and dig sites, laser pointer, doll surgery and trapped dolls, figurine companions,
  popping and waxing, the Poke Coin and raid items, and the old `pokeblock_*` cube blocks.
- Forge support and the converter for Pokeblocks 1.5.0 worlds.
- The compendiums are hidden (creative only, marked incomplete) until their art is replaced.

### Fixed
- The served resource pack uses `pack_format` 34, the right one for 1.21.1.
- An invalid `drop_chance` falls back to the 0.33 default instead of 0.15.
- The overlapping-face (z-fight) fix no longer mixes up different models that look alike.
- Squishing and squeaking a plush no longer saves its chunk.
