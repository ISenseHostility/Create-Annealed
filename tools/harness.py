"""What test_jars.py and client_test.py share: targets, downloads, a server console and a reader for its answers."""
import atexit
import json
import os
import re
import shutil
import signal
import socket
import subprocess
import sys
import threading
import time
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / "build" / "test"
DOWNLOADS = WORK / "downloads"
ID = "create_annealed"


class Failure(Exception):
    pass


def properties(file):
    lines = (line.strip() for line in Path(file).read_text(encoding="utf-8").splitlines())
    return dict(line.split("=", 1) for line in lines if "=" in line and not line.startswith("#"))


TARGETS = {file.parent.name: properties(file) for file in sorted(ROOT.glob("versions/*/gradle.properties"))}
MOD_VERSION = properties(ROOT / "gradle.properties")["mod.version"]


def java(version):
    """The java command of one major version."""
    homes = [os.environ.get(f"JAVA_HOME_{version}"), *map(str, sorted(Path("/usr/lib/jvm").glob(f"*{version}*")))]
    for home in filter(None, homes):
        if (Path(home) / "bin" / "java").is_file():
            return str(Path(home) / "bin" / "java")
    raise Failure(f"Java {version} is missing. Install it, or set JAVA_HOME_{version}")


# --- downloads ------------------------------------------------------------------------------------

LOCKS = {}
LOCKS_LOCK = threading.Lock()


def get(url):
    for attempt in range(4):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "mod-test/1.0"})
            with urllib.request.urlopen(request, timeout=120) as response:
                return response.read()
        except OSError as error:
            if attempt == 3 or getattr(error, "code", 500) in (401, 403, 404):
                raise Failure(f"Cannot download {url}: {error}")
            time.sleep(20 * (attempt + 1))


def fetch(url, name=None):
    """Downloads a file once and returns where it is."""
    file = DOWNLOADS / (name or urllib.parse.unquote(url.rsplit("/", 1)[1]))
    with LOCKS_LOCK:
        lock = LOCKS.setdefault(file, threading.Lock())
    with lock:
        if not file.is_file():
            DOWNLOADS.mkdir(parents=True, exist_ok=True)
            part = file.with_name(file.name + ".part")
            part.write_bytes(get(url))
            part.rename(file)
    return file


def fabric_meta(kind):
    """The newest version of Fabric's loader or installer."""
    return next(v["version"] for v in json.loads(get(f"https://meta.fabricmc.net/v2/versions/{kind}")) if v["stable"])


def newest_version(project, minecraft, loader):
    """The newest version of a Modrinth project for one version and loader."""
    query = urllib.parse.urlencode({"game_versions": json.dumps([minecraft]), "loaders": json.dumps([loader])})
    versions = json.loads(get(f"https://api.modrinth.com/v2/project/{project}/version?{query}"))
    if not versions:
        raise Failure(f"Modrinth has no {project} for {minecraft} on {loader}")
    return max(versions, key=lambda v: v["date_published"])


def modrinth(project, minecraft, loader):
    """The newest file of a Modrinth project for one version and loader."""
    newest = newest_version(project, minecraft, loader)
    file = next((f for f in newest["files"] if f["primary"]), newest["files"][0])
    return fetch(file["url"], f"{project}-{minecraft}-{file['filename']}")


def neoforge_with_jei(target):
    """The NeoForge that the newest JEI accepts."""
    return TARGETS[target].get("test.neoforge", TARGETS[target].get("deps.neoforge"))


def jei(minecraft, loader):
    """The newest JEI, and the library that it needs."""
    needs = newest_version("jei", minecraft, loader).get("dependencies", [])
    fabric_api = "P7dR8mSH"  # every server on Fabric has that already
    return [modrinth("jei", minecraft, loader), *(modrinth(d["project_id"], minecraft, loader) for d in needs
                                                  if d["dependency_type"] == "required" and d["project_id"] != fabric_api)]


