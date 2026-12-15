# Changelog

Newest release first. Add notes under `## [ Unreleased ] `, grouped as Added, Changed,
Fixed and Removed. `tools/bump_version.py` turns that section into the release. 
The original Pokeblocks changelog is in `archive/docs/CHANGELOG-pokeblocks.md`.

## [Unreleased]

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
