#!/usr/bin/env python3
"""
Pokeblocks plushie (doll) asset uploader.

Drop in a received zip (or an already-extracted folder) whose root holds
``<dex>_<name>`` subfolders of assets, and this tool:

  1. Sorts every model/texture/animation into the correct source directory,
     renaming it to the current file-name scheme.
  2. Edits doll_rarity.json for the new dolls/variants, prompting for anything
     that can't be auto-determined (the rarity).
  3. Either opens a GitHub PR via the `gh` CLI, or stages the files and writes
     a drag/drop output folder for a manual web upload (configurable).

This is a dev-side tool that edits the repo's *source* assets under
common/src/main/resources/assets/pokeblocks/ so the new dolls ship in a PR.

File names (mirrors PlushNames.java):  plush_<id>[__<flags>][_<marker>]
  - a double underscore separates the id from its flags (ids may contain single underscores);
  - flags are written by tag name in alphabetical order;
  - geo and animation names carry only the shape flags (those with a model suffix in
    ModelFlag.java), texture names carry every texture flag; gigantic is never in a name;
  - an optional marker (squeak, squeak_N, state_N) always comes last.
Old-style names (single-underscore flag suffixes in any order) are accepted and renamed.

Squeak textures (plush_<id>__[<flags>_]squeak[_<n>]_texture.png) are recognized too: they
replace a doll's regular texture while it is being squeaked, and numbered files cycle
one frame per squeak. They re-skin a variant that must already exist, so they never
create a doll, a variant or a rarity entry -- the tool only places and validates them.
In old-style names the _squeak marker is also accepted before the flag suffixes
(..._squeak_1_shiny.png); it is moved after the flags on copy.

See tools/README.md for usage. The flag table is read live from ModelFlag.java at
startup (so it can't drift).

When a group of variant files has no flagless base (e.g. sinistea only ships
antique + phony), the tool detects it and asks whether to register them as one
base doll with flag variants (the usual answer) or handle it manually.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from dataclasses import dataclass, field
from datetime import datetime
from pathlib import Path

# --------------------------------------------------------------------------- #
# Repo layout
# --------------------------------------------------------------------------- #
REPO_ROOT = Path(__file__).resolve().parent.parent
ASSETS = REPO_ROOT / "common" / "src" / "main" / "resources" / "assets" / "yup"
GEO_DIR = ASSETS / "geo" / "block"
TEX_DIR = ASSETS / "textures" / "block"
ANIM_DIR = ASSETS / "animations" / "block"
DOLL_RARITY_JSON = ASSETS / "doll_rarity.json"

CONFIG_PATH = Path(__file__).resolve().parent / "uploader_config.json"
OUTPUT_ROOT = Path(__file__).resolve().parent / "output"

DEFAULT_CONFIG = {
    "pr_mode": "manual",      # "manual" or "gh"
    "remote": "origin",
    "base_branch": "master",
}

RARITIES = ["none", "common", "uncommon", "rare", "epic", "legendary", "shiny", "gigantic"]


# --------------------------------------------------------------------------- #
# Model flags.
#
# The flag table below is DERIVED AT RUNTIME from the mod's own enum source
# (ModelFlag.java) so the uploader can never drift out of sync with the game.
# If that file can't be read/parsed (e.g. the tool is run outside a checkout)
# we fall back to the baked-in table, which is only a best-effort snapshot.
# `python doll_uploader.py --self-test` prints the source.
# --------------------------------------------------------------------------- #
MODELFLAG_JAVA = REPO_ROOT / "common" / "src" / "main" / "java" / "net" / "yurgsy" / "yup" / "plush" / "ModelFlag.java"


@dataclass(frozen=True)
class Flag:
    tag: str
    texture_suffix: str
    model_suffix: str
    sort_order: int
    auto_rarity: str | None      # rarity resolved automatically without an entry (dolls only)
    exclusion_group: str | None


# ModelFlag constant:  NAME("tag", "texSuffix", "modelSuffix", sortOrder, DollRarity.X, null|"group"),
_MODELFLAG_RE = re.compile(
    r'^\s*[A-Z][A-Z0-9_]*\(\s*'
    r'"([^"]*)"\s*,\s*'          # tag
    r'"([^"]*)"\s*,\s*'          # texture suffix
    r'"([^"]*)"\s*,\s*'          # model suffix
    r'(-?\d+)\s*,\s*'            # sort order
    r'DollRarity\.(\w+)\s*,\s*'  # rarity
    r'(null|"[^"]*")\s*\)',      # exclusion group
    re.MULTILINE,
)


def _excl(token: str) -> str | None:
    return None if token == "null" else token.strip('"')


def _load_model_flags(path: Path) -> list[Flag] | None:
    """Parse ModelFlag.java's enum constants (declaration order == values() order)."""
    try:
        text = path.read_text(encoding="utf-8")
    except OSError:
        return None
    flags = [
        Flag(tag, tex, mod, int(order),
             None if rarity.upper() == "NONE" else rarity.lower(), _excl(excl))
        for tag, tex, mod, order, rarity, excl in (m.groups() for m in _MODELFLAG_RE.finditer(text))
    ]
    return flags or None


# Baked-in fallbacks — a best-effort snapshot; the live source above wins when present.
_FALLBACK_FLAGS: list[Flag] = [
    Flag("gigantic", "", "", -1, "gigantic", None),
    Flag("shiny", "_shiny", "", 0, "shiny", None),
    Flag("family", "_family", "_family", 1, None, None),
    Flag("animated", "_animated", "_animated", 2, None, None),
    Flag("posed", "_posed", "_posed", 3, None, None),
    Flag("netherite", "_netherite", "", 4, None, None),
    Flag("zenith", "_zenith", "_zenith", 5, None, None),
    Flag("noice", "_noice", "_noice", 6, None, None),
    Flag("spiky", "_spiky", "_spiky", 7, None, None),
    Flag("eared", "_eared", "_eared", 8, None, None),
    Flag("male", "_male", "", 9, None, "gender"),
    Flag("female", "_female", "", 10, None, "gender"),
    Flag("phony", "_phony", "_phony", 11, None, "antique"),
    Flag("antique", "_antique", "_antique", 12, None, "antique"),
]
_loaded_model = _load_model_flags(MODELFLAG_JAVA)

