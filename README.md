# Plushies Unlimited (Pokeblocks Lite)

Adds plushies to the game.
Forked from MrShawns pokeblocks mod, aims to reduce AI assets to zero and then expand beyond Pokemon.

1.21.1 mod for Neoforge, Forge (for now), and Fabric.

## Features

* **3D Animated Models**: Over 67 models.
* **Variants**: Includes Shiny, posed, animated, and gigantic versions.
* **Multiloader Support**: Compatible with NeoForge, Fabric (WIP), and Forge (WIP).

## Configuration

Rarities and weights are managed via `config/Pokeblocks`.

### Commands

* `/pokeblocks reload_rarity`: Reloads Pokemon rarity assignments.
* `/pokeblocks reload_weights`: Reloads rarity weight configurations.

## Included Plushies

* **Common**: Bulbasaur, Charmander, Squirtle, Smoliv, Rellor, Swinub, Happiny.
* **Uncommon**: Lickitung, Mareep, Dolliv, Arboliva, Wooper, Gastly, Shellder.
* **Rare**: Flaaffy, Snorlax, Sentret, Furret, Munchlax, Wartortle, Eevee.
* **Epic**: Calyrex, Ampharos, Sableye, Absol, Ivysaur, Riolu, Froslass.
* **Legendary**: Venusaur, Blastoise, Gengar, Corviknight, Kyogre.

## Documentation

* **[Adding Models Guide](ADDING_MODELS.md)**: Instructions for importing new 3D assets.

## Mod Compatibility

All integrations are optional: the mod runs unchanged when the other mod is absent.

* **JEI (Just Enough Items)** — Forge, NeoForge and Fabric. Every valid doll, figurine and decoration
  variant is listed as its own entry, and every Pokeblocks crafting recipe is viewable, including the
  dynamic ones (throwable / trapped / gigantic dolls, the Pokedoll Phone, laser pointer dyeing), which
  cycle through every doll with its exact result.
* **Curios** (NeoForge) / **Trinkets** (Fabric) — dolls can also be worn in an accessory head slot.

## Building

`./gradlew build` produces `pokeblocks-<loader>-<version>-<minecraft_version>.jar` in each loader's
`build/libs`. The build pulls Parchment mappings and Forge's Parchment plugin from
`maven.parchmentmc.org`; when that host is down, a machine that has built before can still build with
`./gradlew --offline build` (everything needed is in Gradle's cache). CI has no such cache and will
fail until the host is back.

## Credits and License

* **Original Author**: Shawn11564 (MrShawn)
* **Author**: I'd still say it's Shawn11564 until meaningful additions are added
* **Contributors**: KaptainWutax, Yurgsy
* **License**: [CC BY-NC-SA 4.0](LICENSE). This covers the code and all assets. You may share and
  adapt them for non-commercial purposes if you credit the authors and release your changes under
  the same license.

Pokémon and all related names, designs and trademarks belong to Nintendo, Game Freak, Creatures Inc.
and The Pokémon Company. They are not covered by this license. Pokeblocks is an unofficial fan
project and is not affiliated with or endorsed by them.