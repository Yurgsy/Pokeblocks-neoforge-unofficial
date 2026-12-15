# YUP Dev Tools

## `doll_uploader.py` — batch asset uploader

Drop in a received zip of new plushes and this tool sorts the assets into the correct
source directories under their current file names, edits `plush_rarity.json` for them, and
prepares a PR (or stages files for a manual upload).

### Input layout

The tool accepts a `.zip` **or** an already-extracted folder. The expected shape is what
artists usually send — a root containing `<dex>_<name>` subfolders of assets:

```
batch.zip
├── 0025_pikachu/
│   ├── plush_pikachu.geo.json
│   ├── plush_pikachu_texture.png
│   ├── plush_pikachu__shiny_texture.png
│   ├── plush_pikachu__posed.geo.json
│   ├── plush_pikachu__squeak_1_texture.png
│   ├── plush_pikachu__squeak_2_texture.png
│   └── plush_pikachu.animation.json
└── 0133_eevee/
    └── ...
```

Files may also be flat or nested — the tool walks recursively and classifies by filename.
Textures without the `_texture` suffix are auto-renamed to it. See
[ADDING_MODELS DEVS ONLY.md](../ADDING_MODELS%20DEVS%20ONLY.md) for the asset conventions.

### File names

Files are written as `plush_<id>[__<flags>][_<marker>]`:

- A **double underscore** separates the id from its flags. Ids may contain single underscores
  (`applin_basket`) but never a double one.
- Flags are written by tag name in **alphabetical order**.
- Geo (`.geo.json`) and animation (`.animation.json`) names carry only the **shape flags**:
  animated, antique, eared, family, noice, phony, posed, spiky, zenith. Texture names carry every
  texture flag (the shape flags plus shiny, netherite, male, female). Gigantic is never part of a
  file name.
- An optional marker comes last: `squeak`, `squeak_N` (textures only) or `state_N`. With no flags
  the marker still follows `__` (`plush_x__squeak_1_texture.png`).

Examples: `plush_snorunt__animated_family.geo.json`,
`plush_snorunt__animated_family_shiny_texture.png`, `plush_eiscue__noice_shiny_texture.png`.

Old-style names (single-underscore flag suffixes in any order, e.g.
`plush_eiscue_noice_shiny_texture.png`) are accepted and renamed on copy; the plan lists every
rename. A texture-only flag in a geo/animation name (`plush_absol_shiny.geo.json`) is left out
of the new name, with a warning.

The flag list is the one in `ModelFlag.java` (see *Maintenance*); the parsing mirrors
`PlushNames.java`.

### Usage

```bash
python tools/doll_uploader.py path/to/batch.zip            # process & prepare PR
python tools/doll_uploader.py path/to/batch.zip --dry-run  # preview only, write nothing
python tools/doll_uploader.py path/to/folder/              # extracted folder also works
python tools/doll_uploader.py --self-test                  # verify the name parser
python tools/doll_uploader.py batch.zip --pr-mode gh       # override config for this run
```

It will:
1. Classify every model/texture/animation as a plush asset (anything else is reported as
   unrecognized — e.g. decorative blocks that need Java changes). Old `*_figurine.*` files are
   reported too: figurines are plushes now, so rename them to the `plush_<id>` scheme first.
2. Validate each plush has a base model + texture (in the batch or already in the repo). When a
   set of variant files has **no flagless base** (e.g. `sinistea` ships only `__antique` and
   `__phony`), it **asks** whether to register them as one base plush with flag variants (the
   usual answer, when each variant has its own model) or to skip and handle it manually.
3. **Prompt** for the rarity of each new plush and each non-auto variant. Shiny and gigantic
   variants are skipped — they resolve automatically and need no entry.
   Squeak textures and `state_N` files are skipped too — they never form a variant of their own.
4. Print a full plan; on confirmation, copy files and append entries to `plush_rarity.json`.
5. Run the configured PR step.

### Squeak textures