FLAGS: list[Flag] = _loaded_model or _FALLBACK_FLAGS
FLAGS_SOURCE = "ModelFlag.java" if _loaded_model else "baked-in fallback"

FLAG_BY_TAG = {f.tag: f for f in FLAGS}
# Flags that appear in file names (ModelFlag.affectsModel / affectsTexture). Gigantic only
# changes the scale, so it is in neither set and never part of a file name.
SHAPE_FLAGS = frozenset(f for f in FLAGS if f.model_suffix)      # geo + animation names
TEXTURE_FLAGS = frozenset(f for f in FLAGS if f.texture_suffix)  # texture names
NAME_FLAG_BY_TAG = {f.tag: f for f in SHAPE_FLAGS | TEXTURE_FLAGS}


# --------------------------------------------------------------------------- #
# File-name scheme (mirrors PlushNames.java)
#
#   plush_<id>[__<flag>_<flag>...][_<marker>]
#
# A double underscore separates the id from its flags; flags are tag names in
# alphabetical order; a marker (squeak, squeak_N, state_N) always comes last.
# --------------------------------------------------------------------------- #
SEPARATOR = "__"
SQUEAK = "squeak"
STATE = "state"


def plush_suffix(flags: set[Flag] | frozenset[Flag], marker: str | None = None) -> str:
    """Port of PlushNames.suffix: ``"__a_b[_marker]"``, or ``""`` with no flags and no marker."""
    tokens = sorted(f.tag for f in flags) + ([marker] if marker else [])
    return SEPARATOR + "_".join(tokens) if tokens else ""


def clean_id(raw_id: str) -> str:
    """Ids must not contain a double underscore (e.g. ``__morph`` -> ``morph``)."""
    return re.sub(r"_+", "_", raw_id).strip("_")


def is_squeak_marker(marker: str | None) -> bool:
    return marker is not None and (marker == SQUEAK or marker.startswith(SQUEAK + "_"))


@dataclass
class ParsedName:
    name: str
    flags: set[Flag]
    marker: str | None
    marker_moved: bool = False   # old-style name with _squeak before the flag suffixes


def parse_body(body: str) -> ParsedName | None:
    """Port of PlushNames.parse for a current-scheme body (contains ``__``).

    ``body`` is the file name without ``plush_``, the extension and a trailing
    ``_texture``. Returns None when malformed (empty id, unknown flag, marker not last).
    """
    split = body.index(SEPARATOR)
    name = body[:split]
    if not name or name.endswith("_"):
        return None
    tokens = body[split + len(SEPARATOR):].split("_")
    flags: set[Flag] = set()
    marker = None
    for i, token in enumerate(tokens):
        if token in (SQUEAK, STATE):
            has_number = i + 1 < len(tokens) and tokens[i + 1].isdigit()
            if token == STATE and not has_number:
                return None                      # state always carries a number
            end = i + 2 if has_number else i + 1
            if end != len(tokens):
                return None                      # the marker must be last
            marker = f"{token}_{tokens[i + 1]}" if has_number else token
            break
        flag = NAME_FLAG_BY_TAG.get(token)
        if flag is None:
            return None
        flags.add(flag)
    return ParsedName(name, flags, marker)


# An old-style squeak marker. Artists routinely wrote it right after the name instead of after the
# flags (..._squeak_1_shiny_texture.png), so it is matched wherever it sits in the body. The
# lookahead keeps names that merely start with "squeak" (e.g. _squeaky) out of it, and the last
# occurrence wins so a doll actually called "squeak" still parses.
RE_LEGACY_SQUEAK_MARKER = re.compile(r"_squeak(?:_(\d+))?(?=_|$)")


def parse_legacy_body(body: str, allow_squeak: bool) -> ParsedName:
    """Old-style body (single-underscore flag suffixes in any order), like
    PlushNames.legacyToCanonicalBody / tools/migrate_plush_names.py."""
    rest, marker, moved = body, None, False
    if allow_squeak:
        squeaks = [m for m in RE_LEGACY_SQUEAK_MARKER.finditer(rest) if m.start() > 0]
        if squeaks:
            sq = squeaks[-1]
            marker = SQUEAK + (f"_{sq.group(1)}" if sq.group(1) else "")
            moved = sq.end() != len(rest)
            rest = rest[: sq.start()] + rest[sq.end():]
    flags: set[Flag] = set()
    found = True
    while found:
        found = False
        for flag in NAME_FLAG_BY_TAG.values():
            token = "_" + flag.tag
            if len(rest) > len(token) and rest.endswith(token):
                flags.add(flag)
                rest = rest[: -len(token)]
                found = True
                break
    return ParsedName(clean_id(rest), flags, marker, moved)


def parse_any_body(body: str, allow_squeak: bool) -> ParsedName | None:
    """Current-scheme body when it has an inner ``__``, else old-style."""
    if SEPARATOR in body.strip("_"):
        return parse_body(body)
    return parse_legacy_body(body, allow_squeak)


def sorted_flags(flags: set[Flag]) -> list[Flag]:
    return sorted(flags, key=lambda f: f.sort_order)


def rarity_key(name: str, flags: set[Flag]) -> str:
    """Canonical key for dedup against doll_rarity.json (name + sorted tags)."""
    parts = [name] + [f.tag for f in sorted_flags(flags)]
    return " ".join(parts)


# --------------------------------------------------------------------------- #
# Filename classification
# --------------------------------------------------------------------------- #
# Input files may use the current plush_ prefix or a legacy one (mirrors PlushNames.LEGACY_PREFIXES);
# they are always written with plush_. Longest alternative first.
_ANY_PREFIX = r"(?:yupplush_|pokedoll_|plush_|yup_)"
RE_DOLL_MODEL = re.compile(rf"^{_ANY_PREFIX}(.+)\.geo\.json$", re.IGNORECASE)
RE_DOLL_TEX = re.compile(rf"^{_ANY_PREFIX}(.+)\.png$", re.IGNORECASE)
RE_DOLL_ANIM = re.compile(rf"^{_ANY_PREFIX}(.+)\.animation\.json$", re.IGNORECASE)
RE_DEX_FOLDER = re.compile(r"^\d+[_\- ]+(.+)$")


