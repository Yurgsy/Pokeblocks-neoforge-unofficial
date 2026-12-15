# Archive

Code that isn't part of the mod's build. Nothing in this folder is compiled or shipped in the jar.
Each subfolder keeps the original layout so it can be moved back if it's needed again.

## `dev-tools/`

Developer test tools, removed from the production jar.

- `java/client/bench/DollWallBenchmark.java`: builds a wall of plushies in a test world and measures
  frame times with the chunk mesh on and off. Armed by `tools/doll_wall_bench.py`.
- `java/client/bench/ItemCenteringCheck.java`: renders items in slots and screenshots them to check
  centering. Armed by `tools/item_centering_check.py`.
- `java/client/compat/RenderProbe.java`: render-call counters the benchmark read.
- `tools/`: the two Python scripts that drove them.

Archived code still uses the original names (`dev.mrshawn.pokeblocks`, `Pokeblocks*`, `Pokedoll*`,
`Doll*`, `pokeblocks:` ids). Restoring any of it means applying the step-4 rename first (see
`docs/FORK_CLEANUP.md`): package `net.yurgsy.yup`, `Yup*`/`Plush*` classes, `yup:` ids.

To restore: move the Java files back under `common/src/main/java/net/yurgsy/yup/` (same
subpaths), call `DollWallBenchmark.tick(mc)` and `ItemCenteringCheck.tick(mc)` from `ClientTickMixin`,
and add the `RenderProbe` counters back to the block and item renderers (see git history).

## `mc-test/`

The mc-test server-truth harness and its CI workflow.

- `java/mctest/PokeblocksStateProvider.java` and `resources/META-INF/services/...`: the provider the
  test agent queried on a running server.
- `mctest-spi/`: the vendored provider interface (was a Gradle subproject).
- `mctests/`: the YAML test specs. `mc-test.yml`: the target matrix.
- `github-workflows/mc-test.yml`: the CI workflow. It called the upstream author's reusable workflow
  unpinned (`@main`) with write permissions; pin it to a commit before re-enabling it.

To restore: move these back to their original paths, re-add `include("mctest-spi")` to
`settings.gradle` and `compileOnly project(":mctest-spi")` to the common, fabric and neoforge builds
(see git history).

## `addons/`

The add-on hook system: a service-loaded API that let separately compiled add-ons react to doll
events, adjust loot, add tooltip lines, add compendium sections and add config sections.

- `common/java/addon/`, `common/java/client/addon/`: the API, registry and client hooks.
- `common/java/config/ConfigSection.java`: the add-on config section interface.
- `fabric/`, `neoforge/`: the loader-side add-on discovery.
- `gradle/addons.gradle`: bundled locally compiled add-ons into the build.
- `common/test/`: `LootTestAddon` and its `META-INF/services` file, used by the loot tests to exclude
  a doll. The tests now exclude it through the `excluded_dolls` config key instead.

Every hook call site was a loop over the (always empty) add-on list, so removing them changed no
behaviour. A copy of `CompendiumSection` moved to `client/screen/` because the compendium tab UI uses
it.

To restore: move the files back to their original paths, re-add
`apply from: rootProject.file("gradle/addons.gradle")` to the common, fabric and neoforge builds, and
restore the hook loops at the call sites (`PokeblocksCommon`, `PokeblocksServerLifecycle`,
`PokedollBlock`, `PokedollItem`, `PlayerJoinMixin`, `ServerTickMixin`, `PokeblocksConfig`,
`PokeblocksClient`, `CompendiumScreen` and the loader entry points; see git history).

## `poses/`

The figurine block, block entity, model and renderer, kept as the reference for bringing the
sit/walk/strike poses to figurine-style plushies later (as a model-type flag or as states). Figurines
were removed as a concept; every figurine already had a `pokedoll_<id>` plushie copy.

- `java/block/custom/FigurineBlock.java`: sneak-right-click with an empty hand cycled the pose.
- `java/block/entity/custom/FigurineBlockEntity.java`: stored `boxless`, `pose` and `rotation16`.
- `java/client/model/block/FigurineModel.java`: bone-level posing for models with real limb bones.
- `java/client/renderer/block/FigurineBlockRenderer.java`: cube-level posing for rigid one-bone
  figures, using `FigureSwingPlans`.

The pose library itself stayed in the mod and is still unit-tested: `block/FigurinePose`,
`client/model/entity/FigureSwingPlans`, `FigureCubeClassifier` and `FigureBoneNames`.

## `tools/`

- `gen_compendium_assets.py`: the AI-authored generator for the compendium book and screen art. Every
  run overwrites its output files, so it's kept out of `tools/` while that art waits to be replaced
  (see `docs/AI_ASSET_REPLACEMENT.md`). It was written to run from `tools/`; check its output paths
  before running it from here.

## `docs/`

Documents about the original Pokeblocks mod, kept for reference. They use the old names and paths
and describe features that were removed.

- `CHANGELOG-pokeblocks.md`: the original mod's changelog (2.0.0). YUP's is `CHANGELOG.md`.
- `PROJECT_REVIEW.md`, `UPDATE_ASSUMPTIONS.md`, `GECKOLIB_TO_VANILLA_REPORT.md`,
  `UPCOMING_UPDATE_TODO.md`: reviews and plans written for the original mod's 2.0.0 update.

## `compendium/`

The crafting recipes for the two compendium books, removed while the compendium is disabled (its
art is AI-generated). The items, screens and progress tracking are still in the mod. Both books are
flagged `IncompleteFeatureItem`, so they only show in the creative tab with
`[creative] show_incomplete_items = true`.

To restore: move `recipe/*.json` back to `common/src/main/resources/data/yup/recipe/`, drop
`implements IncompleteFeatureItem` and the incomplete tooltip line from `CompendiumItem` and
`FigurineCompendiumItem`.
