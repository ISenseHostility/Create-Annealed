#!/usr/bin/env python3
"""Runs the finished jars on real servers, with the Create that players have, and checks them through the console.

    ./gradlew collectJar
    python3 tools/test_jars.py --accept-eula                       everything, 11 combinations
    python3 tools/test_jars.py --accept-eula --only 26.3-fabric    one or more of them, separated by commas

Every jar runs on its own loader, and the one for Forge 1.20.1 also on NeoForge 1.20.1. The last release is built from
its commit in releases.json, to check that its worlds and config files still work. Files end up in build/test.
--accept-eula means that you accept the EULA of Minecraft, https://aka.ms/MinecraftEULA, for these servers.
"""
import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import traceback
from concurrent.futures import ThreadPoolExecutor

from harness import *

NEOFORGE_1201 = "47.1.106"
Y = GROUND + 1  # belts and burners
FUSED = "1.20.1-neoforge"
COMBINATIONS = [*TARGETS, FUSED]

# --- the servers ----------------------------------------------------------------------------------


def target_of(combination):
    return "1.20.1-forge" if combination == FUSED else combination


def install(combination):
    """Installs a server without mods once, and returns its folder."""
    target = target_of(combination)
    minecraft, _, loader = combination.rpartition("-")
    props = TARGETS[target]
    folder = WORK / "servers" / combination
    if (folder / "installed").is_file():
        return folder
    fresh(folder)
    if loader == "fabric":
        fabric = fabric_meta("loader")
        url = f"https://meta.fabricmc.net/v2/versions/loader/{minecraft}/{fabric}/{fabric_meta('installer')}/server/jar"
        shutil.copy(fetch(url, f"fabric-server-{minecraft}-{fabric}.jar"), folder / "server.jar")
    else:
        if combination == FUSED:
            version, base = f"1.20.1-{NEOFORGE_1201}", "https://maven.neoforged.net/releases/net/neoforged/forge"
        elif loader == "forge":
            version, base = props["deps.forge"], "https://maven.minecraftforge.net/net/minecraftforge/forge"
        else:
            version, base = neoforge_with_jei(target), "https://maven.neoforged.net/releases/net/neoforged/neoforge"
        name = f"{base.rsplit('/', 1)[1]}-{version}-installer.jar"
        installer = fetch(f"{base}/{version}/{name}", f"{'neo' if combination == FUSED else ''}{name}")
        for attempt in range(4):
            done = subprocess.run([java(props["java"]), "-jar", str(installer), "--installServer", str(folder)],
                                  cwd=folder, capture_output=True, text=True)
            if done.returncode == 0:
                break
            time.sleep(60)
        else:
            raise Failure(f"The installer failed: {done.stdout[-1500:]}")
    (folder / "installed").touch()
    return folder


def prepare(combination, name, jar, *more):
    folder = WORK / "runs" / combination / name
    if folder.exists():
        shutil.rmtree(folder)
    shutil.copytree(install(combination), folder, copy_function=os.link, symlinks=True)
    (folder / "mods").mkdir()
    for mod in [*dependencies(target_of(combination), combination.rpartition("-")[2]), *more]:
        shutil.copy(mod, folder / "mods")
    use_jar(folder, jar)
    write_eula(folder)
    server_properties(folder, free_port())
    return folder


def use_jar(folder, jar):
    for old in (folder / "mods").glob("create-annealed-*.jar"):
        old.unlink()
    shutil.copy(jar, folder / "mods")