@dataclass
class Asset:
    src: Path
    kind: str          # doll-model | doll-tex | doll-squeak-tex | doll-anim
    name: str          # base pokemon id (lowercase)
    flags: set[Flag]
    dest_name: str     # normalized destination filename (current scheme)
    dest_dir: Path
    folder_hint: str | None = None
    marker: str | None = None          # squeak / squeak_N / state_N, if any
    squeak_frame: int | None = None    # doll-squeak-tex only: numbered frame, None = unnumbered
    squeak_marker_moved: bool = False  # doll-squeak-tex only: _squeak sat before the flags in the source name
    # doll-model / doll-anim only: texture-only flags found in the source name. Geo and animation
    # names carry only shape flags, so these are left out of the destination name.
    dropped_flags: set[Flag] = field(default_factory=set)


def classify(src: Path) -> Asset | None:
    fn = src.name.lower()

    for kind, regex, ext, dest_dir in (("doll-model", RE_DOLL_MODEL, ".geo.json", GEO_DIR),
                                        ("doll-anim", RE_DOLL_ANIM, ".animation.json", ANIM_DIR)):
        m = regex.match(fn)
        if m:
            parsed = parse_any_body(m.group(1), allow_squeak=False)
            # Squeak markers are texture-only.
            if parsed is None or not parsed.name or is_squeak_marker(parsed.marker):
                return None
            flags = parsed.flags & SHAPE_FLAGS
            return Asset(src, kind, parsed.name, flags,
                         f"plush_{parsed.name}{plush_suffix(flags, parsed.marker)}{ext}", dest_dir,
                         marker=parsed.marker, dropped_flags=parsed.flags - SHAPE_FLAGS)

    m = RE_DOLL_TEX.match(fn)
    if m:
        # Normalize to the _texture.png convention.
        body = m.group(1)
        if body.endswith("_texture"):
            body = body[: -len("_texture")]
        parsed = parse_any_body(body, allow_squeak=True)
        if parsed is None or not parsed.name:
            return None
        flags = parsed.flags & TEXTURE_FLAGS
        dest = f"plush_{parsed.name}{plush_suffix(flags, parsed.marker)}_texture.png"
        if is_squeak_marker(parsed.marker):
            num = parsed.marker[len(SQUEAK) + 1:]
            return Asset(src, "doll-squeak-tex", parsed.name, flags, dest, TEX_DIR,
                         marker=parsed.marker,
                         squeak_frame=int(num) if num else None,
                         squeak_marker_moved=parsed.marker_moved)
        return Asset(src, "doll-tex", parsed.name, flags, dest, TEX_DIR, marker=parsed.marker)
    return None


# --------------------------------------------------------------------------- #
# I/O helpers
# --------------------------------------------------------------------------- #
def load_config() -> dict:
    cfg = dict(DEFAULT_CONFIG)
    if CONFIG_PATH.exists():
        try:
            cfg.update(json.loads(CONFIG_PATH.read_text()))
        except Exception as e:  # noqa: BLE001
            print(f"! Could not read {CONFIG_PATH.name}, using defaults: {e}")
    else:
        CONFIG_PATH.write_text(json.dumps(DEFAULT_CONFIG, indent=2) + "\n")
        print(f"Created default config at {CONFIG_PATH}")
    return cfg


def load_json_array(path: Path) -> list[str]:
    if not path.exists():
        return []
    return json.loads(path.read_text())


def write_json_array(path: Path, arr: list[str]) -> None:
    path.write_text(json.dumps(arr, indent=2) + "\n")


def existing_rarity_keys(arr: list[str]) -> set[str]:
    keys = set()
    for entry in arr:
        tokens = entry.split()
        if len(tokens) < 2:
            continue
        name = tokens[0].lower()
        flag_tokens = [t.lower() for t in tokens[1:-1]]
        flags = {FLAG_BY_TAG[t] for t in flag_tokens if t in FLAG_BY_TAG}
        keys.add(rarity_key(name, flags))
    return keys


def ask(prompt: str, default: str | None = None) -> str:
    if not sys.stdin.isatty():
        if default is not None:
            print(f"{prompt} [non-interactive -> {default!r}]")
            return default
        raise RuntimeError(f"Input required but stdin is not interactive: {prompt}")
    suffix = f" [{default}]" if default else ""
    resp = input(f"{prompt}{suffix}: ").strip()
    return resp or (default or "")


def ask_rarity(label: str, default: str = "common") -> str:
    while True:
        r = ask(f"  Rarity for {label} (one of: {', '.join(RARITIES)})", default).lower()
        if r in RARITIES:
            return r
        print(f"    '{r}' is not a valid rarity.")


def confirm(prompt: str, default: bool = True) -> bool:
    if not sys.stdin.isatty():
        return default
    d = "Y/n" if default else "y/N"
    resp = input(f"{prompt} [{d}]: ").strip().lower()
    if not resp:
        return default
    return resp.startswith("y")


# --------------------------------------------------------------------------- #
# Core processing
# --------------------------------------------------------------------------- #
@dataclass
class Plan:
    copies: list[tuple[Path, Path]] = field(default_factory=list)   # (src, dest)
    renames: list[tuple[str, str]] = field(default_factory=list)    # (orig, dest) names
    overwrites: list[Path] = field(default_factory=list)
    rarity_entries: list[str] = field(default_factory=list)
    unknown: list[Path] = field(default_factory=list)
    warnings: list[str] = field(default_factory=list)
    doll_names: set[str] = field(default_factory=set)
    # "<name> [flags] -> frames" lines describing the squeak textures in this batch.
    squeak_variants: list[str] = field(default_factory=list)
    # name -> sorted variant flag tags, for dolls registered without a flagless base model.
    no_base_dolls: dict[str, list[str]] = field(default_factory=dict)


def gather_files(root: Path) -> list[Path]:
    return [p for p in sorted(root.rglob("*")) if p.is_file()]


