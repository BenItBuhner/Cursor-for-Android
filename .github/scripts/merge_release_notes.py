"""Builds a release body with curated notes between release.yml's header and the generated list.

Usage: merge_release_notes.py RELEASE_JSON NOTES_MD OUT_JSON
Writes {"id", "body", "same"} to OUT_JSON; "same" is true when the body would not change.
"""
import json
import re
import sys


def merge(body: str, notes: str) -> str:
    generated = re.search(r"^<!--\s*Release notes generated", body, re.M | re.I)
    head = body[: generated.start()] if generated else body
    tail = body[generated.start():] if generated else ""
    install = re.search(r"^\*\*Install:\*\*.*$", head, re.M)
    head = head[: install.end()] if install else ""
    parts = [p for p in (head.strip(), notes.strip(), tail.strip()) if p]
    return "\n\n".join(parts) + "\n"


def main() -> None:
    release_path, notes_path, out_path = sys.argv[1:4]
    with open(release_path, encoding="utf-8") as f:
        release = json.load(f)
    with open(notes_path, encoding="utf-8") as f:
        notes = f.read()
    body = release.get("body") or ""
    new = merge(body, notes)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump({"id": release["id"], "body": new, "same": new.strip() == body.strip()}, f)


if __name__ == "__main__":
    main()