def start(combination, folder, name):
    command = [java(TARGETS[target_of(combination)]["java"]), "-Xmx2G", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1"]
    arguments = next(iter(folder.glob("libraries/net/*/*/*/unix_args.txt")), None)
    command += [f"@{arguments.relative_to(folder)}"] if arguments else ["-jar", "server.jar"]
    server = Server([*command, "nogui"], folder, name)
    try:
        server.ready()
        # A few blocks more than the lines need, and high enough for everything on them
        server.ask("forceload add -16 -16 47 63", r"[Mm]arked .* force loaded|No chunks were marked")
        until(lambda: expect(server.is_block((40, GROUND - 1, 40), "minecraft:grass_block"), "The chunks don't load"), 60)
    except BaseException:
        server.kill()
        raise
    return server


# --- what is checked ------------------------------------------------------------------------------

LINES = {  # name: (z, settings, what comes out)
    "the line from the README": (0, {}, {"minecraft:glass_bottle": 10}),
    "globes with thick walls": (5, dict(length=27, blow_rpm=16, mold="globe_mold", tunnel=(8, 26), sand=2), {f"{ID}:glass_globe": 2}),
    "globes with normal walls": (10, dict(mold="globe_mold", sand=2), {f"{ID}:glass_globe": 4}),
    "globes with thin walls": (15, dict(blow_at=3, blow_rpm=128, mold="globe_mold", tunnel=(6, 16), sand=2), {f"{ID}:glass_globe": 6}),
    "glass bricks": (20, dict(mold="brick_mold", sand=2), {f"{ID}:glass_bricks": 4}),
}
KEEP_Z = 25
CRUCIBLE, MACHINE, BELT = (0, Y + 1, KEEP_Z), (6, Y + 1, KEEP_Z), (1, Y, KEEP_Z + 4)
CHEST, STANDING, HANGING = (10, Y, KEEP_Z), (12, Y, KEEP_Z), (14, Y, KEEP_Z)


def hot(name, count, heat, modern):
    """A stack for commands."""
    if modern:
        return f"{ID}:{name}[{ID}:glass_heat={heat}] {count}"
    return f"{ID}:{name}{{GlassHeat:{heat}}} {count}"


def build_keepsakes(server, modern):
    """Things that have to survive a restart and an update."""
    now = server.time()
    x, y, z = BELT
    chest = " ".join(map(str, CHEST))
    heats = {"gather": f"{{temperature:912.5f,stress:0.0f,wall:\"solid\",time:{now}L}}",
             "bottle": f"{{temperature:612.5f,stress:0.25f,wall:\"thin\",time:{now}L}}"}
    commands = [
        *crucible(KEEP_Z), f"item replace block 0 {Y + 1} {KEEP_Z} container.0 with minecraft:sand 64",
        *blower(MACHINE[0], KEEP_Z, 0, "globe_mold", modern, Y + 1),
        f"setblock {chest} minecraft:chest",
        f"item replace block {chest} container.0 with {hot('blown_bottle', 2, heats['bottle'], modern)}",
        f"item replace block {chest} container.1 with {ID}:glass_globe 3",
        f"item replace block {chest} container.2 with minecraft:glass_bottle 5",
        f"item replace block {chest} container.3 with {ID}:globe_lantern 1",
        f"item replace block {chest} container.4 with {ID}:cullet 7",
        "setblock %d %d %d create_annealed:globe_lantern" % STANDING,
        "setblock %d %d %d minecraft:stone" % (HANGING[0], HANGING[1] + 1, HANGING[2]),
        "setblock %d %d %d create_annealed:globe_lantern[hanging=true]" % HANGING,
        # 1 RPM is slow enough to put glass on it and stop it before it arrives anywhere
        *belt(z, 9, 1, y),
    ]
    for command in commands:
        server.send(command)
    time.sleep(2)
    for at, name in ((2, "glass_gather"), (4, "blown_bottle")):
        heat = heats["gather" if at == 2 else "bottle"]
        data = f'components:{{"{ID}:glass_heat":{heat}}},count:1' if modern else f"tag:{{GlassHeat:{heat}}},Count:1b"
        server.send(f'summon item {at + 0.5} {y + 1.1} {z + 0.5} {{Item:{{id:"{ID}:{name}",{data}}}}}')
    until(lambda: expect(len(glass_on_belt(server)) == 2, "The belt didn't pick up the glass"), 60)
    server.send(f"setblock {x} {y} {z - 1} minecraft:air")

    def full():
        data = server.block(CRUCIBLE)
        expect(item(data["Output"]) and data["Molten"] == 21, f"The crucible doesn't fill up: {data}")
    until(full, 180)


def glass_on_belt(server):
    return sorted((name, count, tuple(sorted(heat.items()))) for name, count, heat in on_belt(server.block(BELT)))


def keepsakes(server):
    data = server.block(CRUCIBLE)
    chest = {i["Slot"]: item(i) for i in server.block(CHEST)["Items"]}
    return {
        "sand in the crucible": item(data["Input"]), "molten glass": data["Molten"], "gather in the crucible": item(data["Output"])[0],
        "mold": item(server.block(MACHINE)["Mold"])[0], "glass on the belt": glass_on_belt(server), "chest": chest,
        "standing lantern": server.is_block(STANDING, f"{ID}:globe_lantern[hanging=false]"),
        "hanging lantern": server.is_block(HANGING, f"{ID}:globe_lantern[hanging=true]"),
    }, data["Temperature"]


def compare(before, after):
    (before, heat), (after, heat_now) = before, after
    for name, value in before.items():
        expect(value, f"Nothing to compare: {name}")
        expect(after[name] == value, f"{name} was {value} and is now {after[name]}")
    # It keeps its heat over the burner, so it may only move a few degrees
    expect(heat > 1080 and abs(heat - heat_now) < 15, f"The crucible had {heat}° and now has {heat_now}°")


def config_file(combination, folder):
    """Where the README says that the settings are."""
    if combination in ("1.20.1-forge", FUSED):
        return folder / "world" / "serverconfig" / f"{ID}-server.toml"
    if combination == "26.3-neoforge":
        return folder / "config" / f"{ID}-synced.toml"
    if re.match(r"26.*-fabric", combination):
        return folder / "config" / f"{ID}.properties"
    return folder / "config" / f"{ID}-server.toml"


def settings(file):
    expect(file.is_file(), f"There is no {file}")
    return dict(re.findall(r"^\s*([\w.]+)\s*=\s*([-\d.]+)\s*$", file.read_text(encoding="utf-8"), re.MULTILINE))


def change_setting(file, name, value):
    """{name} is what the last part of the path is called."""
    text, changed = re.subn(rf"^(\s*(?:\w+\.)?{name}\s*=\s*)[-\d.]+", rf"\g<1>{value}", file.read_text(encoding="utf-8"), flags=re.MULTILINE)
    expect(changed == 1, f"{name} is {changed} times in {file}")
    file.write_text(text, encoding="utf-8")


class Report:
    lock = threading.Lock()

    def __init__(self, combination):
        self.combination, self.failed, self.passed = combination, [], 0

    def check(self, what, body, *args):
        try:
            result = body(*args)
        except Exception as error:
            if not isinstance(error, Failure):
                error = traceback.format_exc()
            self.failed.append(what)
            self.say("FAILED", f"{what}: {error}")
            return None
        self.passed += 1
        self.say("ok", what)
        return result

    def say(self, state, text):
        with self.lock:
            print(f"[{self.combination}] {state} {text}", flush=True)


def no_complaints(server):
    found = server.complaints()
    expect(not found, "The log complains:\n    " + "\n    ".join(found[:15]))


def lines_work(server, report):
    for name, (z, options, wanted) in LINES.items():
        length = options.get("length", 17)

        def arrived():
            found = server.dropped((length - 1, Y - 2, z - 2, 6, 5, 4))
            expect(found == wanted, f"Expected {wanted}, found {found}")

        report.check(f"{name} gives {', '.join(f'{n} {i}' for i, n in wanted.items())}", until, arrived, 240)


def break_crucible(server, pos, sand):
    """A full crucible holds the glass of 8 sand, and all of it has to come out."""
    x, y, z = pos
    server.send(f"setblock {x} {y} {z} minecraft:air destroy")

    def everything():
        found = server.dropped((x - 2, y - 3, z - 2, 4, 5, 4))
        glass = found.get(f"{ID}:cullet", 0) + 3 * found.get(f"{ID}:glass_gather", 0)
        expect(glass == 24 and found.get("minecraft:sand", 0) == sand and found.get(f"{ID}:crucible_furnace") == 1, f"Found {found}")
    until(everything, 20)


def extras(server, report, modern):
    """Checks for things that came after 0.2.0."""
    z = 40
    for command in [*crucible(z), f"setblock 0 {Y} {z + 1} minecraft:stone", f"setblock 0 {Y + 1} {z + 1} minecraft:comparator[facing=north]"]:
        server.send(command)

    def signal(wanted):
        found = server.block((0, Y + 1, z + 1)).get("OutputSignal", 0)
        expect(found == wanted, f"The comparator gives {found} instead of {wanted}")
    time.sleep(1)
    report.check("a comparator gives 0 for an empty crucible", signal, 0)
    server.send(f"item replace block 0 {Y + 1} {z} container.0 with minecraft:sand 11")
    report.check("a comparator gives 15 for a full crucible", until, lambda: signal(15), 180)
    report.check("a broken crucible gives its glass back", break_crucible, server, (0, Y + 1, z), 3)


PUSHED = {"crucible_furnace": 44, "blowing_machine": 48, "annealing_tunnel": 52}  # z of each row
PUSH_FROM, PUSH_TO = 24, 27


def pushed_rows(modern):
    """A Mechanical Piston behind one of each machine, about to push it three blocks to the east."""
    y = Y + 1
    gather = stack(f"{ID}:glass_gather", 1, modern)
    data = {
        # As hot as if it was still on its burner, with a gather that is ready to be taken
        "crucible_furnace": f'[lit=true]{{Input:{stack("minecraft:sand", 5, modern)},Output:{gather},Offering:1b,Molten:15,Temperature:1300f}}',
        "blowing_machine": f'[facing=north]{{Mold:{stack(f"{ID}:globe_mold", 1, modern)},LastOutcome:1,LastTemperature:900f}}',
        "annealing_tunnel": "[axis=x]",
    }
    lines = []
    for name, z in PUSHED.items():
        lines += [f"fill 20 {y} {z} 22 {y} {z} create:piston_extension_pole[facing=east]",
                  f"setblock 23 {y} {z} create:sticky_mechanical_piston[facing=east,axis_along_first=false,state=retracted]",
                  f"setblock {PUSH_FROM} {y} {z} {ID}:{name}{data[name]}", motor(23, y, z - 1, -32)]
    return lines


def contraptions(server, report):
    """Machines that are moved by Create have to arrive with everything that is in them."""
    server.send("function lines:pushed")
    y = Y + 1

    def arrived(name, state=""):
        z = PUSHED[name]
        expect(server.is_block((PUSH_TO, y, z), f"{ID}:{name}{state}"), f"It isn't at its new place: {server.block((23, y, z))}")
        expect(not server.is_block((PUSH_FROM, y, z), f"{ID}:{name}"), "It is at its old place too")
        found = server.dropped((19, y - 2, z - 2, 12, 5, 4))
        expect(not found, f"It dropped {found}")
        return server.block((PUSH_TO, y, z))

    def crucible_arrived():
        data = arrived("crucible_furnace")
        # What is left of the 5 sand, the gather that was ready and the glass that melted on the way, once it is cold
        sand = item(data["Input"])
        expect(not item(data["Output"]) and data["Molten"] + 3 * (sand[1] if sand else 0) == 18 + 15, f"The crucible has {data}")

    def machine_arrived():
        data = arrived("blowing_machine", "[facing=north]")
        mold = item(data["Mold"])
        expect(mold and mold[0] == f"{ID}:globe_mold" and data["LastOutcome"] == 1, f"The machine has {data}")

    report.check("a crucible that is moved keeps its glass", until, crucible_arrived, 90)
    report.check("a Blowing Machine that is moved keeps its mold", until, machine_arrived, 60)
    report.check("an Annealing Tunnel can be moved", until, lambda: arrived("annealing_tunnel", "[axis=x]"), 60)


def arm(server, report, combination):
    """A Mechanical Arm that fills a crucible from a depot, and one that carries its gathers to another depot."""
    z, y = 56, Y
    modern, ports = not combination.startswith("1.20.1"), combination.startswith("26")
    # The ports save this in ways of their own
    array = combination.startswith("1.21.1") or ports and combination.endswith("fabric")
    lower = ports and combination.endswith("fabric")

    def points(*targets):
        offsets = ((f"[I;{dx},{dy},{dz}]" if array else f"{{X:{dx},Y:{dy},Z:{dz}}}", kind, mode.lower() if lower else mode)
                   for dx, dy, dz, kind, mode in targets)
        return "InteractionPoints:[" + ",".join(f'{{Type:"{kind}",Pos:{pos},Mode:"{mode}"}}' for pos, kind, mode in offsets) + "]"

    rim = f"{ID}:crucible_furnace"
    for command in [*crucible(z), f"setblock 2 {y} {z} create:depot", f"setblock -2 {y} {z} create:depot",
                    f"setblock 2 {y} {z + 3} create:mechanical_arm{{{points((0, 0, -3, 'create:depot', 'TAKE'), (-2, 1, -3, rim, 'DEPOSIT'))}}}",
                    f"setblock -2 {y} {z + 3} create:mechanical_arm{{{points((2, 1, -3, rim, 'TAKE'), (0, 0, -3, 'create:depot', 'DEPOSIT'))}}}",
                    *(c for x in (3, -3) for c in (f"setblock {x} {y} {z + 3} create:cogwheel[axis=y]",
                                                   f"setblock {x} {y - 1} {z + 3} create:creative_motor[facing=up]{{ScrollValue:64}}")),
                    f"summon item 2.5 {y + 1.2} {z + 0.5} {{Item:{stack('minecraft:sand', 4, modern)}}}"]:
        server.send(command)

    def delivered():
        expect("glass_gather" in str(server.block((-2, y, z))),
               f"No gather on the depot. The crucible has {server.block((0, y + 1, z))} and the arm {server.block((2, y, z + 3))}")
    report.check("arms fill a crucible and take its gathers", until, delivered, 120)


def first_world(combination, jar, report):
    """A new world: do the lines work, does everything survive a restart, and does a changed setting work?"""
    modern = not combination.startswith("1.20.1")
    # This server also has JEI, which is optional. The other one runs without it
    minecraft, _, loader = target_of(combination).rpartition("-")
    folder = prepare(combination, "new", jar, *jei(minecraft, loader))
    write_datapack(folder / "world", {"build": [c for z, options, _ in LINES.values() for c in line(z, modern, **options)],
                                      "pushed": pushed_rows(modern)})
    server = start(combination, folder, "1")
    try:
        server.send("function lines:build")
        build = report.check("things to keep are in place", build_keepsakes, server, modern) or True
        lines_work(server, report)
        extras(server, report, modern)
        contraptions(server, report)
        arm(server, report, combination)
        before = report.check("the state before a restart can be read", keepsakes, server)
        server.stop()
        report.check("the log is clean", no_complaints, server)
        file = config_file(combination, folder)
        values = report.check("the settings are where the README says", settings, file)
        change_setting(file, "airRate", 0.06)
        server = start(combination, folder, "2")
        if before:
            report.check("a restart keeps everything", lambda: compare(before, keepsakes(server)))
        server.stop()
        change_setting(file, "kindled", 1200)
        server = start(combination, folder, "3")
        report.check("a changed setting works", until,
                     lambda: expect(server.block(CRUCIBLE)["Temperature"] > 1150, "The crucible doesn't get hotter"), 120)
        report.check("the settings keep their values", lambda: expect(
            {k: float(v) for k, v in settings(file).items()} ==
            {k: 1200 if k.split(".")[-1] == "kindled" else 0.06 if k.split(".")[-1] == "airRate" else float(v) for k, v in values.items()},
            f"{values} became {settings(file)}"))
        server.stop()
        report.check("the log is clean after a restart", no_complaints, server)
    finally:
        server.stop()


def updated_world(combination, old, jar, report):
    """A world and settings of the last release."""
    modern = not combination.startswith("1.20.1")
    folder = prepare(combination, "updated", old)
    server = start(combination, folder, "old")
    try:
        build_keepsakes(server, modern)
        before = keepsakes(server)
        server.stop()
        file = config_file(combination, folder)
        change_setting(file, "maxTemperature", 960)
        values = settings(file)
        use_jar(folder, jar)
        server = start(combination, folder, "new")
        report.check("a world of the last release keeps everything", lambda: compare(before, keepsakes(server)))
        report.check("a crucible of the last release gives its glass back", break_crucible, server, CRUCIBLE, 56)
        server.stop()
        now = settings(file)
        report.check("settings of the last release keep their values",
                     lambda: expect(all(now.get(k) == v for k, v in values.items()), f"{values} became {now}"))
        report.check("the log is clean after an update", no_complaints, server)
    finally:
        server.stop()


# --- the jars -------------------------------------------------------------------------------------

def previous_jars(targets):
    """The jars of the last release, built from its commit."""
    released = [(name, data) for name, data in json.loads((ROOT / "releases.json").read_text()).items() if data["status"] == "published"]
    version, data = max(released, key=lambda r: [int(n) for n in r[0].split(".")])
    source = WORK / "previous" / version
    jars = {t: source / "build" / "jars" / f"create-annealed-{version}+{t}.jar" for t in targets}
    if not source.is_dir():
        subprocess.run(["git", "worktree", "prune"], cwd=ROOT, check=True)
        subprocess.run(["git", "worktree", "add", "--detach", str(source), data["commit"]], cwd=ROOT, check=True)
    missing = [t for t, jar in jars.items() if not jar.is_file()]
    for i in range(0, len(missing), 2):
        pair = missing[i:i + 2]
        print(f"Building {version} for {', '.join(pair)}", flush=True)
        for attempt in range(4):
            done = subprocess.run(["./gradlew", "--console=plain", f"-Ptargets={','.join(pair)}", *(f":{t}:collectJar" for t in pair)],
                                  cwd=source, capture_output=True, text=True)
            if done.returncode == 0:
                break
            time.sleep(120)
        else:
            sys.exit(f"Cannot build {version}:\n{done.stderr[-3000:]}")
    return jars


def run(combination, old):
    report = Report(combination)
    jar = ROOT / "build" / "jars" / f"create-annealed-{MOD_VERSION}+{target_of(combination)}.jar"
    began = time.time()

    def guarded(body, *args):
        try:
            body(*args)
        except Exception:
            report.failed.append("a crash")
            report.say("FAILED", traceback.format_exc())

    report.check("the server can be installed", install, combination)
    if not report.failed:
        for mod in dependencies(target_of(combination), combination.rpartition("-")[2]):
            report.say("--", f"with {mod.name}")
        both = [threading.Thread(target=guarded, args=(first_world, combination, jar, report)),
                threading.Thread(target=guarded, args=(updated_world, combination, old, jar, report))]
        [thread.start() for thread in both]
        [thread.join() for thread in both]
    report.say("==", f"{report.passed} ok, {len(report.failed)} failed, {time.time() - began:.0f} s")
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true")
    parser.add_argument("--only", default=",".join(COMBINATIONS))
    parser.add_argument("--jobs", type=int, default=2, help="how many combinations at once, 2 servers of 2 GB each")
    options = parser.parse_args()
    if not options.accept_eula:
        sys.exit("Read https://aka.ms/MinecraftEULA and add --accept-eula if you accept it.")
    chosen = options.only.split(",")
    if unknown := [c for c in chosen if c not in COMBINATIONS]:
        sys.exit(f"Unknown: {', '.join(unknown)}. Pick from {', '.join(COMBINATIONS)}")
    for c in chosen:
        jar = ROOT / "build" / "jars" / f"create-annealed-{MOD_VERSION}+{target_of(c)}.jar"
        if not jar.is_file():
            sys.exit(f"{jar} is missing. Run ./gradlew collectJar first.")

    old = previous_jars(sorted({target_of(c) for c in chosen}))
    with ThreadPoolExecutor(options.jobs) as pool:
        reports = list(pool.map(lambda c: run(c, old[target_of(c)]), chosen))
    failed = [f"{r.combination}: {what}" for r in reports for what in r.failed]
    print(f"\n{sum(r.passed for r in reports)} checks passed on {len(reports)} combinations, {len(failed)} failed.")
    print("\n".join(failed))
    sys.exit(bool(failed))


if __name__ == "__main__":
    main()
