# YUP! Unlimited Plushies!

Want plushies? you're in the right place.

A mod splitting off of MrShawns wonderful work on PokeBlocks, we aim to support your plushie needs with plenty of plushies and an easy time of adding more to your game!

1.21.1 mod for NeoForge and Fabric.

## Features

pet them

squish them

sacrifice them to gamble for more! (wip)


## Configuration

Rarities, weights, loot and names are managed in `config/yup/` (`config.toml`, `plush_rarity.json`,
`rarity_weights.json`, `plush_names.json`, …). See the [Configuration](wiki/Configuration.md) page.

### Commands

* `/yup give <player> <plush> [flags...]`: Gives a plush (also `random` and `rarity <rarity>`).
* `/yup reload_rarity`: Reloads plush rarity assignments.
* `/yup reload_weights`: Reloads rarity weight configurations.

All commands are listed on the [Commands](wiki/Commands.md) page.

## Included Plushies

* **Common**: Bulbasaur, Charmander, Squirtle, Smoliv, Rellor, Swinub, Happiny.
* **Uncommon**: Lickitung, Mareep, Dolliv, Arboliva, Wooper, Gastly, Shellder.
* **Rare**: Flaaffy, Snorlax, Sentret, Furret, Munchlax, Wartortle, Eevee.
* **Epic**: Calyrex, Ampharos, Sableye, Absol, Ivysaur, Riolu, Froslass.
* **Legendary**: Venusaur, Blastoise, Gengar, Corviknight, Kyogre.

## Documentation

* **[Adding Models Guide](ADDING_MODELS.md)**: Instructions for importing new 3D assets, including
  the `plush_<id>__<flags>` file names.
* **[Wiki](wiki/Home.md)**: commands, configuration, resource packs, loot and datapacks.
* **[Changelog](CHANGELOG.md)** and **[Releasing](docs/RELEASING.md)**: how versions and release
  notes work.

## Mod Compatibility

All integrations are optional: the mod runs unchanged when the other mod is absent.

* **JEI (Just Enough Items)** — NeoForge and Fabric. Every valid plush and decoration variant is
  listed as its own entry, and every YUP crafting recipe is viewable, including the dynamic
  ones (throwable and gigantic plushes), which cycle through every plush with its exact result.
* **Curios** (NeoForge) / **Trinkets** (Fabric) — plushes can also be worn in an accessory head slot.

## Building

`./gradlew build` produces `yup-<loader>-<version>-<minecraft_version>.jar` in each loader's
`build/libs`. The build pulls Parchment mappings from `maven.parchmentmc.org`; when that host is down, a machine that has built before can still build with
`./gradlew --offline build` (everything needed is in Gradle's cache). CI has no such cache and will
fail until the host is back.

## FAQ
**Q:** Why fork?

**A:** Originally to make a neoforge port and some features I wanted


**Q:** Why make a seperate mod now?

**A:** I'm fundamentally against using AI for any asset generation personally, also I have a different perspective on what I'd like from a plushie mod vs MrShawns current vision.


**Q:** Can u port to [something]

**A:** Idk man maybe later

## Credits and License

* **Original Author**: Shawn11564 (MrShawn), original Pokeblocks mod
* **Author**: Yurgsy
* **Contributors**: KaptainWutax, Yurgsy, Claude ig? (I have no issue keeping backend code MrShawn made with Claude)
* **Model artists** (For base plushes): mello, two other people I need to ask if they want me to share their names, the person who made the Holo girls remind me to find their disc, Yurgsy
* **License**: [CC BY-NC-SA 4.0](LICENSE). This covers the code and all assets. You may share and
  adapt them for non-commercial purposes if you credit the authors and release your changes under
  the same license.

Pokémon and all related names, designs and trademarks belong to Nintendo, Game Freak, Creatures Inc.
and The Pokémon Company. They are not covered by this license. YUP! Unlimited Plushies is an unofficial fan project and is not affiliated with or endorsed by them.