def create_adapted(minecraft):
    """The newest Create: Adapted, which is only on CurseForge."""
    api = "https://www.curseforge.com/api/v1/mods/1651484/files"
    files = json.loads(get(f"{api}?pageIndex=0&pageSize=50&sort=dateCreated&sortDescending=true&removeAlphas=false"))["data"]
    newest = max((f for f in files if minecraft in f["gameVersions"] and "NeoForge" in f["gameVersions"]), key=lambda f: f["id"])
    return fetch(f"{api}/{newest['id']}/download", newest["fileName"])


def dependencies(target, loader):
    """Create, or its port, and Fabric API: the newest files that players would get."""
    minecraft, _, kind = target.rpartition("-")
    if loader != "fabric":
        return [create_adapted(minecraft) if minecraft.startswith("26") else
                modrinth("create", minecraft, "forge" if minecraft == "1.20.1" else "neoforge")]
    api = modrinth("fabric-api", minecraft, "fabric")
    if minecraft == "1.20.1":
        return [api, modrinth("create-fabric", minecraft, "fabric")]
    if minecraft == "1.21.1":
        # Only on GitHub, so this is the one that we build with
        version = TARGETS[target]["deps.create"]
        return [api, fetch("https://github.com/The-Refabricators/Create/releases/download/"
                           f"v1.21.1-6.0.0.0/create-fabric-1.21.1-{version}.jar")]
    return [api, modrinth("create-fly", minecraft, "fabric")]


# --- reading what the console prints --------------------------------------------------------------

TOKEN = re.compile(r'\s*(?:"((?:[^"\\]|\\.)*)"|\'((?:[^\'\\]|\\.)*)\'|([{}\[\],:;])|([^\s{}\[\],:;"\']+))')


def snbt(text):
    """Parses the text form of NBT, which is what /data get answers with."""
    tokens = [m.groups() for m in TOKEN.finditer(text)]
    position = 0

    def peek():
        return tokens[position][2] if position < len(tokens) else None

    def take():
        nonlocal position
        position += 1
        return tokens[position - 1]

    def word():
        double, single, _, bare = take()
        return next(t for t in (double, single, bare) if t is not None)

    def value():
        double, single, sign, bare = tokens[position]
        if sign == "{":
            take()
            result = {}
            while peek() != "}":
                key = word()
                # an id without quotes, such as create_annealed:glass_heat, only shows up in quotes
                take()
                result[key] = value()
                if peek() == ",":
                    take()
            take()
            return result
        if sign == "[":
            take()
            if tokens[position][3] in ("B", "I", "L") and tokens[position + 1][2] == ";":
                take(), take()
            result = []
            while peek() != "]":
                result.append(value())
                if peek() == ",":
                    take()
            take()
            return result
        take()
        if bare is None:
            return double if double is not None else single
        if bare in ("true", "false"):
            return bare == "true"
        number = re.fullmatch(r"([-+]?[0-9.]+(?:[eE][-+]?\d+)?)([bslfdBSLFD]?)", bare)
        if not number:
            return bare
        return float(number[1]) if re.search(r"[.eE]", number[1]) or number[2] in tuple("fdFD") else int(number[1])

    return value()


def item(stack):
    """(id, count, heat) of a saved stack, in the form of any version."""
    # Minecraft 1.20.1 saves an empty slot as air
    if not stack or stack["id"] == "minecraft:air":
        return None
    heat = stack.get("components", {}).get(f"{ID}:glass_heat") or stack.get("tag", {}).get("GlassHeat")
    return stack["id"], int(stack.get("count", stack.get("Count", 1))), heat


def on_belt(data):
    """The stacks on a belt, from the saved data of its first block."""
    # Create: Adapted calls them Stack
    return [item(i.get("Item") or i.get("Stack")) for i in (data or {}).get("Inventory", {}).get("Items", [])]


# --- a server -------------------------------------------------------------------------------------

def write_eula(folder):
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "eula.txt").write_text("eula=true\n")


RUNNING = []


@atexit.register
def kill_all():
    for server in RUNNING:
        server.kill()


