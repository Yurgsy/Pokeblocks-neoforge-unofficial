# Fork cleanup list

List of features I'm looking to keep, remove, or change.
All asset paths are under `common/src/main/resources/assets/pokeblocks/` unless noted.


## 1. Features to consider removing

### Compendiums (Doll and Figurine)
Commits: `273bdc5`, `0c533d2`, `904777a`
- [ ] Remove
- AI assets (Confirmed, generator now `archive/tools/gen_compendium_assets.py`):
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
Re-added for the data fixer. Upstream lists the textures as human-made.
- [x] Removed (the same Pokémon exist as plushies).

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
- [x] Archived to `archive/addons/` (see `archive/README.md`).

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
- [x] Keep tools that help adapt to future changes: `doll_uploader.py` (updated to the new naming,
      figurine handling removed) and the new `migrate_plush_names.py`. `gen_compendium_assets.py` moved
      to `archive/tools/` (it overwrites its output on every run); the bench tools are in
      `archive/dev-tools/`.

## Plan (in order)

1. **Delete things marked for deletion** (one at a time, build between each):
   - [x] Fabric 1.5.0 data fixers (`fabric/.../data/**`, 3 mixins, `pokeblocks.fabric.mixins.json`,
         `DATA_FIXER_VERSION`) and the legacy `[config_sync] auto_update` key migration.
   - [x] Forge module (`forge/`, its Gradle include, versions and maven repo).
   - [x] Move test/benchmark code out of the production jar into `archive/` (see `archive/README.md`):
         `DollWallBenchmark`, `ItemCenteringCheck`, `RenderProbe`, their Python scripts, and the
         mc-test harness (provider, `mctest-spi`, `mctests/`, `mc-test.yml`, CI workflow).
   - [x] Archive the add-on hook system (not used for the foreseeable future). Moved to
         `archive/addons/`; hook call sites removed.
   - [x] Disable the compendium (it uses AI-generated art); keep the code for later. Recipes moved
         to `archive/compendium/`; both books flagged incomplete (creative tab only with
         `show_incomplete_items`).
   - [x] Legacy `pokeblock_*` cube blocks (Bulbasaur, Charmander and Squirtle remain as plushies).
   - Keep: the config three-way merge (useful for updating a friends' server with new plushies),
     delta pack serving (for now).
2. **Fix critical bugs** (Fabric only):
   - [x] Served pack `pack_format` 26 → 34 (`CustomPackBuilder`).
   - [x] `drop_chance` parse fallback was 0.15; now the 0.33 default (`DEFAULT_LOOT_DROP_CHANCE`).
   - [x] Z-fight / swing-plan cache key: `GeoDepthBias.CACHE` and `FigurineBlockRenderer`'s plan
         cache were `WeakHashMap`s keyed on `BakedGeoModel`, a record whose equality goes through
         `GeoBone.equals` (name, parent name, cube and child counts only), so different models
         could share an entry. Now `IdentityHashMap`s, cleared on resource reload.
   - [x] Hitbox pose: checked, no change. `DollShapes.pokedollAnimPath` doesn't call
         `AnimationResolver`, but the animation profile is built from the same file names, so both
         pick the same file. Switching would make the server hitbox depend on the server's registry
         scan, which only covers the jar.
3. **Plushie core:** `id__flag_flag` file names (double underscore separates id from flags; flags
   alphabetical, `state` last); one id+traits value and serializer if simple and non-destructive;
   stop persisting the squish/squeak counters; shared appearance for the draw paths if simple.
   Trait logic stays hard-coded for now (Eiscue may become an interactable later).
   - [x] 3a. Squish tick and squeak index are no longer saved (still synced to clients); a squeak
         no longer marks the chunk for saving. Ctrl+pick already gives a clean stack (checked).
   - [x] 3b-1. Remove figurines as a concept (pulled forward from step 5); they're plushies now.
         Every base figurine already has a `pokedoll_<id>` copy. Decisions:
         - Names/descriptions files become `pokedoll_names.json` / `pokedoll_descriptions.json`.
         - `figurine_tags.json` (the `cobblemon_team` tooltip) is dropped.
         - The devoured variant becomes a plushie state asset (`pokedoll_amongsans1015__state_1`).
         - The pose code (sit/walk/strike, limb classification) is kept, to be made workable for
           figurine-like plushies later (a "figurine model type" flag, or poses as states).
         - A `figurines/` folder in a server pack is read as `dolls/`.
         - Placed figurines and figurine items disappear from existing worlds (accepted).
   - [x] 3b-2. `pokedoll_<id>__<flags>` names (`pokemon/PlushNames`), one shared name helper for the resolver, hitboxes and
         registry. Decisions:
         - `__morph` becomes `morph` (changes like this are fine until the last bugfix step).
         - Geo/animation names keep only shape flags (shiny, netherite, male, female are
           texture-only).
         - Squeak frames are a trailing marker after the flags (`__shiny_squeak_1`), like `state_#`.
         - Missing-combination fallback keeps shape flags over shiny (existing sort order).
         - `CustomPackBuilder` converts old-style names in server packs.
         - Update all docs and `tools/doll_uploader.py` (kept, to be adapted to the fork).
   - [x] 3c. One shared id+flags value (`pokemon/PlushVariant`, with the NBT read/write); item format
         unchanged; the block entity now also writes only true flags (old saves read the same); a load
         replaces the whole variant, so a stale flag can't survive a client update.
   - [x] 3d. Shared appearance (`client/model/PlushAppearance`, `PokeblocksAssetResolver.pokedollAppearance`,
         cached per variant): the block model, item model and chunk mesh take model/texture/animation
         from it. Left as is (they differ on purpose or need a decision): squeak texture (block only),
         item-vs-block render type, raw-vs-validated id in the animation controllers, jar-first hitbox
         reads in `DollShapes`.
4. **Rename to "YUP! Unlimited Plushies!"** Decisions:
   - Mod id, namespace and command: `yup` (`/yup give`, other subcommands keep their names).
   - Package and Maven group: `net.yurgsy.yup`. Version `0.x` until the move away from the original
     mod is complete (this step, core features and bug fixes); then 1.0.
   - Mod-level classes use `Yup` (`Yup`, `YupConfig`, `YupLog`, `YupFabric`, …). Plushies are
     "plush": `PlushBlock`, `PlushItem`, `PlushRegistry`, …, block/item id `yup:plush`. The mod is
     about plushes but not only (future salvaging, lucky blocks), so mod-level names stay `Yup`.
   - Asset files: `plush_<id>__<flags>` is canonical; `yup_`, `yupplush_` and `pokedoll_` are
     accepted by the server pack builder and the migration tool, which rename them to `plush_`.
   - Config folder `config/yup/`, files `plush_rarity.json`, `plush_names.json`, … Item NBT key
     `plush` (`{id:"yup:plush", plush:"applin", shiny:1b}`).
   - "pokemon" only appears in Pokémon-specific content (decorations like `applin_basket`, plush ids).
   - Clean break: no world or server has run this fork yet, so no old-id remapping.
   - Parts: 4a code (package, class, method and variable names), 4b ids and data (namespace, assets,
     NBT key, commands, config, lang, network ids), 4c metadata, docs, wiki, tools.
5. ~~Collapse figurines into plushies~~ (done in 3b-1).
6. **Config files:** consolidate the override loaders.
7. **Fix remaining and new bugs.**
8. **Fix legacy references** (stale comments etc., low priority).
9. **New features** from the backlog.

## To-do

### Follow-ups from the removals
- [x] Substitute in the loot pool (removed from the default `excluded_dolls`, 1-in-12 divisor dropped).
      New `placeholder` doll (files copied from substitute) is the fallback (`ModSettings.DEFAULT_POKEMON`),
      excluded from loot, still in the creative tab. It will get its own acquisition later.
- [x] Add the figurines as simple plushes (no box, no poses) and put them in the loot pool.
      15 `pokedoll_<id>` copies of the figurine models and textures (devoured skipped). Plushies hide
      the bones in `ModSettings.PLUSH_SEALED_BONES` (just `box` for now) in the block, item and
      chunk-mesh renderers and in the hitbox. Plushie names and flavor text come from
      `figurine_names.json` / `figurine_descriptions.json` by id (shown in the tooltip and the
      compendium); rename those files to plushie ones when figurines are removed.
- [ ] Then: analysis of the current coding patterns and code smells, before any further changes.
- [x] Drop the Fabric 1.5.0 data fixers and the legacy `pokeblock_*` cubes (see Plan step 1).

### Plushie traits (design target for the refactor)
Plushies carry traits (flags) that change how they look or behave:
- `gigantic`: from crafting; larger model.
- `shiny`: from loot; uses the `_shiny` texture when one exists.
- `animated`: from loot; only for models that have an animation.
- `throwable`: from crafting; right-click to throw.
- `sealed` (new): only for plushies with a box variant; shears remove it.
- `interactable` (new): only for plushies whose files support it; petting cycles through numbered
  `_state_#` files, one per pose.

File-name suffixes follow a strict order: alphabetical, with `state` always last. Trait handling
should follow clear, consistent design patterns. For now, `interactable`/state and `sealed`/box are
out of scope.

### Backlog
- [ ] Investigate the compendium.
- [ ] Rename to "YUP! Unlimited Plushies!" (`yup`, `net.yurgsy.yup`, plush term): see Plan step 4.
- [ ] Compatibility with the original Pokeblocks: when both are installed (mod id `pokeblocks`), YUP
      disables itself and tells the player in chat (and the log) why.
- [ ] Loot box / lucky block and scrap system: scrap plushies into rarity-matched plushie material
      (shears, stonecutter, maybe loom), combine material into higher rarities, or craft a lucky
      block that drops a random plushie.
- [ ] Artist credit lore line on every plushie, and a way to package the artist name into plushies
      from imported resource packs.
- [ ] Restore the hololive plushies from before (two separate artists).
- [ ] Head-worn plushies sit on the right shoulder or above the head instead of inside it.
- [ ] Throwable plushies use the trident wind-up (overhand charged throw).
- [ ] Script/tool that converts a user's files into a valid importable plushie resource pack.
- [ ] Rework Eiscue as an `interactable` plushie instead of special-case logic.
- [ ] Comparator signal based on a placed plushie's rotation.
- [ ] Sophisticated Backpacks compatibility: a plushie upgrade that renders the backpack as the
      selected plushie for all players.
- [x] Revise the file naming scheme to support multi-word ids (done in 3b-2: `__` separates the
      id from its flags).
- [ ] Restrict `interactable` features (state cycling) to using an item on the plushie (a stick).
- [ ] Give the mod/plushies a dedicated creative tab (non-critical). The code currently registers
      three tabs (`pokeblocks_1_regular`, `pokeblocks_2_gigantics`, `pokeblocks_3_misc`); check how
      they show up in game and what's missing.
- [x] Remove figurines as a separate item class (done in 3b-1). Still to do: the `sealed` trait
      shows the model's `box` bone (hidden otherwise); the devoured state asset
      (`amongsans1015__state_1`) becomes an `interactable` state; the pose code (sit/walk/strike,
      `archive/poses/`) gets wired to figurine-style plushies (model-type flag or states).

## 2. Other AI-written text

- [ ] `figurine_descriptions.json`: the `doncheadle` description (Likely)
- [ ] `wiki/` (all pages), `PROJECT_REVIEW.md`, `UPDATE_ASSUMPTIONS.md`,
      `GECKOLIB_TO_VANILLA_REPORT.md`, `tools/README.md`, the AI-written entries in `CHANGELOG.md`.
      These are docs only and don't ship in the jar.