`plush_<id>__[<flags>_]squeak[_<n>][_texture].png` is a **squeak texture** — the skin a plush
wears for the moment it is squeaked, with numbered files cycling one frame per squeak. The
uploader places them like any other texture and lists them under *Squeak textures* in the plan,
but it never derives a plush, a variant or a rarity entry from one: a squeak texture only re-skins
a variant that already exists.

The marker always comes **after** the flags (`plush_bellibolt__shiny_squeak_1_texture.png`).
Old-style files often have it right after the name (`plush_bellibolt_squeak_1_shiny_texture.png`);
those are accepted, the marker is moved after the flags on copy, and the plan notes the move next
to that variant's frame list.

It warns when

- the variant a squeak texture names has **no regular texture** in the batch or the repo (the
  game only shows a squeak texture for a variant it can already render),
- the numbers **skip or repeat** (they must run from `1` upwards — the game stops at the first
  gap), or
- numbered and unnumbered files are mixed for one variant (the numbered sequence wins).

### Configuration — `uploader_config.json`

Auto-created on first run:

```json
{
  "pr_mode": "manual",
  "remote": "origin",
  "base_branch": "master"
}
```

- **`pr_mode: "manual"`** — files are staged in the working tree and a drag/drop folder is
  written to `tools/output/upload-<timestamp>/` (mirrors the repo paths so you can drag it
  straight into GitHub's web uploader). The tool prints ready-to-run `git` commands and a
  GitHub *compare* URL.
- **`pr_mode: "gh"`** — uses the GitHub CLI: creates a new branch, stages and commits all
  changes locally, then **prompts for confirmation** before pushing to the remote and opening
  the PR (into `base_branch`) with `gh pr create`. If you decline, the local branch and commit
  are kept and the exact push/PR commands are printed so you can finish later. If `gh` isn't
  installed it offers to install it via `winget` and otherwise falls back to manual instructions.

CLI flags `--pr-mode` and `--branch` override the config for a single run.

### Maintenance

The flag table is **read live at startup** from `common/.../plush/ModelFlag.java`, so adding a
flag to that enum is picked up automatically — no edit to the tool needed. A flag with a model
suffix counts as a shape flag (it appears in geo/animation names). The startup line and
`--self-test` print which source was used (`ModelFlag.java` vs the baked-in fallback that kicks
in only when the tool is run outside a checkout).

The name parsing mirrors `PlushNames.parse` (current names) and
`PlushNames.legacyToCanonicalBody` (old names). **If you change that logic in Java**, update the
tool to match and run `python tools/doll_uploader.py --self-test`.

## `migrate_plush_names.py` — rename old-style plush files

Renames plush asset files from the old naming scheme to the current one
(`pokedoll_eiscue_noice_shiny_texture.png` → `plush_eiscue__noice_shiny_texture.png`). The
older prefixes `pokedoll_`, `yupplush_` and `yup_` become `plush_`. Folders are scanned
recursively; files already using the new scheme are left alone. Double underscores are stripped
from ids (`__morph` → `morph`). It mirrors `PlushNames.upgradeLegacyFileName`.

```bash
python tools/migrate_plush_names.py <folder> [<folder> ...]           # dry run: print the renames
python tools/migrate_plush_names.py <folder> [<folder> ...] --apply   # rename the files
```

It refuses to rename anything if two files would map to the same name or a target already
exists. The mod also upgrades old names in server packs on its own; this tool is for renaming the
files themselves.

## `bump_version.py` — set the release version

Sets `version=` in `gradle.properties` and turns the `## [Unreleased]` section of `CHANGELOG.md`
into the new release. See [docs/RELEASING.md](../docs/RELEASING.md) for the release steps.

```bash
python tools/bump_version.py patch|minor|major   # bump the current version
python tools/bump_version.py 0.1.0               # set an exact version
python tools/bump_version.py patch --dry-run     # print the changes, write nothing
```

## Archived tools

`doll_wall_bench.py` (chunk-mesh performance benchmark) and `item_centering_check.py` (item slot
centering check) needed Java hooks in the production jar, so they moved to `archive/dev-tools/`
together with those hooks. `gen_compendium_assets.py` (compendium book assets) is archived in
`archive/tools/`, since the compendium is disabled. See `archive/README.md` to restore them.
