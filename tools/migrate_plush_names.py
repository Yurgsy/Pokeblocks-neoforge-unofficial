#!/usr/bin/env python3
"""Rename plushie asset files from old naming schemes to the current one.

Old:  pokedoll_<id>_<flag>_<flag>[_squeak[_N]][_texture].png   (flags in any order)
New:  plush_<id>__<flag>_<flag>[_squeak[_N]][_texture].png      (double underscore, flags alphabetical)

The prefixes pokedoll_ (original mod), yupplush_ and yup_ are renamed to plush_. The id must not
contain a double underscore, so leading/trailing underscores are stripped and runs of underscores
collapsed (e.g. "__morph" -> "morph"). Mirrors PlushNames.upgradeLegacyFileName in the mod.

Usage:
  python tools/migrate_plush_names.py <folder> [<folder> ...]           # dry run: print the renames
  python tools/migrate_plush_names.py <folder> [<folder> ...] --apply   # rename the files

Folders are scanned recursively. Files that already use the new scheme are left alone. The mod also
upgrades old names in server packs on its own; this tool is for renaming the files themselves.
"""
import os
import re
import sys

FLAGS = ["shiny", "family", "animated", "posed", "netherite", "zenith", "noice", "spiky", "eared",
         "male", "female", "phony", "antique"]
EXTENSIONS = [".geo.json", ".animation.json", "_texture.png", ".png"]
PREFIX = "plush_"
# Longest first, so "yupplush_" isn't read as "yup_" + "plush_...". Matches PlushNames.LEGACY_PREFIXES.
LEGACY_PREFIXES = ["yupplush_", "pokedoll_", "yup_"]
SQUEAK = re.compile(r"_(squeak(?:_\d+)?)$")


def clean_id(raw_id):
    return re.sub(r"_+", "_", raw_id).strip("_")


def new_body(body):
    """The current-scheme body for an old-scheme body, or None if it is already current."""
    if "__" in body.strip("_"):
        return None
    rest, marker = body, None
    match = SQUEAK.search(rest)
    if match and match.start() > 0:
        marker, rest = match.group(1), rest[:match.start()]
    flags = set()
    found = True
    while found:
        found = False
        for flag in FLAGS:
            token = "_" + flag
            if len(rest) > len(token) and rest.endswith(token):
                flags.add(flag)
                rest = rest[:-len(token)]
                found = True
                break
    tokens = sorted(flags) + ([marker] if marker else [])
    return clean_id(rest) + ("__" + "_".join(tokens) if tokens else "")


def strip_prefix(file_name):
    for prefix in [PREFIX] + LEGACY_PREFIXES:
        if file_name.startswith(prefix):
            return file_name[len(prefix):]
    return None


def new_name(file_name):
    rest = strip_prefix(file_name)
    if rest is None:
        return None
    for ext in EXTENSIONS:
        if rest.endswith(ext):
            old_body = rest[:-len(ext)]
            body = new_body(old_body)
            if body is None:
                body = old_body
            renamed = PREFIX + body + ext
            return renamed if renamed != file_name else None
    return None


def main(argv):
    apply = "--apply" in argv
    folders = [a for a in argv if a != "--apply"]
    if not folders:
        print(__doc__)
        return 2

    renames = []
    for folder in folders:
        for root, _dirs, files in os.walk(folder):
            for name in sorted(files):
                target = new_name(name)
                if target:
                    renames.append((os.path.join(root, name), os.path.join(root, target)))

    targets = {}
    problems = 0
    for src, dst in renames:
        if dst in targets:
            print(f"CLASH: {src} and {targets[dst]} both map to {dst}")
            problems += 1
        elif os.path.exists(dst):
            print(f"EXISTS: {dst} already exists (from {src})")
            problems += 1
        targets[dst] = src

    for src, dst in renames:
        print(f"{src}  ->  {os.path.basename(dst)}")
    print(f"{len(renames)} file(s) to rename, {problems} problem(s).")

    if problems:
        print("Nothing renamed: fix the problems above first.")
        return 1
    if not apply:
        print("Dry run. Re-run with --apply to rename.")
        return 0
    for src, dst in renames:
        os.rename(src, dst)
    print("Renamed.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
