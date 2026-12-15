#!/usr/bin/env python3
"""Set the mod version and turn the CHANGELOG.md [Unreleased] section into that release.

Usage:
  python tools/bump_version.py patch            # 0.1.0 -> 0.1.1
  python tools/bump_version.py minor            # 0.1.0 -> 0.2.0
  python tools/bump_version.py major            # 0.1.0 -> 1.0.0
  python tools/bump_version.py 0.1.0            # an exact version (e.g. the first release)
  add --dry-run to print what would change without writing

It sets `version=` in gradle.properties (the only place the version lives; jar names and both
loaders' mod lists read it), renames `## [Unreleased]` in CHANGELOG.md to `## [X.Y.Z] - YYYY-MM-DD`,
adds a fresh empty `## [Unreleased]` above it, and prints the release notes. It refuses to run when
the [Unreleased] section is empty or the version already has a section. See docs/RELEASING.md.
"""
import datetime
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
PROPS = ROOT / "gradle.properties"
CHANGELOG = ROOT / "CHANGELOG.md"
VERSION_RE = re.compile(r"^version=(\d+)\.(\d+)\.(\d+)[ \t]*(?=\r?$)", re.MULTILINE)
UNRELEASED = "## [Unreleased]"


def read(path):
    with open(path, encoding="utf-8", newline="") as f:
        return f.read()


def write(path, text):
    with open(path, "w", encoding="utf-8", newline="") as f:
        f.write(text)


def main(argv):
    dry_run = "--dry-run" in argv
    args = [a for a in argv if not a.startswith("--")]
    if len(args) != 1:
        print(__doc__)
        return 2

    props = read(PROPS)
    match = VERSION_RE.search(props)
    if not match:
        print("gradle.properties has no 'version=X.Y.Z' line.")
        return 1
    major, minor, patch = map(int, match.groups())
    old = f"{major}.{minor}.{patch}"

    arg = args[0]
    if arg == "major":
        new = f"{major + 1}.0.0"
    elif arg == "minor":
        new = f"{major}.{minor + 1}.0"
    elif arg == "patch":
        new = f"{major}.{minor}.{patch + 1}"
    elif re.fullmatch(r"\d+\.\d+\.\d+", arg):
        new = arg
    else:
        print(f"Expected patch, minor, major or X.Y.Z, got '{arg}'.")
        return 2

    log = read(CHANGELOG)
    if UNRELEASED not in log:
        print(f"CHANGELOG.md has no '{UNRELEASED}' heading.")
        return 1
    if f"## [{new}]" in log:
        print(f"CHANGELOG.md already has a section for {new}.")
        return 1
    start = log.index(UNRELEASED) + len(UNRELEASED)
    end = log.find("\n## ", start)
    notes = log[start:end if end != -1 else len(log)].strip()
    if not notes:
        print("The [Unreleased] section is empty. Add release notes first.")
        return 1

    today = datetime.date.today().isoformat()
    nl = "\r\n" if "\r\n" in log else "\n"
    log = log.replace(UNRELEASED, f"{UNRELEASED}{nl}{nl}## [{new}] - {today}", 1)
    props = props[:match.start()] + f"version={new}" + props[match.end():]

    print(f"version: {old} -> {new}")
    print(f"CHANGELOG.md: [Unreleased] -> [{new}] - {today}")
    print("\nRelease notes:\n")
    print(notes)
    if dry_run:
        print("\nDry run: nothing written.")
        return 0
    write(PROPS, props)
    write(CHANGELOG, log)
    print(f"\nWritten. Next: build, then commit and tag v{new} (see docs/RELEASING.md).")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
