# Fork cleanup list

List of features I'm looking to keep, remove, or change.
All asset paths are under `common/src/main/resources/assets/pokeblocks/` unless noted.


## 1. Features to consider removing

### Compendiums (Doll and Figurine)
Commits: `273bdc5`, `0c533d2`, `904777a`
- [ ] Remove
- AI assets (Confirmed, generator `tools/gen_compendium_assets.py`):
  - [ ] `textures/item/compendium_texture.png`
  - [ ] `textures/item/figurine_compendium_texture.png`
  - [ ] `textures/gui/compendium/book_spread.png`
  - [ ] `textures/gui/sprites/compendium/`: `panel`, `slot`, `search_field`, `chip`,
        `chip_highlighted`, `close`, `close_highlighted`, `page_backward`,
        `page_backward_highlighted`, `page_forward`, `page_forward_highlighted`, `tab`,
        `tab_highlighted` (`.png`, and the `.png.mcmeta` nine-slice files where present)
  - [ ] Lang strings: Figurine Compendium name, book tooltips, screen text (`lang/en_us.json`)

### Pokedoll Phone and Dig Sites
Commit: `e0ec4df`
- [x] Remove
- AI assets:
  - [x] `textures/item/pokedoll_phone.png`, `textures/item/pokedoll_phone_on.png` (Confirmed, `tools/gen_phone_assets.py`)
  - [x] `textures/gui/phone/portrait_ring.png` (Confirmed, `tools/gen_phone_assets.py`)
  - [x] `sounds/phone_buzz.ogg` (Confirmed, synthesized by `tools/gen_phone_assets.py`)
  - [x] `blockstates/dig_site.json` and `models/block/dig_site_stage0.json` to `dig_site_stage3.json` (Likely; vanilla textures)
  - [x] Lang strings: phone and dig site names, tooltips, call screen, chat messages, buzz subtitle

### Throwable dolls
Commit: `e0ec4df`
- [ ] Remove or keep the feature

### Laser pointer (marked "Incomplete Feature" in its own tooltip)
Commit: `3a4e3e9`
- [x] Remove. Dolls no longer turn toward the dot. The `[creative] show_incomplete_items` setting
      and `IncompleteFeatureItem` are kept for future unfinished items (none use them right now).
- AI assets:
  - [x] `textures/item/laser_pointer_texture.png` (Likely)
  - [x] `common/src/main/java/dev/mrshawn/pokeblocks/client/renderer/entity/LaserDotRenderer.java`: beam and dot drawn in code (Likely)
  - [x] Lang strings: laser pointer name. The "Incomplete Feature" tooltip strings are kept.

