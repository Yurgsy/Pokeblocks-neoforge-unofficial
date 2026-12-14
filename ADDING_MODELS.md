# Adding Custom Pokemon Models to Pokeblocks

This guide is for **players/packmakers** adding your own plushies to an installed copy of the mod
via the config folder. (Mod developers editing the source tree should read
[ADDING_MODELS DEVS ONLY.md](ADDING_MODELS%20DEVS%20ONLY.md).)

## Quick Start

1. Find your custom folder: `config/Pokeblocks/resourcepack/custom/`
2. Put your files in `custom/assets/models/`, `custom/assets/textures/`,
   `custom/assets/animations/`
3. (Optional) Set rarity in `config/Pokeblocks/doll_rarity.json`
4. Launch / restart the game

## Folder Structure

The mod reads custom assets from a **simplified, flat** layout and remaps them into a
generated resource pack automatically. Place files directly in these folders (no
sub-directories):

```
config/Pokeblocks/resourcepack/custom/
├── assets/
│   ├── models/        # *.geo.json model files
│   ├── textures/      # *.png texture files
│   └── animations/    # *.animation.json files (optional)
└── pack.png           # optional custom pack icon
```

> You can also drop a complete pack — a folder **or** a `.zip` — directly into
> `config/Pokeblocks/resourcepack/` (anything other than the `custom` folder), using the same
> `assets/{models,textures,animations}/` layout, or the typed layout
> `assets/dolls/{models,textures,animations}/<bare name>` described in the wiki
> (Custom-Content-Packs). The `custom` folder is loaded last, so its files win on conflicts.

## File Names

A plushie file name is `pokedoll_<id>[__<flags>][_<marker>]`:

- `<id>` is lowercase, with single underscores for spaces (`ho_oh`, `mr_mime`, `applin_basket`).
  It must not contain a double underscore.
- Flags come after a **double underscore**, by name, in **alphabetical order**, joined with single
  underscores: `pokedoll_snorunt__animated_family_shiny_texture.png`.
- Model and animation names only list the flags that change the model (see the table below).
  Texture names list every flag that changes the texture.
- A marker (`squeak`, `squeak_<n>`, `state_<n>`) always comes last.

Files with an unknown flag, or flags out of alphabetical order, are ignored and named in the log.
Old-style names (single underscore, any flag order, e.g. `pokedoll_eiscue_noice_shiny_texture.png`)
in a server's custom pack are upgraded automatically when the pack is built. To rename old files
on disk, run `python tools/migrate_plush_names.py <folder>` (dry run) and then add `--apply`.

### Files per plushie

| File | Goes in | Required? |
|------|---------|-----------|
| Base model `pokedoll_<id>.geo.json` | `assets/models/` | **Yes** (or only variant models, see below) |
| Base texture `pokedoll_<id>_texture.png` | `assets/textures/` | **Yes** |
| Shiny texture `pokedoll_<id>__shiny_texture.png` | `assets/textures/` | Optional |
| Squeak texture `pokedoll_<id>__squeak_texture.png` | `assets/textures/` | Optional |
| Animation `pokedoll_<id>.animation.json` | `assets/animations/` | Optional |
| Variant files (`__<flags>`) | matching folder | Optional |

> A bare `pokedoll_<id>.png` is accepted, but the recommended convention is the `_texture`
> suffix: `pokedoll_<id>_texture.png`.

A plushie may ship only variant models and no flagless base model (sinistea ships only
`pokedoll_sinistea__antique` and `pokedoll_sinistea__phony`); it then exists only in those variants.

Figurine-style models (the former figurines) are ordinary plushies. A bone named `box` (the
display case) is hidden on every plushie for now; it will be shown once plushies can be sealed.

## Flags

| Flag | In model/animation names | In texture names | Notes |
|------|--------------------------|------------------|-------|
| **animated** | yes | yes | Animated variant |
| **antique** | yes | yes | Can't combine with phony |
| **eared** | yes | yes | Combines with spiky |
| **family** | yes | yes | Family group variant |
| **female** / **male** | no | yes | Mutually exclusive gender variants |
| **netherite** | no | yes | Netherite variant |
| **noice** | yes | yes | No-ice variant |
| **phony** | yes | yes | Can't combine with antique |
| **posed** | yes | yes | Special pose |
| **shiny** | no | yes | Shiny coloring (auto-rarity: shiny) |
| **spiky** | yes | yes | e.g. spiky-eared Pichu |
| **zenith** | yes | yes | Zenith variant |
| **gigantic** | never | never | Always available; large scale |

Example: `pokedoll_pikachu__posed.geo.json` + `pokedoll_pikachu__posed_texture.png`, and a shiny
posed texture `pokedoll_pikachu__posed_shiny_texture.png` (the model stays `__posed`).

