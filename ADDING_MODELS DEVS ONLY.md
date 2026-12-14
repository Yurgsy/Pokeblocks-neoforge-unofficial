# Adding New Models to Pokeblocks Source Code

> **Audience:** mod developers editing the source tree (not end users dropping files into
> a runtime `config/` folder — that's [ADDING_MODELS.md](ADDING_MODELS.md)).
>
> **Automated path:** most of this is handled for you by the uploader tool — drop a received
> zip in and it sorts the assets and edits the override files. See
> [tools/README.md](tools/README.md). This document is the source of truth the tool is
> built against; read it if you're adding models by hand or maintaining the tool.

## File Structure Overview

All built-in assets live under the **common** module and are scanned off the classpath at
startup by `PokemonRegistry`:

```
common/src/main/resources/assets/pokeblocks/
├── geo/block/                     # Model files        (*.geo.json)
├── textures/block/                # Texture files      (*.png)
├── animations/block/              # Animation files    (*.animation.json)
├── doll_rarity.json               # Plushie rarity overrides
├── pokedoll_names.json            # Plushie display-name overrides
└── pokedoll_descriptions.json     # Plushie flavor text (tooltip and compendium)
```

The JSON files are the **default** copies bundled in the jar. At runtime they are copied to
`config/Pokeblocks/` on first launch if absent (`DollRarityOverrides.initialize`,
`PokedollNameOverrides.initialize`, `PokedollDescriptionOverrides.initialize`), merged with new
bundled entries by `ConfigSync`, and reloaded from there. Edit the source copies here so changes
ship with the mod.

## File Names

The naming scheme lives in one class, `pokemon/PlushNames.java`; the resolver, the hitbox code
and the registry scan all use it. A plushie file name is:

```
pokedoll_<id>[__<flag>_<flag>...][_<marker>]
```

- `<id>`: lowercase, single underscores for spaces (`ho_oh`, `mr_mime`, `applin_basket`). It must
  not contain a double underscore.
- Flags: after a **double underscore**, by tag name, in **alphabetical order**.
- Geo and animation names list only the flags that affect the model (`ModelFlag.affectsModel()`);
  texture names list every flag that affects the texture (`ModelFlag.affectsTexture()`).
- Marker, always last: `squeak`, `squeak_<n>` (squeak frames, textures only) or `state_<n>`
  (interactable states; parsed and skipped for now).

`PokemonRegistry` ignores (and logs) files with an unknown flag, a misplaced marker or flags out of
alphabetical order, because the resolver only ever probes the canonical name. Files with a marker
never define a variant.

Old-style names (single-underscore suffixes in any order, e.g. `pokedoll_eiscue_noice_shiny_texture.png`)
are upgraded by `PlushNames.upgradeLegacyFileName` when a server builds its custom pack. Bundled
assets must use the current scheme; `tools/migrate_plush_names.py <folder> [--apply]` renames old
files.

## File Requirements

| File | Pattern | Required? |
|------|---------|-----------|
| Base model | `geo/block/pokedoll_<id>.geo.json` | **Yes**, unless the plushie ships only variant models |
| Base texture | `textures/block/pokedoll_<id>_texture.png` | **Yes** |
| Shiny texture | `textures/block/pokedoll_<id>__shiny_texture.png` | Optional |
| Squeak texture | `textures/block/pokedoll_<id>__squeak_texture.png` (numbered: `__squeak_1`, `__squeak_2`, ...) | Optional |
| Base animation | `animations/block/pokedoll_<id>.animation.json` | Optional |
| Variant model/texture/animation | `__<flags>` (see table) | Optional |

> **Texture naming:** the scanner's regex (`^pokedoll_(.+)\.png$`) accepts a bare
> `pokedoll_<id>.png` too, but the **repo convention is the `_texture` suffix**. The parser strips
> a trailing `_texture` before reading flags, so `pokedoll_absol__shiny_texture.png` → id `absol`,
> flag `shiny`.

A **variant-only** plushie (sinistea ships only `pokedoll_sinistea__antique` and
`pokedoll_sinistea__phony`) registers without a base model; its flagless form is simply invalid.

Figurine-style models (the former figurines) are ordinary plushies. Their display case is a bone
named `box`; every plushie hides the bones in `ModSettings.PLUSH_SEALED_BONES` in all render paths
and the hitbox until a sealed trait exists.

## Model Variants & Flags

**This table mirrors `ModelFlag.java`** — `tools/doll_uploader.py` reads the enum itself, but
update this table if you change it.

| Flag | In model/animation names | In texture names | Auto rarity | Notes |
|------|--------------------------|------------------|-------------|-------|
| **gigantic** | never | never | `gigantic` | Always available for every doll; scale-only, no files needed |
| **animated** | yes | yes | — | Animated variant |
| **antique** | yes | yes | — | `antique` group (with phony) |
| **eared** | yes | yes | — | combines with spiky |
| **family** | yes | yes | — | Family group variant |
| **female** | no | yes | — | `gender` group |
| **male** | no | yes | — | `gender` group |
| **netherite** | no | yes | — | Netherite variant |
| **noice** | yes | yes | — | "No-ice" variant (e.g. Eiscue) |
| **phony** | yes | yes | — | `antique` group (with antique) |
| **posed** | yes | yes | — | Special pose variant |
| **shiny** | no | yes | `shiny` | Shiny coloring |
| **spiky** | yes | yes | — | e.g. spiky-eared Pichu |
| **zenith** | yes | yes | — | Zenith variant |

- **Auto rarity** means the variant resolves to that rarity *without* a `doll_rarity.json`
  entry. Only shiny and gigantic do this. Every other variant defaults to `common` unless
  you add an explicit entry (see Rarity below).
- Flags in the same exclusion group (`gender`: male/female; `antique`: antique/phony) never appear
  together on one variant.
- Example: `pokedoll_pichu__eared_spiky.geo.json` → id `pichu`, flags `{eared, spiky}`.
- `sortOrder` in `ModelFlag` no longer affects file names. It still orders display names and
  decides which flag is dropped first when a texture for the exact flag set is missing (shape
  flags are kept over shiny).

### Required flag combinations

If a multi-flag model like `pokedoll_snorunt__animated_family.geo.json` exists but **neither**
`pokedoll_snorunt__animated.geo.json` nor `pokedoll_snorunt__family.geo.json` exists, the
registry treats `animated + family` as a *required combination* — both flags must be applied
together. Provide the standalone single-flag models if you want them to be independently
selectable.

### Squeak textures

An optional alternate skin worn only while the doll is being squeaked (right-clicked), for the
8 ticks the squish lasts. The marker goes **after** the flags, so it belongs to one variant:

```
pokedoll_<id>__[<flags>_]squeak_texture.png        one skin, used for every squeak
pokedoll_<id>__[<flags>_]squeak_<n>_texture.png    frame n, cycled one per squeak
```

Rules (see `PokeblocksAssetResolver.pokedollSqueakTextures`):

- Numbered frames must run from `1` upwards with no gaps; the probe stops at the first miss.
  If any numbered frame exists, an unnumbered `squeak` file for the same variant is ignored.
- Matching uses the **same** subset ladder as `pokedollTexture` — most specific flag combination
  first, falling back to less specific ones. So one `pokedoll_<id>__squeak_texture.png` covers
  every variant, and `pokedoll_<id>__shiny_squeak_texture.png` overrides it for the shiny one.
  The first matching variant supplies the whole sequence; frames are never mixed across variants.
- `PokemonRegistry` deliberately **skips** squeak textures when scanning — they must not invent
  a pokemon, register a flag or mark a flag combination as having a valid texture, so they need
  no `doll_rarity.json` entry either.
- Which frame shows is driven by `PokedollBlockEntity`'s squeak counter, which is synced to
  clients (not saved) so everyone watching the doll sees the same frame.

### Animations

- Base: `pokedoll_<id>.animation.json`
- Variant: `pokedoll_<id>__<flags>.animation.json` (shape flags only)

A variant **animation** without a matching variant **model** still registers the flag — it
renders on the base geo model. Example:
```
pokedoll_calyrex.animation.json            # base
pokedoll_calyrex__animated.animation.json  # animated variant (uses base or animated geo)
```

### Example — Pikachu with shiny + posed

```
geo/block/pokedoll_pikachu.geo.json
geo/block/pokedoll_pikachu__posed.geo.json
textures/block/pokedoll_pikachu_texture.png
textures/block/pokedoll_pikachu__shiny_texture.png
textures/block/pokedoll_pikachu__posed_texture.png
textures/block/pokedoll_pikachu__posed_shiny_texture.png
textures/block/pokedoll_pikachu__squeak_1_texture.png   # optional squeak frames
textures/block/pokedoll_pikachu__squeak_2_texture.png
animations/block/pokedoll_pikachu.animation.json
animations/block/pokedoll_pikachu__posed.animation.json
```

## Rarity

`doll_rarity.json` is a JSON array of strings, each `"<id> [flag...] <rarity>"`. The flag
tokens use the **tag names** from the table above, in any order.

```json
[
  "pikachu uncommon",
  "pikachu posed rare",
  "combee male common",
  "combee female common",
  "snorunt animated family legendary"
]
```

**Rarities:** `none` (weight 5), `common` (500), `uncommon` (300), `rare` (150),
`epic` (70), `legendary` (30), `shiny` (5), `gigantic` (0). Weights live in
`rarity_weights.json` and are overridable.

**When you need an entry (verified in `DollRarity.getRarity` / `RarityScoreCalculator`):**
- A doll with **no** matching entry defaults to `common`.
- **Shiny** and **gigantic** variants auto-resolve to their own rarity — **don't** add
  entries for shiny-only or gigantic variants.
- The **base** doll and **every other** flag/combo (posed, animated, family, netherite,
  zenith, noice, spiky/eared, male/female, antique/phony, and multi-flag combos) need an explicit
  entry to get the intended rarity.

## Names & descriptions

- `pokedoll_names.json` — array of `"<id> <Display Name>"`. Without an entry the name is derived
  from the id (`mr_mime` → "Mr Mime"); add one for a proper display name (`"doncheadle DonCheadle"`).
- `pokedoll_descriptions.json` — array of `"<id> <text>"`, shown in the tooltip and the compendium.

## Special / decorative blocks (code-defined)

Blocks like `applin_basket`, `magikarp_fishbowl`, `eiscue_head_pile`, `luvdisc_cushion`, and
`pokemon_trophy` are **not** asset-scanned dolls — they are registered in
`DecorativeRegistry.java` and require Java changes to add. Their assets use bare ids
(`applin_basket.geo.json`, `applin_basket_texture.png`) with no `pokedoll_` prefix and keep their
own single-underscore flag suffixes. The uploader tool flags any such unrecognized assets for
manual handling.

## Step-by-Step (manual)

1. Drop model/texture/animation files into the matching `geo/block`, `textures/block`,
   `animations/block` directories using the naming conventions above.
2. Add rarity entries to `doll_rarity.json` (and name/description entries if wanted).
3. Rebuild / relaunch the mod.

## Reloading Changes

- **Rarity:** `/pokeblocks reload_rarity`
- **Weights:** `/pokeblocks reload_weights`
- **New models/textures:** restart (resource pack regeneration required)

## Debug Information

Startup logs report scan counts — use them to confirm new assets were picked up:
```
[Pokeblocks] built-in scan: 115 pokemon (115 new)
```
A new doll should bump the "new" count. If a doll is skipped, the log names the missing base
model or texture; ignored file names are logged with the reason.

## Troubleshooting

- **Doll not appearing:** missing base model `pokedoll_<id>.geo.json` or base texture, or a file
  name the registry ignored (check the log for "Ignoring").
- **Wrong texture when placed:** ensure the texture uses the `_texture.png` suffix and its flags
  are alphabetical and match the variant.
- **Animation not playing / crash:** invalid JSON, or filename flags don't match the model.
- **Case sensitivity:** keep everything lowercase.