def resolve_no_base(name: str, group: list[Asset], dry_run: bool) -> str:
    """Decide how to handle a doll group that has no flagless base model.

    Returns "merge" (register as one base doll whose flag variants each use their
    own model) or "skip" (leave for manual handling). The recommendation, and the
    non-interactive/dry-run default, is "merge" when every variant has its own
    model file — the case the mod is set up for.
    """
    model_flagsets = {frozenset(a.flags) for a in group if a.kind == "doll-model" and not a.marker}
    tex_flagsets = {frozenset(a.flags) for a in group if a.kind == "doll-tex" and not a.marker}
    variant_labels = sorted(
        ", ".join(t.tag for t in sorted_flags(set(fs))) or "(flagless)" for fs in model_flagsets)

    # "Each file has its own geo" == every texture variant is backed by a model whose flags
    # are a subset of it (the model gives the geometry; extra texture-only flags like shiny
    # just re-skin it). Uses flag SETS from the actual files, so it's robust even if a flag's
    # model-suffix in the Java is out of step with its filename.
    each_has_model = bool(model_flagsets) and all(
        any(ms <= tc for ms in model_flagsets) for tc in tex_flagsets)
    orphan_tex = sorted(
        ", ".join(t.tag for t in sorted_flags(set(tc)))
        for tc in tex_flagsets if not any(ms <= tc for ms in model_flagsets))

    print(f"\n  Doll '{name}' has NO flagless base model (plush_{name}.geo.json).")
    print(f"    Variant models present: {', '.join(variant_labels) or '(none)'}")
    if orphan_tex:
        print(f"    ! Texture variants with no matching model: {'; '.join(orphan_tex)} -- verify before merging.")

    recommended = "merge" if each_has_model else "skip"
    if dry_run or not sys.stdin.isatty():
        print(f"    -> defaulting to '{recommended}'"
              + (" (register as one base doll with flag variants)." if recommended == "merge"
                 else " (skip; handle manually)."))
        return recommended

    print("    How should this be handled?")
    print(f"      [1] Register as ONE base doll '{name}' with these flag variants"
          + (" (recommended)." if recommended == "merge" else "."))
    print("      [2] Skip this doll for now (handle manually).")
    default = "1" if recommended == "merge" else "2"
    while True:
        resp = ask("    Choose [1/2]", default).strip().lower()
        if resp in ("1", "merge"):
            return "merge"
        if resp in ("2", "skip"):
            return "skip"
        print("      Enter 1 or 2.")


def repo_has_base_model(name: str) -> bool:
    return (GEO_DIR / f"plush_{name}.geo.json").exists()


def repo_has_base_texture(name: str) -> bool:
    return (TEX_DIR / f"plush_{name}_texture.png").exists() or (TEX_DIR / f"plush_{name}.png").exists()


def repo_has_texture(name: str, flags: set[Flag]) -> bool:
    """Whether the repo already ships the regular texture for this exact flag combination."""
    suffix = plush_suffix(flags)
    return ((TEX_DIR / f"plush_{name}{suffix}_texture.png").exists()
            or (TEX_DIR / f"plush_{name}{suffix}.png").exists())


def check_squeak_textures(squeaks: list[Asset], regular: list[Asset], plan: Plan) -> None:
    """Validates squeak textures and records them for the summary.

    A squeak texture re-skins a variant that must already exist (the game matches it with the same
    flag ladder as the regular texture), and numbered frames must run contiguously from 1 — the mod
    stops probing at the first gap.
    """
    by_variant: dict[tuple[str, frozenset[Flag]], list[Asset]] = {}
    for a in squeaks:
        by_variant.setdefault((a.name, frozenset(a.flags)), []).append(a)

    for (name, flagset), group in sorted(by_variant.items(), key=lambda kv: (kv[0][0], len(kv[0][1]))):
        flags = set(flagset)
        label = " ".join([name] + [f.tag for f in sorted_flags(flags)])
        frames = sorted(a.squeak_frame for a in group if a.squeak_frame is not None)
        unnumbered = [a for a in group if a.squeak_frame is None]

        if frames:
            desc = f"{len(frames)} numbered frame(s): {', '.join(str(n) for n in frames)}"
        else:
            desc = "1 unnumbered frame (used for every squeak)"
        if any(a.squeak_marker_moved for a in group):
            desc += "  [_squeak marker moved after the flags]"
        plan.squeak_variants.append(f"{label} -> {desc}")

        # The variant this re-skins has to exist, or the game falls back to a less specific
        # squeak texture (or none) and the file is dead weight.
        has_regular = (any(a.name == name and set(a.flags) == flags for a in regular)
                       or repo_has_texture(name, flags))
        if not has_regular:
            plan.warnings.append(
                f"Squeak texture for '{label}': no regular texture for that exact flag combination "
                f"in this batch or the repo — the game only shows a squeak texture for a variant it "
                f"can already render.")

        if frames and unnumbered:
            plan.warnings.append(
                f"Squeak textures for '{label}': both numbered and unnumbered files present — the "
                f"numbered sequence wins and the plain _squeak file is ignored.")
        if frames and frames != list(range(1, len(frames) + 1)):
            plan.warnings.append(
                f"Squeak frames for '{label}' are not contiguous from 1 ({frames}) — the game stops "
                f"at the first gap, so later frames will never show.")
        if len(set(frames)) != len(frames):
            plan.warnings.append(f"Squeak frames for '{label}' contain a duplicate number: {frames}.")
        if len(unnumbered) > 1:
            plan.warnings.append(f"Squeak textures for '{label}': more than one unnumbered file.")


