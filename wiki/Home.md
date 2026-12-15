# YUP! Unlimited Plushies! — Wiki

Admin and pack-maker documentation for **YUP! Unlimited Plushies!** (Minecraft 1.21.1, Fabric and NeoForge). These pages document how to configure the mod, how custom plushes are packaged and served to players, and the in-game commands that drive it all.

Everything is server-side — admins edit files under `config/yup/` and run `/yup` commands; players only have to accept the served pack.

## Pages

- [Configuration](Configuration) — The `config.toml` settings, the managed JSON override files (rarity, names, descriptions, weights, loot groups), and how config sync keeps them up to date.
- [Resource Packs](Resource-Packs) — How the merged custom pack is built, served (self-hosted or remote URL), and content-hashed so client downloads stay cached and stable across restarts.
- [Custom Content & Admin Override Packs](Custom-Content-Packs) — Authoring sub-packs to add your own plushes and decorations, or override existing content, without touching the mod jar.
- [Commands](Commands) — Every `/yup` subcommand: giving items, inspecting plushes, hot-reloading config-backed data, and rebuilding or re-pushing the served pack.
- [Compendiums](Compendiums) — The Plush Compendium book (disabled for now): how per-player collection tracking works and where entry descriptions come from.
- [Loot & Datapacks](Loot-and-Datapacks) — Putting plushes in your own loot tables and advancements: the canonical `block_entity_data` component, the `yup:random_plush` loot function and the `yup:plush` item predicate.
