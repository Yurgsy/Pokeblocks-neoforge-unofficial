# Changelog

Newest release first. Add notes under `## [ Unreleased ] `, grouped as Added, Changed,
Fixed and Removed. `tools/bump_version.py` turns that section into the release. 
The original Pokeblocks changelog is in `archive/docs/CHANGELOG-pokeblocks.md`.

## [Unreleased]

### Added
- `[resourcepack] self_host_port` in `config.toml`: a fixed port for the self-hosted pack server, so
  public servers can forward it. The default `0` still picks any free port.

### Changed
- `kick_on_decline` now defaults to `false`: players who decline the server pack, or whose download
  fails, keep playing (custom plushes show as the placeholder for them). Existing `config.toml` files
  keep the value they have.

### Fixed
- Worlds opened to LAN advertise the host's LAN address for the resource pack instead of `127.0.0.1`,
  so LAN guests can download it.
- The self-hosted pack server stops when the server stops, including when you leave a singleplayer
  world. In plain singleplayer it only listens on this computer.
- Rebuilding the server pack no longer deletes the served zip first, so downloads and joins during a
  rebuild still get a pack.
- NeoForge: landing on a placed plush no longer logs "Could not spawn particle effect" errors, and
  shows the plush's own particles.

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
