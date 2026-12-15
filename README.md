# YUP! Unlimited Plushies

Want plushies, you're in the right place.

A mod splitting off of MrShawns wonderful work on PokeBlocks, we aim to support your plushie needs with plenty of plushies and an easy time of adding more to your game!

1.21.1 mod for NeoForge and Fabric.

## Features

pet them

squish them

sacrifice them to gamble for more! (wip)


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

* **[Adding Models Guide](ADDING_MODELS.md)**: Instructions for importing new 3D assets, including
  the `pokedoll_<id>__<flags>` file names.

## Mod Compatibility

All integrations are optional: the mod runs unchanged when the other mod is absent.

* **JEI (Just Enough Items)** — NeoForge and Fabric. Every valid doll and decoration variant is
  listed as its own entry, and every Pokeblocks crafting recipe is viewable, including the dynamic
  ones (throwable and gigantic dolls), which cycle through every doll with its exact result.
* **Curios** (NeoForge) / **Trinkets** (Fabric) — dolls can also be worn in an accessory head slot.

## Building

`./gradlew build` produces `pokeblocks-<loader>-<version>-<minecraft_version>.jar` in each loader's
`build/libs`. The build pulls Parchment mappings from `maven.parchmentmc.org`; when that host is down, a machine that has built before can still build with
`./gradlew --offline build` (everything needed is in Gradle's cache). CI has no such cache and will
fail until the host is back.

## Credits and License

* **Original Author**: Shawn11564 (MrShawn)
* **Author**: Yurgsy
* **Contributors**: KaptainWutax, Yurgsy, Claude ig? (I kept some backend code MrShawn made with Claude)
* **License**: [CC BY-NC-SA 4.0](LICENSE). This covers the code and all assets. You may share and
  adapt them for non-commercial purposes if you credit the authors and release your changes under
  the same license.

Pokémon and all related names, designs and trademarks belong to Nintendo, Game Freak, Creatures Inc.
and The Pokémon Company. They are not covered by this license. YUP! Unlimited Plushies is an unofficial fan project and is not affiliated with or endorsed by them.