def build_plan(src_root: Path, dry_run: bool) -> Plan:
    plan = Plan()
    assets: list[Asset] = []

    for f in gather_files(src_root):
        a = classify(f)
        if a is None:
            # Ignore obvious non-assets quietly; report the rest.
            if f.suffix.lower() in (".png", ".json") or f.name.endswith(".geo.json"):
                plan.unknown.append(f)
                if "_figurine" in f.name.lower():
                    plan.warnings.append(
                        f"{f.name}: figurines no longer exist (they are plushies now) — rename it to "
                        f"the plush_<id> scheme if it should ship as a plushie.")
            continue
        if a.dropped_flags:
            plan.warnings.append(
                f"{f.name}: texture-only flag(s) {', '.join(sorted(t.tag for t in a.dropped_flags))} "
                f"left out of the file name — geo and animation names carry only shape flags.")
        # Folder hint for cross-checking the <dex>_<name> convention.
        parent = f.parent.name
        fm = RE_DEX_FOLDER.match(parent)
        a.folder_hint = fm.group(1).lower().replace(" ", "_") if fm else None
        assets.append(a)

    # --- Group dolls -------------------------------------------------------- #
    doll_assets = assets

    doll_names = sorted({a.name for a in doll_assets})
    names_without_base: set[str] = set()
    skipped_names: set[str] = set()
    for name in doll_names:
        group = [a for a in doll_assets if a.name == name]
        models = [a for a in group if a.kind == "doll-model"]
        texes = [a for a in group if a.kind == "doll-tex"]

        has_base_model = any(not a.flags and not a.marker for a in models) or repo_has_base_model(name)
        has_base_tex = any(not a.flags and not a.marker for a in texes) or repo_has_base_texture(name)

        if not has_base_model:
            names_without_base.add(name)
            handling = resolve_no_base(name, group, dry_run)
            if handling == "skip":
                skipped_names.add(name)
                plan.warnings.append(
                    f"Doll '{name}': skipped — no flagless base model; you chose to handle it manually.")
                continue
            # merge: register as one base doll whose variants each use their own model.
            plan.no_base_dolls[name] = sorted({t.tag for a in group for t in a.flags})
            plan.warnings.append(
                f"Doll '{name}': no flagless base model — registering as a base doll whose variants "
                f"({', '.join(plan.no_base_dolls[name])}) each use their own model. Requires the mod's "
                f"PokemonRegistry to accept variant-only dolls (a doll with no plush_{name}.geo.json).")
        elif not has_base_tex:
            plan.warnings.append(
                f"Doll '{name}': no base texture (plush_{name}_texture.png) in batch or repo.")

        # Folder-name vs file-name mismatch check.
        hints = {a.folder_hint for a in group if a.folder_hint}
        for h in hints:
            if h and h != name:
                plan.warnings.append(
                    f"Folder name suggests '{h}' but files parse as '{name}' — verify the pokemon name.")

        plan.doll_names.add(name)

    # Drop skipped dolls from the placement/rarity passes entirely.
    if skipped_names:
        doll_assets = [a for a in doll_assets if a.name not in skipped_names]

    # --- Schedule file copies ---------------------------------------------- #
    scheduled: dict[Path, Path] = {}
    for a in doll_assets:
        dest = a.dest_dir / a.dest_name
        if dest in scheduled:
            plan.warnings.append(
                f"{a.src.name} and {scheduled[dest].name} both become {a.dest_name} — the later one wins.")
        scheduled[dest] = a.src
        if a.src.name != a.dest_name:
            plan.renames.append((a.src.name, a.dest_name))
        if dest.exists():
            plan.overwrites.append(dest)
        plan.copies.append((a.src, dest))

    # --- doll_rarity.json edits -------------------------------------------- #
    existing_arr = load_json_array(DOLL_RARITY_JSON)
    existing_keys = existing_rarity_keys(existing_arr)
    planned_keys: set[str] = set()

    # Variant combos that the registry would see = union of model/tex/anim flag sets.
    for name in sorted(plan.doll_names):
        combos: set[frozenset[Flag]] = set()
        for a in doll_assets:
            # Marked files (squeak textures, state_N) are alternate skins/states of a variant,
            # never a variant of their own, so they must not spawn a rarity entry.
            if a.name == name and not a.marker:
                combos.add(frozenset(a.flags))
        # A flagless base variant exists for normal dolls, but NOT for variant-only
        # dolls (e.g. sinistea) — don't invent a base rarity entry the game never sees.
        if name not in names_without_base:
            combos.add(frozenset())
        for combo in sorted(combos, key=lambda c: (len(c), sorted(f.sort_order for f in c))):
            cset = set(combo)
            # Skip auto-resolved variants (shiny / gigantic need no entry).
            if any(f.auto_rarity for f in cset):
                continue
            key = rarity_key(name, cset)
            if key in existing_keys or key in planned_keys:
                continue
            planned_keys.add(key)
            label = key  # e.g. "pikachu posed" or just "pikachu"
            if dry_run:
                plan.rarity_entries.append(f"{key} <PROMPT-RARITY>")
            else:
                r = ask_rarity(label, default="common")
                plan.rarity_entries.append(f"{key} {r}")

    # --- squeak textures ---------------------------------------------------- #
    check_squeak_textures(
        [a for a in doll_assets if a.kind == "doll-squeak-tex"],
        [a for a in doll_assets if a.kind == "doll-tex" and not a.marker],
        plan)

    return plan


# --------------------------------------------------------------------------- #
# Reporting / apply
# --------------------------------------------------------------------------- #
def print_summary(plan: Plan) -> None:
    print("\n" + "=" * 70)
    print("PLAN SUMMARY")
    print("=" * 70)

    print(f"\nDolls detected: {', '.join(sorted(plan.doll_names)) or '(none)'}")

    if plan.no_base_dolls:
        print("\nVariant-only dolls (no flagless base — registered as a base doll with flag variants):")
        for name, tags in sorted(plan.no_base_dolls.items()):
            print(f"  {name}: {', '.join(tags)}")

    if plan.squeak_variants:
        print("\nSqueak textures (shown while the doll is squeaked; numbered frames cycle one per squeak):")
        for line in plan.squeak_variants:
            print(f"  {line}")

    print(f"\nFiles to place ({len(plan.copies)}):")
    for src, dest in plan.copies:
        rel = dest.relative_to(REPO_ROOT)
        flag = "  [OVERWRITE]" if dest in plan.overwrites else ""
        print(f"  {src.name}  ->  {rel}{flag}")

    if plan.renames:
        print(f"\nNormalized filenames ({len(plan.renames)}):")
        for orig, dest in plan.renames:
            print(f"  {orig}  ->  {dest}")

    print(f"\ndoll_rarity.json additions ({len(plan.rarity_entries)}):")
    for e in plan.rarity_entries:
        print(f"  + \"{e}\"")

    if plan.unknown:
        print(f"\nUnrecognized files (NOT handled -- likely decorative blocks needing Java changes, "
              f"or stray files):")
        for u in plan.unknown:
            print(f"  ? {u.name}")

    if plan.warnings:
        print("\nWARNINGS:")
        for w in plan.warnings:
            print(f"  ! {w}")
    print()


