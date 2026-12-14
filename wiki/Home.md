# Pokeblocks — Upcoming Update Wiki

Admin and pack-maker documentation for the Pokeblocks **Upcoming Update** (Minecraft 1.21.1, Fabric and NeoForge). These pages document the final, settled behavior of the update: how to configure the mod, how custom dolls are packaged and served to players, and the in-game commands that drive it all.

Everything is server-side — admins edit files under `config/Pokeblocks/` and run `/pokeblocks` commands; players only have to accept the served pack.

## Pages

- [Configuration](Configuration) — The `config.toml` settings, the managed JSON override files (rarity, names, descriptions, weights, loot groups), and how config sync keeps them up to date.
- [Resource Packs](Resource-Packs) — How the merged custom pack is built, served (self-hosted or remote URL), and content-hashed so client downloads stay cached and stable across restarts.
- [Custom Content & Admin Override Packs](Custom-Content-Packs) — Authoring sub-packs to add your own dolls and decorations, or override existing content, without touching the mod jar.
- [Commands](Commands) — Every `/pokeblocks` subcommand: giving items, inspecting dolls, hot-reloading config-backed data, and rebuilding or re-pushing the served pack.
- [Compendiums](Compendiums) — The Doll Compendium book (disabled for now): how per-player collection tracking works and where entry descriptions come from.
- [Loot & Datapacks](Loot-and-Datapacks) — Putting dolls in your own loot tables and advancements: the canonical `block_entity_data` component, the `pokeblocks:random_doll` loot function and the `pokeblocks:doll` item predicate.