# So that stopping a script also stops what it started
signal.signal(signal.SIGTERM, lambda *_: sys.exit(1))


class Server:
    """A running server that is used through its console."""

    def __init__(self, command, folder, name="server", env=None):
        self.folder = Path(folder)
        self.lines = []
        self.answered = threading.Condition()
        self.log = open(self.folder / f"console-{name}.txt", "w", encoding="utf-8")
        self.process = subprocess.Popen(command, cwd=folder, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                        stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace",
                                        env=env, start_new_session=True)
        RUNNING.append(self)
        threading.Thread(target=self._read, daemon=True).start()

    def _read(self):
        for line in self.process.stdout:
            self.log.write(line)
            self.log.flush()
            with self.answered:
                self.lines.append(line.rstrip("\n"))
                self.answered.notify_all()
        with self.answered:
            self.lines.append(None)
            self.answered.notify_all()

    def wait(self, pattern, start=0, limit=300):
        """The first line from {start} on that matches."""
        pattern = re.compile(pattern)
        end = time.time() + limit
        with self.answered:
            while True:
                for i in range(start, len(self.lines)):
                    if self.lines[i] is None:
                        raise Failure(f"The server stopped while waiting for: {pattern.pattern}")
                    match = pattern.search(self.lines[i])
                    if match:
                        return match
                start = len(self.lines)
                if not self.answered.wait(max(0.01, end - time.time())) and time.time() >= end:
                    raise Failure(f"Nothing in {limit} s that matches: {pattern.pattern}")

    def ready(self):
        self.wait(r'Done \([\d.,]+s\)!', limit=900)
        # No animals that walk onto a belt. The rule has another name on 26.x, and each version refuses one of the two
        self.send("gamerule doMobSpawning false")
        self.send("gamerule spawn_mobs false")
        self.send("kill @e[type=!player,type=!item]")

    def send(self, command):
        start = len(self.lines)
        self.process.stdin.write(command + "\n")
        self.process.stdin.flush()
        return start

    def ask(self, command, pattern, limit=60):
        return self.wait(pattern, self.send(command), limit)

    def block(self, pos):
        """The saved data of a block, or None if it has none."""
        x, y, z = pos
        where = re.escape(f"{x}, {y}, {z}")
        answer = self.ask(f"data get block {x} {y} {z}",
                          rf"{where} has the following block data: (.*)|(The target block is not a block entity)")
        return snbt(answer[1]) if answer[1] else None

    def is_block(self, pos, state):
        x, y, z = pos
        return self.ask(f"execute if block {x} {y} {z} {state}", r"Test (passed|failed)")[1] == "passed"

    def time(self):
        return int(self.ask("time query gametime", r"(?:The time is|[Gg]ame ?time[^\d]*) ?(\d+)")[1])

    def dropped(self, box):
        """What lies around in a box: {id: count}."""
        x, y, z, dx, dy, dz = box
        start = self.send(f"execute as @e[type=item,x={x},y={y},z={z},dx={dx},dy={dy},dz={dz}] run data get entity @s Item")
        self.time()  # the console answers in order, so everything is here once this is
        found = {}
        for line in self.lines[start:]:
            match = re.search(r"has the following entity data: (\{.*)", line or "")
            if match:
                name, count, _ = item(snbt(match[1]))
                found[name] = found.get(name, 0) + count
        return found

    def stop(self):
        if self.process.poll() is None:
            try:
                self.send("stop")
                self.process.wait(120)
            except (OSError, subprocess.TimeoutExpired):
                self.kill()
        self.log.close()

    def kill(self):
        """Ends the server and the processes that it started, and nothing else."""
        if self.process.poll() is None:
            os.killpg(self.process.pid, 9)
            self.process.wait(30)

    def complaints(self):
        """Warnings and errors about this mod."""
        lines = [line for line in self.lines if line]
        found = []
        for i, line in enumerate(lines):
            if re.search(r"create_?annealed", line) and "is not correct. Correcting" not in line and (
                    re.search(r"\b(WARN|ERROR|FATAL)\b", line) or re.match(r"\s+at |Caused by|.*Exception", line)):
                found.append(line.strip())
        return found