def apply_plan(plan: Plan, mirror_dir: Path | None) -> list[Path]:
    """Copies files and edits override JSON. Returns list of changed repo paths."""
    changed: list[Path] = []

    for src, dest in plan.copies:
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dest)
        changed.append(dest)
        if mirror_dir is not None:
            mdest = mirror_dir / dest.relative_to(REPO_ROOT)
            mdest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(src, mdest)

    if plan.rarity_entries:
        arr = load_json_array(DOLL_RARITY_JSON)
        arr.extend(plan.rarity_entries)
        write_json_array(DOLL_RARITY_JSON, arr)
        changed.append(DOLL_RARITY_JSON)

    if mirror_dir is not None:
        for jp in (DOLL_RARITY_JSON,):
            if jp in changed:
                mdest = mirror_dir / jp.relative_to(REPO_ROOT)
                mdest.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(jp, mdest)

    return changed


# --------------------------------------------------------------------------- #
# Git / PR
# --------------------------------------------------------------------------- #
def run_git(args: list[str], check: bool = True) -> subprocess.CompletedProcess:
    return subprocess.run(["git", "-C", str(REPO_ROOT), *args],
                          check=check, text=True, capture_output=True)


def remote_web_url(remote: str) -> str | None:
    try:
        url = run_git(["remote", "get-url", remote]).stdout.strip()
    except subprocess.CalledProcessError:
        return None
    if url.startswith("git@"):  # git@github.com:owner/repo.git
        url = "https://" + url[4:].replace(":", "/", 1)
    if url.endswith(".git"):
        url = url[:-4]
    return url


def default_branch_name(plan: Plan) -> str:
    bits = sorted(plan.doll_names)
    stamp = datetime.now().strftime("%Y%m%d")
    slug = "-".join(bits[:3]) if bits else "assets"
    if len(bits) > 3:
        slug += f"-and-{len(bits) - 3}-more"
    return f"dolls/{stamp}-{slug}"[:60]


def args_branch_or(default: str, cfg: dict) -> str:
    """Honor a --branch override (stored in cfg) when present."""
    return cfg.get("branch") or default


def pr_body(plan: Plan) -> str:
    lines = ["Automated doll upload.", ""]
    if plan.doll_names:
        lines.append("**Dolls:** " + ", ".join(sorted(plan.doll_names)))
    lines += ["", f"Files added/updated: {len(plan.copies)}.",
              f"Rarity entries: {len(plan.rarity_entries)}."]
    return "\n".join(lines)


def do_manual(plan: Plan, changed: list[Path], mirror_dir: Path, cfg: dict) -> None:
    base = cfg["base_branch"]
    web = remote_web_url(cfg["remote"])
    branch = args_branch_or(default_branch_name(plan), cfg)
    print("\n" + "=" * 70)
    print("MANUAL MODE -- files staged in the working tree")
    print("=" * 70)
    print(f"\nChanged paths ({len(changed)}):")
    for c in changed:
        print(f"  {c.relative_to(REPO_ROOT)}")
    print(f"\nDrag/drop upload folder (mirrors repo paths for GitHub web upload):\n  {mirror_dir}")
    add_args = " ".join(f'"{c.relative_to(REPO_ROOT)}"' for c in changed)
    print("\nTo commit & push manually (stages only the files above):")
    print(f"  git checkout -b {branch}")
    print(f"  git add -- {add_args}")
    print(f'  git commit -m "Add dolls: {", ".join(sorted(plan.doll_names)) or "assets"}"')
    print(f"  git push -u {cfg['remote']} {branch}")
    if web:
        print(f"\nThen open a PR:\n  {web}/compare/{base}...{branch}?expand=1")


def find_gh() -> str | None:
    """Locate the gh executable.

    ``shutil.which`` only checks the current process PATH, which on Windows often
    misses a freshly-installed GitHub CLI (the installer updates PATH but the running
    shell doesn't see it). So also probe the well-known install locations and return
    the full path to invoke directly.
    """
    exe = shutil.which("gh")
    if exe:
        return exe

    candidates: list[Path] = []
    for env in ("ProgramFiles", "ProgramFiles(x86)", "ProgramW6432"):
        base = os.environ.get(env)
        if base:
            candidates.append(Path(base) / "GitHub CLI" / "gh.exe")
    local = os.environ.get("LOCALAPPDATA")
    if local:
        candidates.append(Path(local) / "Microsoft" / "WinGet" / "Links" / "gh.exe")
        candidates.append(Path(local) / "Programs" / "GitHub CLI" / "gh.exe")
    for c in candidates:
        if c.exists():
            return str(c)
    return None


def do_gh(plan: Plan, changed: list[Path], cfg: dict) -> None:
    gh = find_gh()
    if gh is None:
        print("\n`gh` (GitHub CLI) was not found on PATH or in the usual install locations.")
        if confirm("Install it now via winget?", default=False):
            subprocess.run(["winget", "install", "--id", "GitHub.cli", "-e",
                            "--accept-source-agreements", "--accept-package-agreements"], check=False)
            gh = find_gh()
        if gh is None:
            print("gh still unavailable. If you just installed it, open a NEW terminal so PATH "
                  "refreshes and re-run, or set pr_mode to manual. Falling back to manual instructions.")
            do_manual(plan, changed, OUTPUT_ROOT, cfg)
            return
    print(f"Using gh: {gh}")

    branch = args_branch_or(default_branch_name(plan), cfg)
    base = cfg["base_branch"]
    remote = cfg["remote"]
    title = "Add dolls: " + (", ".join(sorted(plan.doll_names)) or "assets")

    # 1. Create the branch and stage + commit ONLY the paths we placed/edited.
    #    (Never `git add -A` — that would sweep in unrelated working-tree changes,
    #    the tool itself, caches, etc.)
    run_git(["checkout", "-b", branch])
    rel_paths = [str(p.relative_to(REPO_ROOT)) for p in changed]
    run_git(["add", "--", *rel_paths])
    run_git(["commit", "-m", title])
    print(f"\nBranch '{branch}' created and {len(rel_paths)} path(s) committed locally.")

    # 2. Confirm before pushing and opening the PR.
    if not confirm(f"Push '{branch}' to '{remote}' and open a PR into '{base}'?", default=True):
        print("\nPR not opened. The branch and commit are kept locally. To finish later:")
        print(f"  git push -u {remote} {branch}")
        print(f"  gh pr create --base {base} --head {branch} --title \"{title}\"")
        return

    # 3. Push and open the PR automatically.
    run_git(["push", "-u", remote, branch])
    subprocess.run([gh, "pr", "create", "--base", base, "--head", branch,
                    "--title", title, "--body", pr_body(plan)],
                   cwd=str(REPO_ROOT), check=False)


