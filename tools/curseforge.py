"""Uploads a built jar to CurseForge. Used by the release workflow, needs nothing but Python.

    CURSEFORGE_TOKEN=... python tools/curseforge.py build/libs/the-era-below-1.4.0.jar 1.4.0 notes.md [Fabric|NeoForge|Forge]

Add --dry-run to see what would be sent. The token is made on the API Tokens page of the CurseForge account and must never be committed.
"""
import json
import os
import sys
import urllib.error
import urllib.request
import uuid

PROJECT = 1901078
API = "https://minecraft.curseforge.com/api"
AGENT = "the-era-below-release"
# {kind of version: names}. The same name can exist for several kinds, plugins for example have a 1.21.1 of their own.
WANTED = {"minecraft-": ["1.21.1"], "java": ["Java 21"], "environment": ["Client", "Server"]}
# What each loader needs besides the mod.
NEEDS = {"Fabric": ["fabric-api"], "NeoForge": [], "Forge": []}


def get(path, token):
    request = urllib.request.Request(API + path, headers={"X-Api-Token": token, "User-Agent": AGENT})
    with urllib.request.urlopen(request, timeout=60) as answer:
        return json.load(answer)


def version_ids(types, versions, wanted):
    kinds = {t["id"]: t["slug"] for t in types}
    ids = []
    for kind, names in wanted.items():
        for name in names:
            found = [v["id"] for v in versions if v["name"] == name and kinds.get(v["gameVersionTypeID"], "").startswith(kind)]
            if len(found) != 1:
                sys.exit(f"CurseForge knows {len(found)} versions called {name} of the kind {kind}")
            ids += found
    return ids


def form(metadata, name, content):
    edge = uuid.uuid4().hex
    head = (f'--{edge}\r\nContent-Disposition: form-data; name="metadata"\r\n\r\n{json.dumps(metadata)}\r\n'
            f'--{edge}\r\nContent-Disposition: form-data; name="file"; filename="{name}"\r\nContent-Type: application/java-archive\r\n\r\n')
    return edge, head.encode() + content + f"\r\n--{edge}--\r\n".encode()


def main():
    dry = "--dry-run" in sys.argv
    jar, version, notes, *rest = [a for a in sys.argv[1:] if a != "--dry-run"]
    loader = rest[0] if rest else "Fabric"
    wanted = {**WANTED, "modloader": [loader]}
    token = os.environ.get("CURSEFORGE_TOKEN", "").strip()
    if not token and not dry:
        sys.exit("CURSEFORGE_TOKEN is not set")
    with open(notes, encoding="utf-8") as file:
        changelog = file.read().strip()
    with open(jar, "rb") as file:
        content = file.read()
    metadata = {
        "displayName": f"The Era Below {version} ({loader})",
        "changelog": changelog,
        "changelogType": "markdown",
        "releaseType": "release",
        "gameVersions": version_ids(get("/game/version-types", token), get("/game/versions", token), wanted) if token else wanted,
    }
    if NEEDS[loader]:
        metadata["relations"] = {"projects": [{"slug": slug, "type": "requiredDependency"} for slug in NEEDS[loader]]}
    print(json.dumps(metadata, indent=2, ensure_ascii=False))
    if dry:
        return
    edge, body = form(metadata, os.path.basename(jar), content)
    request = urllib.request.Request(f"{API}/projects/{PROJECT}/upload-file", data=body,
                                     headers={"X-Api-Token": token, "User-Agent": AGENT, "Content-Type": f"multipart/form-data; boundary={edge}"})
    try:
        with urllib.request.urlopen(request, timeout=300) as answer:
            print("Uploaded:", answer.read().decode())
    except urllib.error.HTTPError as error:
        sys.exit(f"CurseForge refused: {error.code} {error.read().decode(errors='replace')}")


if __name__ == "__main__":
    main()