def until(check, limit, every=1.0):
    """Repeats a check that raises Failure until it passes, or raises the last Failure when the time is up."""
    end = time.time() + limit
    while True:
        try:
            return check()
        except Failure:
            if time.time() > end:
                raise
            time.sleep(every)


def expect(condition, message):
    if not condition:
        raise Failure(message)


# --- building lines with a data pack --------------------------------------------------------------

GROUND = -60  # the first free block above a flat world


def stack(name, count, modern):
    return f'{{id:"{name}",{"count:" if modern else "Count:"}{count}{"" if modern else "b"}}}'


def motor(x, y, z, rpm):
    return f"setblock {x} {y} {z} create:creative_motor[facing=south]{{ScrollValue:{rpm}}}"


def belt(z, length, rpm, y=GROUND + 1):
    """A belt that runs east from x = 1."""
    state = "create:belt[facing=east,slope=horizontal,casing=false,part=%s]"
    return [f"setblock 1 {y} {z} {state % 'start'}", f"fill 2 {y} {z} {length - 1} {y} {z} {state % 'middle'}",
            f"setblock {length} {y} {z} {state % 'end'}", motor(1, y, z - 1, -rpm)]


def crucible(z, x=0, y=GROUND + 1):
    return [f"setblock {x} {y} {z} create:blaze_burner[blaze=kindled]{{isCreative:1b}}",
            f"setblock {x} {y + 1} {z} {ID}:crucible_furnace"]


def blower(x, z, rpm, mold, modern, y=GROUND + 3):
    data = f"{{Mold:{stack(f'{ID}:{mold}', 1, modern)}}}" if mold else ""
    lines = [f"setblock {x} {y} {z} {ID}:blowing_machine[facing=north]{data}"]
    return lines + ([motor(x, y, z - 1, rpm)] if rpm else [])


def line(z, modern, length=17, blow_at=4, blow_rpm=32, mold="bottle_mold", tunnel=(8, 16), sand=5):
    """The line from "Your first line" in the README, or a variation of it."""
    y = GROUND + 2
    return [*crucible(z), *belt(z, length, 16),
            f"setblock 1 {y} {z} create:andesite_belt_funnel[facing=east,shape=pushing]",
            *blower(blow_at, z, blow_rpm, mold, modern),
            f"fill {tunnel[0]} {y} {z} {tunnel[1]} {y} {z} {ID}:annealing_tunnel[axis=x]",
            f"item replace block 0 {y} {z} container.0 with minecraft:sand {sand}"]


def write_datapack(world, functions):
    """Functions run within one tick, so a belt is there as a whole before its first tick."""
    pack = world / "datapacks" / "lines"
    # Older versions read the first number, newer ones the range
    meta = {"pack": {"description": "test lines", "pack_format": 15, "supported_formats": [15, 9999],
                     "min_format": 15, "max_format": 9999}}
    for folder in ("function", "functions"):
        for name, commands in functions.items():
            file = pack / "data" / "lines" / folder / f"{name}.mcfunction"
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text("\n".join(commands) + "\n")
    (pack / "pack.mcmeta").write_text(json.dumps(meta))


def free_port():
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        return probe.getsockname()[1]


def server_properties(folder, port, **more):
    values = {"server-port": port, "level-type": "minecraft\\:flat", "generate-structures": "false", "difficulty": "peaceful",
              "spawn-monsters": "false", "spawn-animals": "false", "spawn-npcs": "false", "online-mode": "false",
              "enforce-secure-profile": "false", "white-list": "false", "max-tick-time": -1, "view-distance": 6,
              "simulation-distance": 6, "spawn-protection": 0, "pause-when-empty-seconds": -1, "sync-chunk-writes": "false",
              "enable-status": "false", "gamemode": "survival", **more}
    (folder / "server.properties").write_text("".join(f"{key}={value}\n" for key, value in values.items()))


def fresh(folder):
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir(parents=True)
    return folder