### Doll surgery and trapped dolls
Commits: `51512b7` (surgery), `1df0fda` (other mods' explosives), `adf2214` (server crash fix)
- [x] Remove. Also removed: the trapped-doll recipe, damage type, `trap_explosives` tag, the
      `[trapped]` config section, the `igniteBlock` platform hook, and 8 mixins.
- AI assets:
  - [x] `common/src/main/java/dev/mrshawn/pokeblocks/client/screen/DollSurgeryScreen.java`: whole minigame drawn with `fill()` calls (Likely)
  - [x] Lang strings: 22 surgery strings, trapped-doll death message

### Figurine companions (shear a figurine to bring it to life, tame it, figurine doll)
Commit: `e0ec4df` or nearby.
- [x] Remove. Also removed: memorial dolls, `/pokeblocks figurinespawn`, the `[figurine]` config
      section, and the shears/honeycomb interactions on boxed figurines. The bone-name helpers the
      boxless pose renderer still needs moved to `client/model/entity/FigureBoneNames.java`.
- AI assets:
  - [x] Lang strings: walking figurine entity name
  - [ ] Lang strings: figurine-doll tooltips (kept while boxless figurine dolls still exist; see the to-do below)

### Doll popping and waxing
Commits: `e8a5240`, `95390d9`, `b291998`
- [x] Remove. Right-clicking a doll now only squeaks it. Removed the rapid-click counter, the wax
      state and particles, the wool/string/substitute pop drops, the `[eastereggs]` config section
      and `WoolColorMatcher`. `ColorFactory` keeps only the average-colour sampler used by the
      break/sprint particles.

### Items: Poke Coin, Poke Egg, Nickel, Dime, Raid Pass, Raid Voucher, Radiant Voucher, Summer Raid Soul, Summer Token
Commit: `8c2011b`. Upstream lists these textures as human-made.
- [x] Remove. They had no behaviour; they only existed as data-fixer targets for 1.5.0 worlds.

### Legacy `pokeblock_*` cube blocks
Re-added for the data fixer. Upstream lists the textures as human-made. Upstream's next commit
`bcd7b79` (not on this branch) splits their textures into one file per face.
- [ ] Remove or keep

### Custom crafting recipes (3 crafting groups)
Commit: `376c08a`
- [ ] Remove or keep

### Doll interactions system (e.g. shearable Eiscue)
Commit: `b92bae7`
- [ ] Remove or keep

### Loot groups, loot API, loot injection on all loaders
Commits: `ca46e3c`, `e1ca13b`, `03252e7`, `3b58eab`
- [ ] Remove or keep. `ca46e3c` replaced the NeoForge-only `PokemonLootModifier` from this fork.

### Chunk-mesh doll rendering and z-fight depth bias
Commits: `b47f10e`, `3dacfce`, `414fa38`. Toggle: `chunk_mesh_dolls` in `config/Pokeblocks/client.properties`.
- [ ] Remove or keep

### Custom hitboxes from the model
Commit: `679f009`
- [ ] Remove or keep

### Resource pack changes (handshake for missing built-in dolls, URL hosting, security)
Commits: `92c80cb`, `b771512`, `fb471bf`
- [ ] Remove or keep

### Config auto-updater and JSON config sync
Commits: `c2f8d3b`, `48d2f12`, `291b092`
- [ ] Remove or keep

### Integrations: JEI, Curios (NeoForge), Trinkets (Fabric)
Commits: `6caf215` (JEI), `fb471bf` (Curios and Trinkets)
- [ ] Remove or keep
- AI assets:
  - [ ] Lang strings: JEI recipe descriptions

### Add-on hooks (doll events, loot, tooltips, compendium sections; locally compiled add-ons)
Commits: `3657290`, `3c1707c`. Adds `gradle/addons.gradle`.
- [ ] Remove or keep

### Test harness and CI (mc-test)
Commits: `790278d`, `56398aa`, `f5844b4`, `718c2c8`, `4eac8c1`, `0e29d5d`, `3f57b77`.
Adds `mctest-spi/`, `mctests/`, `mc-test.yml`, and an `include` in `settings.gradle`.
- [ ] Remove or keep

### Discord build notifications
Posted the top `CHANGELOG.md` section and the jars to Discord on every push (`discord-build` GitHub Action).
- [x] Remove. Deleted `.github/workflows/discord-build.yml`.

### Tools (AI-authored, `tools/`)
`doll_uploader.py`, `doll_wall_bench.py`, `gen_compendium_assets.py`, ~~`gen_phone_assets.py`~~,
`item_centering_check.py`, ~~`surgery_check.py`~~, `uploader_config.json`.
- [x] `gen_phone_assets.py` and `surgery_check.py` removed with their features.
- [ ] Remove the remaining generators once their assets are replaced or removed. Each run overwrites its output files.

## To-do (follow-ups from the removals)

- [ ] Boxless figurine dolls can no longer be obtained (the walking figurine was their only source).
      Plan: convert them into pokedolls and add them to the loot pool. Later: make boxed figurines
      shearable (like Eiscue) to remove the box.
- [ ] Substitute dolls can no longer be obtained (popping was their only source). Plan: add
      substitute to the loot pool, and add a `placeholder` doll that uses the substitute model for now
      and takes over the substitute's fallback roles (`ModSettings.DEFAULT_POKEMON`, etc.).
- [ ] Possible later: drop the Fabric 1.5.0 data fixers and the legacy `pokeblock_*` cubes, since this
      fork doesn't need to load upstream worlds.

## 2. Other AI-written text

- [ ] `figurine_descriptions.json`: the `doncheadle` description (Likely)
- [ ] `wiki/` (all pages), `PROJECT_REVIEW.md`, `UPDATE_ASSUMPTIONS.md`,
      `GECKOLIB_TO_VANILLA_REPORT.md`, `tools/README.md`, the AI-written entries in `CHANGELOG.md`.
      These are docs only and don't ship in the jar.

