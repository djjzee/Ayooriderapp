#!/usr/bin/env python3
"""READ-ONLY local check of an AYOO_APPLY_FIX.py installation.

Does not modify PHP, Kotlin, .git, database, or live payment configuration.
No access to PayMongo, Namecheap, or credentials is attempted.
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import importlib.util
from pathlib import Path
import subprocess
import sys
import zlib


def load_installer(source: Path):
    spec = importlib.util.spec_from_file_location("ayoo_original_installer_for_readonly_check", source)
    if spec is None or spec.loader is None:
        raise RuntimeError("Cannot read existing installer")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)  # importer only: installer main() is guarded
    return module


def git_report(folder: Path, title: str) -> None:
    print("\n" + title + " Git status (read-only):")
    for label, command in [
        ("HEAD", ["git", "-C", str(folder), "log", "-1", "--format=%h %s"]),
        ("Changed/untracked", ["git", "-C", str(folder), "status", "--short", "--untracked-files=normal"]),
    ]:
        try:
            result = subprocess.run(command, capture_output=True, text=True, timeout=15, check=False)
            if result.returncode == 0:
                print("  " + label + ":")
                lines = result.stdout.strip().splitlines()
                for line in lines[:50]:
                    print("    " + line)
                if not lines:
                    print("    (none)")
                if len(lines) > 50:
                    print("    ...more entries not shown")
            else:
                print("  " + label + ": unavailable (Git returned a nonzero code)")
        except (FileNotFoundError, subprocess.TimeoutExpired):
            print("  " + label + ": Git command unavailable")


def main() -> int:
    ap = argparse.ArgumentParser(description="Verify AYOO GCash patch on local source. READ ONLY.")
    ap.add_argument("--web-root", type=Path, default=Path.home() / "ayooph.8remixes.com")
    ap.add_argument("--rider-root", type=Path, default=Path(__file__).resolve().parent)
    args = ap.parse_args()
    roots = {"web": args.web_root.resolve(), "rider": args.rider_root.resolve()}
    source = roots["rider"] / "AYOO_APPLY_FIX.py"
    print("AYOO PATCH VERIFICATION - READ ONLY")
    print("Website:", roots["web"])
    print("Rider:  ", roots["rider"])
    print("No files, Git history, server data, or funds will be changed.\n")
    if not source.is_file():
        print("STOP: AYOO_APPLY_FIX.py not found in Rider project folder.")
        return 2
    try:
        module = load_installer(source)
    except Exception as ex:
        print("STOP: Unable to load the installer:", ex)
        return 2
    statuses = []
    for repo, relative, old, new in module.OPS:
        path = roots[repo] / relative
        try:
            content = path.read_text(encoding="utf-8")
        except (OSError, UnicodeError):
            statuses.append(("MISSING_OR_UNREADABLE", repo, relative))
            continue
        # Check new first. One of the inserts deliberately preserves old text.
        if content.count(new) == 1:
            status = "PATCHED"
        elif content.count(old) == 1:
            status = "ORIGINAL"
        else:
            status = "CHANGED_OR_UNRECOGNIZED"
        statuses.append((status, repo, relative))
    extras = []
    for relative, encoded in module._EMBEDDED_FILES.items():
        path = roots["web"] / relative
        try:
            expected_hash = hashlib.sha256(zlib.decompress(base64.b64decode(encoded))).digest()
            actual_hash = hashlib.sha256(path.read_bytes()).digest()
            status = "MATCHES_PATCH" if actual_hash == expected_hash else "DIFFERENT_CONTENT"
        except FileNotFoundError:
            status = "MISSING"
        except Exception:
            status = "UNREADABLE"
        extras.append((status, relative))
    total_patched = sum(x[0] == "PATCHED" for x in statuses)
    total_original = sum(x[0] == "ORIGINAL" for x in statuses)
    total_new_match = sum(x[0] == "MATCHES_PATCH" for x in extras)
    print(f"Existing source edits: {total_patched}/{len(statuses)} match patched text")
    print(f"Still-original edits:  {total_original}/{len(statuses)}")
    print(f"New website files:    {total_new_match}/{len(extras)} match expected content")
    problems = [row for row in statuses if row[0] != "PATCHED"]
    problems += [(s, "web", p) for s, p in extras if s != "MATCHES_PATCH"]
    if problems:
        print("\nItems needing review (NO AUTO-FIX):")
        for status, repo, relative in problems[:40]:
            print(f"  {status}: {repo}/{relative}")
        if len(problems) > 40:
            print("  ...additional items omitted")
    print()
    if total_patched == len(statuses) and total_new_match == len(extras):
        print("RESULT: PATCH FILE CONTENT ALREADY PRESENT. Do NOT run --apply again.")
        result_code = 0
    elif total_original == len(statuses) and all(x[0] == "MISSING" for x in extras):
        print("RESULT: PATCH NOT INSTALLED. Stop and ask for source review before applying.")
        result_code = 1
    else:
        print("RESULT: PARTIALLY PATCHED OR CODE HAS CHANGED. Stop; do NOT force --apply.")
        result_code = 1
    print("This checks source files only, NOT Android compilation or LIVE PayMongo transfers.")
    git_report(roots["web"], "Website")
    git_report(roots["rider"], "Rider")
    print("\nSend this output for the next safe step. Do NOT push/deploy yet.")
    return result_code


if __name__ == "__main__":
    sys.exit(main())
