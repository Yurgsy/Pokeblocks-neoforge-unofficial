# AI-generated asset replacement checklist

Every asset in this repository that was AI-generated and should be remade by a person. Tick the box
when the human-made replacement is in. Each entry links to the file that is in place now, and texture
entries show a preview.

**Confidence**

- **Confirmed**: the file is written by an AI-authored generator script.
- **Likely**: no generator, but the file was added with a feature built in an AI coding session and
  has no other source.

> **Before replacing anything:** the compendium generator rewrites its output every time it runs. It
> has been moved to [`archive/tools/gen_compendium_assets.py`](../archive/tools/gen_compendium_assets.py)
> so it isn't run by accident; once you replace its files, don't run it again.

All paths below are under `common/src/main/resources/assets/pokeblocks/` unless noted.

The compendium is disabled for now (hidden from the creative tab, recipes archived), so none of its
assets are seen in normal play. They stay in the jar so the feature can come back.

---

## 1. Textures

### Item textures

Generator: [`archive/tools/gen_compendium_assets.py`](../archive/tools/gen_compendium_assets.py). Confirmed.

- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/item/compendium_texture.png" width="32" alt=""> [`textures/item/compendium_texture.png`](../common/src/main/resources/assets/pokeblocks/textures/item/compendium_texture.png): Doll Compendium book, 16×16

### GUI textures: Compendium screens

Generator: [`archive/tools/gen_compendium_assets.py`](../archive/tools/gen_compendium_assets.py). Confirmed.

The `.png.mcmeta` files next to `panel`, `slot`, `search_field` and `chip` are only nine-slice
settings (border width). Keep them, and update the border value if the new art's border differs.

- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/compendium/book_spread.png" width="128" alt=""> [`textures/gui/compendium/book_spread.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/compendium/book_spread.png): open-book detail background, 256×180. Keep the page areas at the same x/y; the detail screen lays text out against them.
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/panel.png" width="48" alt=""> [`textures/gui/sprites/compendium/panel.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/panel.png): wood/parchment window panel, 48×48 nine-slice ([mcmeta](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/panel.png.mcmeta))
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/slot.png" width="32" alt=""> [`textures/gui/sprites/compendium/slot.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/slot.png): entry slot, 24×24 nine-slice ([mcmeta](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/slot.png.mcmeta))
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/search_field.png" width="32" alt=""> [`textures/gui/sprites/compendium/search_field.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/search_field.png): search box, 16×14 nine-slice ([mcmeta](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/search_field.png.mcmeta))
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/chip.png" width="32" alt=""> [`textures/gui/sprites/compendium/chip.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/chip.png): filter/variant chip button ([mcmeta](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/chip.png.mcmeta))
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/chip_highlighted.png" width="32" alt=""> [`textures/gui/sprites/compendium/chip_highlighted.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/chip_highlighted.png): chip, hovered ([mcmeta](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/chip_highlighted.png.mcmeta))
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/close.png" width="32" alt=""> [`textures/gui/sprites/compendium/close.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/close.png): close button
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/close_highlighted.png" width="32" alt=""> [`textures/gui/sprites/compendium/close_highlighted.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/close_highlighted.png): close button, hovered
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/page_backward.png" width="36" alt=""> [`textures/gui/sprites/compendium/page_backward.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/page_backward.png): previous-page arrow, 18×11
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/page_backward_highlighted.png" width="36" alt=""> [`textures/gui/sprites/compendium/page_backward_highlighted.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/page_backward_highlighted.png): previous-page arrow, hovered
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/page_forward.png" width="36" alt=""> [`textures/gui/sprites/compendium/page_forward.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/page_forward.png): next-page arrow, 18×11
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/page_forward_highlighted.png" width="36" alt=""> [`textures/gui/sprites/compendium/page_forward_highlighted.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/page_forward_highlighted.png): next-page arrow, hovered
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/tab.png" width="48" alt=""> [`textures/gui/sprites/compendium/tab.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/tab.png): section bookmark tab, 30×24
- [ ] <img src="../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/tab_highlighted.png" width="48" alt=""> [`textures/gui/sprites/compendium/tab_highlighted.png`](../common/src/main/resources/assets/pokeblocks/textures/gui/sprites/compendium/tab_highlighted.png): section tab, hovered