When a variant has no texture for its exact flag set, the game falls back to the texture of a
smaller flag set, keeping shape flags over shiny.

## Squeak Textures

A doll can ship an alternate texture shown only while it is being squeaked (right-clicked).
Add a `squeak` marker **after** the flags:

| File | Shown |
|------|-------|
| `pokedoll_pikachu__squeak_texture.png` | every squeak of any pikachu variant |
| `pokedoll_pikachu__shiny_squeak_texture.png` | every squeak of a *shiny* pikachu |

Add a number to cycle through several, one frame per squeak, looping after the last:

```
pokedoll_pikachu__squeak_1_texture.png   1st squeak
pokedoll_pikachu__squeak_2_texture.png   2nd squeak
pokedoll_pikachu__squeak_3_texture.png   3rd squeak, then back to squeak_1
```

- Number from `1` with no gaps — the game stops at the first missing number.
- Numbered files win over an unnumbered `squeak` file for the same variant.
- Flag matching is the same as for regular textures: most specific first, falling back to a
  less specific squeak texture (so one `__squeak` file can cover every variant). A sequence is
  always taken whole from one variant — frames are never mixed.
- A squeak texture only re-skins a variant that already exists. It never creates a doll, a
  variant or a rarity entry, so it needs no `doll_rarity.json` entry.
- A bare `pokedoll_<id>__squeak.png` (no `_texture`) works too, as with any texture.

### Required flag combinations
If you provide `pokedoll_snorunt__animated_family.geo.json` without the individual
`pokedoll_snorunt__family.geo.json` / `pokedoll_snorunt__animated.geo.json` models, the
`family + animated` flags become a required pair (both must be applied together).

## Idle animations and rendering cost

A placed doll whose `animation.idle` is a **pose** (constant values or single-keyframe channels, no
timelines, no molang) is baked into the chunk mesh like an ordinary block and costs nothing per frame,
however many are placed. A doll whose idle has a real timeline or a molang expression visibly moves, so
it stays on the per-frame GeckoLib renderer. Keep idle animations static unless the motion is the point;
if a doll must move, know that a wall of them costs a wall's worth of frames. The same goes for models
that reach more than one block past their position in any direction: they are kept on the live renderer
so they can't be clipped at chunk-section edges.

## Hitboxes

You don't configure hitboxes — the mod derives each doll's hitbox from its `.geo.json`
automatically (on both server and client), rotated to how it was placed. It's a **single box
sized to fit the model**: it never sticks out past the model on any side (it sits at or just
inside the real surface), and very thin parts (paper-thin decal cubes, 1px fins) are ignored
rather than padded. Because it's one box, it can't hug a concave or diagonal silhouette — the
gaps around, say, a thin tail are expected. If a model can't be read, that doll just uses the
classic centered box.

## Rarity

Edit `config/Pokeblocks/doll_rarity.json` — a JSON array of `"<id> [flag...] <rarity>"`:

```json
[
  "pikachu uncommon",
  "pikachu posed rare",
  "calyrex epic",
  "calyrex animated legendary"
]
```

Rarities: `none`, `common`, `uncommon`, `rare`, `epic`, `legendary`, `shiny`, `gigantic`.

- No entry → defaults to `common`.
- **Shiny** and **gigantic** variants get their rarity automatically — no entry needed.
- Every other variant (posed/animated/family/…) needs its own line to set a non-common rarity.

## Names & descriptions

- `config/Pokeblocks/pokedoll_names.json` — `"<id> <Display Name>"` sets the display name
  (otherwise it's derived from the id: `mr_mime` → "Mr Mime").
- `config/Pokeblocks/pokedoll_descriptions.json` — `"<id> <text>"` sets the flavor text shown in
  the tooltip and the compendium.

## Custom Pack Icon

Put a `pack.png` in `config/Pokeblocks/resourcepack/custom/` to set the generated pack's icon.

## Reloading Changes

- **Rarity:** `/pokeblocks reload_rarity`
- **Weights:** `/pokeblocks reload_weights`
- **New models/textures:** restart the game (the resource pack is regenerated on launch)

## Troubleshooting

1. **Not appearing?** Check file names match the convention exactly (double underscore,
   alphabetical flags), that the base model + texture exist, and read the console log — the mod
   names ignored files and any skipped doll (missing model/texture).
2. **Wrong texture when placed?** Use the `_texture.png` suffix and make sure the texture's flags
   match the variant.
3. **Animation broken?** Verify the JSON is valid and the filename flags match the model.
4. **Case sensitivity** — keep everything lowercase.

The startup log confirms detection:
```
[Pokeblocks] Custom resource pack: 7 model(s), 14 texture(s), 0 animation(s)
[Pokeblocks] resource scan: 7 pokemon (7 new)
```
