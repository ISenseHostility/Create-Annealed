"""Uploads the built jars to CurseForge. Used by .github/workflows/publish-curseforge.yml.

    curseforge.py check          checks the settings and writes the list of targets for the build
    curseforge.py upload <dir>   uploads the jars in <dir>

API: https://support.curseforge.com/en/support/solutions/articles/9000197321-curseforge-upload-api
"""
import json
import os
import re
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
API = "https://minecraft.curseforge.com/api"


def properties(file):
    lines = (line.strip() for line in file.read_text(encoding="utf-8").splitlines())
    return dict(line.split("=", 1) for line in lines if line and not line.startswith("#"))


def mod():
    return properties(ROOT / "gradle.properties")


def pick_targets(wanted):
    known = sorted(file.parent.name for file in ROOT.glob("versions/*/gradle.properties"))
    names = list(dict.fromkeys(re.split(r"[\s,]+", wanted.strip().strip(","))))
    if names in (["all"], [""]):
        return known
    unknown = [name for name in names if name not in known]
    if unknown:
        sys.exit(f"Unknown target: {', '.join(unknown)}. Use all, or one or more of: {', '.join(known)}")
    return names


def changelog(version):
    """The part of CHANGELOG.md under the heading of this version."""
    text = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    section = re.search(rf"^## {re.escape(version)}[ \t]*\n(.*?)(?=^## |\Z)", text, re.MULTILINE | re.DOTALL)
    if not section or not section[1].strip():
        sys.exit(f'CHANGELOG.md has nothing under "## {version}". CurseForge needs a changelog, so add it first.')
    return section[1].strip()


def request(path, data=None, content_type=None):
    headers = {"X-Api-Token": os.environ["CURSEFORGE_TOKEN"], "User-Agent": "curseforge-upload/1.0", "Accept": "application/json"}
    if content_type:
        headers["Content-Type"] = content_type
    with urllib.request.urlopen(urllib.request.Request(API + path, data, headers), timeout=300) as response:
        return json.load(response)


def explain(error):
    if isinstance(error, urllib.error.HTTPError):
        return f"HTTP {error.code}: {error.read().decode(errors='replace')[:1000]}"
    return str(error)


class GameVersions:
    """CurseForge wants ids. A name alone isn't enough: 1.20.1 also exists for Bukkit plugins, with another id."""

    def __init__(self):
        kinds = {kind["id"]: kind["slug"] for kind in request("/game/version-types")}
        self.versions = [(kinds.get(v["gameVersionTypeID"], ""), v["name"], v["id"]) for v in request("/game/versions")]

    def id(self, kind, name):
        ids = [i for slug, n, i in self.versions if n == name and (slug == kind or kind == "minecraft" and slug.startswith("minecraft-"))]
        if len(ids) != 1:
            sys.exit(f"CurseForge has {len(ids)} entries for {kind} {name}, expected 1.")
        return ids[0]


def metadata(target, version, notes, release_type, game_versions):
    props = properties(ROOT / "versions" / target / "gradle.properties")
    minecraft = target.rsplit("-", 1)[0]
    loaders = props["curseforge.loaders"].split(",")
    tags = [("minecraft", minecraft), ("java", f"Java {props['java']}"), ("environment", "Client"), ("environment", "Server")]
    tags += [("modloader", loader) for loader in loaders]
    return {
        "displayName": f"{mod()['mod.name']} {version} for {minecraft} ({', '.join(loaders)})",
        "changelog": notes,
        "changelogType": "markdown",
        "releaseType": release_type,
        "gameVersions": [game_versions.id(kind, name) for kind, name in tags],
        "relations": {"projects": [{"slug": slug, "type": "requiredDependency"} for slug in props["curseforge.requires"].split(",")]},
    }


def upload(project, data, jar):
    boundary = uuid.uuid4().hex
    body = (
        f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\n'
        f"Content-Type: application/json\r\n\r\n{json.dumps(data)}\r\n"
        f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{jar.name}"\r\n'
        f"Content-Type: application/java-archive\r\n\r\n"
    ).encode() + jar.read_bytes() + f"\r\n--{boundary}--\r\n".encode()
    return request(f"/projects/{project}/upload-file", body, f"multipart/form-data; boundary={boundary}")["id"]


def summary(text):
    print(text, flush=True)
    if "GITHUB_STEP_SUMMARY" in os.environ:
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as file:
            file.write(text + "\n")


def check():
    where = "Add it under Settings > Secrets and variables > Actions"
    if os.environ["HAS_TOKEN"] != "true":
        sys.exit(f"The secret CURSEFORGE_TOKEN is missing. {where} > Secrets.")
    if not re.fullmatch(r"[0-9]+", os.environ["PROJECT_ID"]):
        sys.exit(f"The variable CURSEFORGE_PROJECT_ID is missing or not a number. {where} > Variables.")
    targets = pick_targets(os.environ["TARGETS"])
    changelog(mod()["mod.version"])
    print("Targets:", ", ".join(targets))
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as file:
        file.write(f"targets={json.dumps(targets)}\n")


def upload_all(folder):
    version = mod()["mod.version"]
    targets = pick_targets(os.environ["TARGETS"])
    notes = changelog(version)

    # Work out everything before the first upload, so that a mistake doesn't leave half a release behind
    try:
        game_versions = GameVersions()
    except (urllib.error.URLError, OSError) as error:
        sys.exit(f"Can't read the version list of CurseForge, is the token right? {explain(error)}")
    files = []
    for target in targets:
        jar = Path(folder) / f"create-annealed-{version}+{target}.jar"
        if not jar.is_file():
            sys.exit(f"{jar} is missing.")
        files.append((target, jar, metadata(target, version, notes, os.environ["RELEASE_TYPE"], game_versions)))

    if os.environ["DRY_RUN"] == "true":
        summary(f"Dry run, nothing was uploaded. These {len(files)} files are ready:\n")
        for _, jar, data in files:
            summary(f"- `{jar.name}`: {data['displayName']}, needs {', '.join(p['slug'] for p in data['relations']['projects'])}")
            print(json.dumps(data, indent=2))
        return

    for done, (target, jar, data) in enumerate(files):
        try:
            file_id = upload(os.environ["PROJECT_ID"], data, jar)
        except (urllib.error.URLError, OSError, KeyError, ValueError) as error:
            # No automatic retry: after a timeout the file may be there already, and CurseForge would get it twice
            summary(f"\n**`{jar.name}` failed.** {explain(error)}\n")
            summary(f"Uploaded: {done} of {len(files)}. Check on CurseForge that this file isn't there, then run the workflow again with these targets:")
            summary(f"\n`{','.join(target for target, _, _ in files[done:])}`")
            sys.exit(1)
        summary(f"- `{jar.name}`: uploaded as file {file_id}")


if __name__ == "__main__":
    match sys.argv[1:]:
        case ["check"]:
            check()
        case ["upload", folder]:
            upload_all(folder)
        case _:
            sys.exit(__doc__)