The item model [`models/item/compendium.json`](../common/src/main/resources/assets/pokeblocks/models/item/compendium.json)
is standard `item/generated` boilerplate. It needs no remake unless the texture is renamed.

---

## 2. In-game text

### Language file: [`lang/en_us.json`](../common/src/main/resources/assets/pokeblocks/lang/en_us.json)

*(Likely: all of these were written with the features they belong to.)*

- [ ] **Compendium**: book name and tooltip (`item.pokeblocks.compendium`, `tooltip.pokeblocks.compendium.doll`); screen text (`screen.pokeblocks.compendium.*`: search, paging, filters, locked/undiscovered messages, default description)
- [ ] **Incomplete-feature tooltip**: `tooltip.pokeblocks.incomplete`, `tooltip.pokeblocks.incomplete.detail`
- [ ] **JEI recipe descriptions**: `jei.pokeblocks.throwable_doll`, `jei.pokeblocks.gigantic_doll`

---

## 3. Documentation (not shipped in the jar)

These are AI-written but never reach players. Rewrite them or keep them; it's your call.

- [ ] [`wiki/Home.md`](../wiki/Home.md)
- [ ] [`wiki/Commands.md`](../wiki/Commands.md)
- [ ] [`wiki/Compendiums.md`](../wiki/Compendiums.md)
- [ ] [`wiki/Configuration.md`](../wiki/Configuration.md)
- [ ] [`wiki/Custom-Content-Packs.md`](../wiki/Custom-Content-Packs.md)
- [ ] [`wiki/Loot-and-Datapacks.md`](../wiki/Loot-and-Datapacks.md)
- [ ] [`wiki/Resource-Packs.md`](../wiki/Resource-Packs.md)
- [ ] [`PROJECT_REVIEW.md`](../PROJECT_REVIEW.md)
- [ ] [`UPDATE_ASSUMPTIONS.md`](../UPDATE_ASSUMPTIONS.md)
- [ ] [`GECKOLIB_TO_VANILLA_REPORT.md`](../GECKOLIB_TO_VANILLA_REPORT.md)
- [ ] [`tools/README.md`](../tools/README.md)
- [ ] [`CHANGELOG.md`](../CHANGELOG.md) (only the AI-written entries)

---

## Removed with their features (no action needed)

These AI assets were deleted when their features were removed from the fork:

- Figurine Compendium book texture and item model, and its lang strings
- Pokedoll Phone textures, item models, call-screen ring, buzz sound, wiki page and `tools/gen_phone_assets.py`
- Laser Pointer texture, item model and the code-drawn beam and dot
- Dig Site blockstate and stage models
- The code-drawn doll surgery minigame and its lang strings, and `tools/surgery_check.py`
- The trapped-doll death message, walking-figurine and figurine-doll strings
- The AI-written `doncheadle` figurine description (now human-written in `pokedoll_descriptions.json`)

---

## For reference: no action needed

**Edited by AI, but the original is human-made.** Only lines were removed and nothing was added, so
no remake is needed:

- [`geo/block/eiscue_head_pile_1.geo.json`](../common/src/main/resources/assets/pokeblocks/geo/block/eiscue_head_pile_1.geo.json): stray geometry was stripped from stage 1 of the Eiscue head pile.

**Human-made.** These were added through the doll uploader or in early commits, with nothing
pointing to AI:

- All plushie models, textures and animations (`geo/block/`, `textures/block/`, `animations/block/`), including the former figurines
- [`sounds/pokedoll_squeak.ogg`](../common/src/main/resources/assets/pokeblocks/sounds/pokedoll_squeak.ogg)
- `missing_decoration` (it reuses the trophy model)