# --------------------------------------------------------------------------- #
# Self-test
# --------------------------------------------------------------------------- #
def self_test() -> int:
    print(f"Flag source: {len(FLAGS)} model ({FLAGS_SOURCE})")

    # (source file name, expected id, expected flag tags, expected destination name)
    cases = [
        # Old-style names: flags in any order are re-sorted alphabetically after "__".
        ("plush_pichu_spiky_eared.png", "pichu", {"spiky", "eared"}, "plush_pichu__eared_spiky_texture.png"),
        ("plush_absol_shiny_texture.png", "absol", {"shiny"}, "plush_absol__shiny_texture.png"),
        ("plush_gholdengo_netherite.png", "gholdengo", {"netherite"}, "plush_gholdengo__netherite_texture.png"),
        ("plush_calyrex_animated.animation.json", "calyrex", {"animated"}, "plush_calyrex__animated.animation.json"),
        ("plush_combee_female.png", "combee", {"female"}, "plush_combee__female_texture.png"),
        ("plush_snorunt_family_animated.geo.json", "snorunt", {"family", "animated"},
         "plush_snorunt__animated_family.geo.json"),
        ("plush_eevee_texture.png", "eevee", set(), "plush_eevee_texture.png"),
        ("plush_marshadow_zenith.geo.json", "marshadow", {"zenith"}, "plush_marshadow__zenith.geo.json"),
        ("plush_eiscue_noice_shiny_texture.png", "eiscue", {"noice", "shiny"},
         "plush_eiscue__noice_shiny_texture.png"),
        # Variant-only doll: the antique/phony suffixes must strip to the base 'sinistea'.
        ("plush_sinistea_antique.geo.json", "sinistea", {"antique"}, "plush_sinistea__antique.geo.json"),
        ("plush_sinistea_phony_shiny_texture.png", "sinistea", {"phony", "shiny"},
         "plush_sinistea__phony_shiny_texture.png"),
        # Ids may contain single underscores, never a double one.
        ("plush_applin_basket.geo.json", "applin_basket", set(), "plush_applin_basket.geo.json"),
        ("plush___morph.geo.json", "morph", set(), "plush_morph.geo.json"),
        # Current-scheme names are kept as they are.
        ("plush_snorunt__animated_family_shiny_texture.png", "snorunt", {"animated", "family", "shiny"},
         "plush_snorunt__animated_family_shiny_texture.png"),
        ("plush_applin_basket__shiny.png", "applin_basket", {"shiny"},
         "plush_applin_basket__shiny_texture.png"),
        # Legacy prefixes are accepted and written as plush_.
        ("pokedoll_absol_shiny_texture.png", "absol", {"shiny"}, "plush_absol__shiny_texture.png"),
        ("yupplush_absol__shiny_texture.png", "absol", {"shiny"}, "plush_absol__shiny_texture.png"),
        ("yup_absol.geo.json", "absol", set(), "plush_absol.geo.json"),
    ]
    ok = True
    for fn, exp_name, exp_tags, exp_dest in cases:
        a = classify(Path(fn))
        name = a.name if a else None
        tags = {f.tag for f in a.flags} if a else set()
        dest = a.dest_name if a else None
        status = "ok " if (name == exp_name and tags == exp_tags and dest == exp_dest) else "FAIL"
        if status == "FAIL":
            ok = False
        print(f"  [{status}] {fn} -> {dest} name={name!r} flags={sorted(tags)} "
              f"(expected {exp_dest} {exp_name!r} {sorted(exp_tags)})")

    # Flag table was sourced (from the mod when in a checkout, else the fallback).
    assert "antique" in FLAG_BY_TAG and "phony" in FLAG_BY_TAG, "antique/phony must be known model flags"
    assert {f.tag for f in SHAPE_FLAGS} == {"animated", "antique", "eared", "family", "noice", "phony",
                                           "posed", "spiky", "zenith"}, "shape flags"
    assert "gigantic" not in {f.tag for f in TEXTURE_FLAGS | SHAPE_FLAGS}, "gigantic is never in a file name"

    # Classification smoke checks.
    tex = classify(Path("plush_pikachu_shiny.png"))
    assert tex and tex.dest_name == "plush_pikachu__shiny_texture.png", "texture normalization"
    # Squeak textures: the marker comes after the flags and must not become part of the name.
    sq = classify(Path("plush_pikachu_squeak.png"))
    assert (sq and sq.kind == "doll-squeak-tex" and sq.name == "pikachu" and not sq.flags
            and sq.squeak_frame is None
            and sq.dest_name == "plush_pikachu__squeak_texture.png"), "squeak texture classify"
    sq_n = classify(Path("plush_pikachu_shiny_squeak_2_texture.png"))
    assert (sq_n and sq_n.kind == "doll-squeak-tex" and sq_n.name == "pikachu"
            and {f.tag for f in sq_n.flags} == {"shiny"} and sq_n.squeak_frame == 2
            and not sq_n.squeak_marker_moved
            and sq_n.dest_name == "plush_pikachu__shiny_squeak_2_texture.png"), "numbered squeak classify"
    # In old-style names the marker is also accepted before the flags and moved after them.
    sq_pre = classify(Path("plush_bellibolt_squeak_1_shiny_texture.png"))
    assert (sq_pre and sq_pre.kind == "doll-squeak-tex" and sq_pre.name == "bellibolt"
            and {f.tag for f in sq_pre.flags} == {"shiny"} and sq_pre.squeak_frame == 1
            and sq_pre.squeak_marker_moved
            and sq_pre.dest_name == "plush_bellibolt__shiny_squeak_1_texture.png"), "pre-flag squeak classify"
    sq_pre_u = classify(Path("plush_snorunt_squeak_shiny_family_animated.png"))
    assert (sq_pre_u and sq_pre_u.kind == "doll-squeak-tex" and sq_pre_u.name == "snorunt"
            and {f.tag for f in sq_pre_u.flags} == {"shiny", "family", "animated"}
            and sq_pre_u.squeak_frame is None
            and sq_pre_u.dest_name == "plush_snorunt__animated_family_shiny_squeak_texture.png"), \
        "pre-flag unnumbered squeak classify"
    assert not classify(Path("plush_pikachu__shiny_squeak_2_texture.png")).squeak_marker_moved, \
        "current-scheme squeak name must not be reported as moved"
    # A doll whose own name ends in 'squeak' is still a plain texture, and one actually called
    # 'squeak' can still ship a squeak texture (the last marker wins).
    plain = classify(Path("plush_squeak_texture.png"))
    assert plain and plain.kind == "doll-tex" and plain.name == "squeak", "squeak-named doll classify"
    sq_self = classify(Path("plush_squeak_squeak_1_texture.png"))
    assert (sq_self and sq_self.kind == "doll-squeak-tex" and sq_self.name == "squeak"
            and sq_self.squeak_frame == 1), "squeak-named doll squeak classify"
    squeaky = classify(Path("plush_squeaky_texture.png"))
    assert squeaky and squeaky.kind == "doll-tex" and squeaky.name == "squeaky", "'squeaky' is not a marker"
    # Current-scheme squeak with no flags: the marker still follows the double underscore.
    sq_bare = classify(Path("plush_x__squeak_1_texture.png"))
    assert (sq_bare and sq_bare.kind == "doll-squeak-tex" and sq_bare.name == "x" and not sq_bare.flags
            and sq_bare.squeak_frame == 1
            and sq_bare.dest_name == "plush_x__squeak_1_texture.png"), "flagless current-scheme squeak"
    # Geo/animation names carry only shape flags; texture-only flags are dropped (and reported).
    geo = classify(Path("plush_absol_shiny.geo.json"))
    assert (geo and geo.dest_name == "plush_absol.geo.json" and not geo.flags
            and {f.tag for f in geo.dropped_flags} == {"shiny"}), "texture-only flag dropped from geo name"
    # A state marker comes last and is kept; squeak markers are texture-only.
    st = classify(Path("plush_amongsans1015__state_1.geo.json"))
    assert st and st.kind == "doll-model" and st.marker == "state_1" \
        and st.dest_name == "plush_amongsans1015__state_1.geo.json", "state marker classify"
    assert classify(Path("plush_x__squeak.geo.json")) is None, "squeak marker on a model is rejected"
    # Malformed current-scheme names, and old figurine files, are not classified.
    assert classify(Path("plush_x__bogus.geo.json")) is None, "unknown flag rejected"
    assert classify(Path("plush_x__squeak_1_shiny_texture.png")) is None, "marker must be last"
    assert classify(Path("doncheadle_figurine.geo.json")) is None, "figurine files are not classified"
    print("  [ok ] classification smoke checks")
    print("\nSELF-TEST PASSED" if ok else "\nSELF-TEST FAILED")
    return 0 if ok else 1


# --------------------------------------------------------------------------- #
# Main
# --------------------------------------------------------------------------- #
def main() -> int:
    # The Windows console defaults to cp1252, which mangles the em-dashes/arrows in our
    # output. Best-effort switch to UTF-8; harmless if the stream doesn't support it.
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8")  # type: ignore[attr-defined]
        except Exception:  # noqa: BLE001
            pass

    ap = argparse.ArgumentParser(description="Pokeblocks plushie (doll) asset uploader.")
    ap.add_argument("source", nargs="?", help="Path to the received .zip or an extracted folder.")
    ap.add_argument("--pr-mode", choices=["manual", "gh"], help="Override config pr_mode.")
    ap.add_argument("--branch", help="Branch name to use (gh mode / suggested in manual mode).")
    ap.add_argument("--dry-run", action="store_true", help="Show the plan without writing anything.")
    ap.add_argument("--self-test", action="store_true", help="Run the flag-parser self-test and exit.")
    args = ap.parse_args()

    if args.self_test:
        return self_test()
    if not args.source:
        ap.error("a source zip/folder is required (or use --self-test)")

    if not ASSETS.exists():
        print(f"ERROR: assets dir not found at {ASSETS} — run this from within the repo.")
        return 2

    print(f"Flags: {len(FLAGS)} model ({FLAGS_SOURCE}).")
    if FLAGS_SOURCE.startswith("baked-in"):
        print(f"  ! Could not read {MODELFLAG_JAVA.name}; using the baked-in snapshot, which may be stale.")

    cfg = load_config()
    if args.pr_mode:
        cfg["pr_mode"] = args.pr_mode
    if args.branch:
        cfg["branch"] = args.branch

    source = Path(args.source).expanduser().resolve()
    if not source.exists():
        print(f"ERROR: source not found: {source}")
        return 2

    tmp: tempfile.TemporaryDirectory | None = None
    if source.is_file() and source.suffix.lower() == ".zip":
        tmp = tempfile.TemporaryDirectory(prefix="doll_upload_")
        with zipfile.ZipFile(source) as zf:
            zf.extractall(tmp.name)
        src_root = Path(tmp.name)
        print(f"Extracted {source.name} -> {src_root}")
    elif source.is_dir():
        src_root = source
    else:
        print(f"ERROR: source must be a .zip or a folder: {source}")
        return 2

    try:
        plan = build_plan(src_root, dry_run=args.dry_run)
        print_summary(plan)

        if args.dry_run:
            print("(dry run -- nothing written)")
            return 0

        if not plan.copies and not plan.rarity_entries:
            print("Nothing to do.")
            return 0

        if not confirm("Apply this plan?", default=True):
            print("Aborted.")
            return 1

        mirror_dir = OUTPUT_ROOT / f"upload-{datetime.now().strftime('%Y%m%d-%H%M%S')}"
        use_mirror = cfg["pr_mode"] == "manual"
        changed = apply_plan(plan, mirror_dir if use_mirror else None)
        print(f"\nApplied: {len(changed)} path(s) changed.")

        if cfg["pr_mode"] == "gh":
            do_gh(plan, changed, cfg)
        else:
            do_manual(plan, changed, mirror_dir, cfg)
        return 0
    finally:
        if tmp is not None:
            tmp.cleanup()


if __name__ == "__main__":
    sys.exit(main())
