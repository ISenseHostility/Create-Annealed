#!/usr/bin/env python3
"""Plays the real game without a screen: starts a server and a client from Gradle, builds a line, does what a player does
and takes pictures of it.

    python3 tools/client_test.py --accept-eula --only 26.3-fabric    one or more targets, separated by commas

Prints "ok" or "FAILED" for each check. Look at the pictures too, they are in build/test/pictures/<target>. Needs Xvfb,
ImageMagick, Pillow and Mesa. Targets run one after the other, because each needs about 6 GB.
--accept-eula means that you accept the EULA of Minecraft, https://aka.ms/MinecraftEULA, for these servers.
"""
import argparse
import ctypes
import json
import math
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import traceback

from PIL import Image, ImageChops

from harness import *

PORT = free_port()
DISPLAY = next(f":{n}" for n in range(77, 200) if not Path(f"/tmp/.X11-unix/X{n}").exists() and not Path(f"/tmp/.X{n}-lock").exists())
Y = GROUND + 1  # belts and burners
LINE_Z = 0

INIT_SCRIPT = """
allprojects {
    // Not every loader lets the server read from the console
    tasks.matching { it.name == "runServer" }.configureEach { (this as JavaExec).standardInput = System.`in` }
    tasks.matching { it.name == "runClient" }.configureEach {
        // --args would drop the arguments that the game needs, and these have to come after them
        (this as JavaExec).argumentProviders.add(CommandLineArgumentProvider {
            listOf("--quickPlayMultiplayer", "127.0.0.1:%d", "--width", "1280", "--height", "720")
        })
    }
}
""" % PORT

OPTIONS = {
    "pauseOnLostFocus": "false", "tutorialStep": "none", "onboardAccessibility": "false", "skipMultiplayerWarning": "true",
    "joinedFirstServer": "true", "renderDistance": 6, "simulationDistance": 6, "guiScale": 2, "narrator": 0, "autoJump": "false",
    "renderClouds": '"false"', "soundCategory_master": "0.0", "maxFps": 30, "enableVsync": "false", "bobView": "false",
    "menuBackgroundBlurriness": 0, "showSubtitles": "false", "rawMouseInput": "false", "advancedItemTooltips": "false",
}

# The game with JEI runs in another language on each target, so that all of them are seen in the real game
LANGUAGES = {
    "1.20.1-forge": "de_de", "1.20.1-fabric": "fr_fr", "1.21.1-neoforge": "en_us", "1.21.1-fabric": "es_es", "26.1.2-neoforge": "pt_br",
    "26.1.2-fabric": "ru_ru", "26.2-neoforge": "zh_cn", "26.2-fabric": "ja_jp", "26.3-neoforge": "de_de", "26.3-fabric": "en_us",
}

# --- the screen, keyboard and mouse ---------------------------------------------------------------


class Screen:
    """An Xvfb with a hand on its keyboard and mouse."""
    KEYS = {"shift": 0xFFE1, "escape": 0xFF1B, "f1": 0xFFBE, "f3": 0xFFC0, "page down": 0xFF56}

    def __init__(self):
        self.xvfb = subprocess.Popen(["Xvfb", DISPLAY, "-screen", "0", "1280x720x24", "-nolisten", "tcp"],
                                     stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        x11, self.xtst = ctypes.CDLL("libX11.so.6"), ctypes.CDLL("libXtst.so.6")
        x11.XOpenDisplay.restype = ctypes.c_void_p
        for _ in range(50):
            time.sleep(0.2)
            self.display = x11.XOpenDisplay(DISPLAY.encode())
            if self.display:
                break
        expect(self.display, "Xvfb doesn't start")
        self.display = ctypes.c_void_p(self.display)
        self.x11 = x11

    def _key(self, key, down):
        code = self.x11.XKeysymToKeycode(self.display, ctypes.c_ulong(self.KEYS.get(key) or ord(key)))
        self.xtst.XTestFakeKeyEvent(self.display, code, down, ctypes.c_ulong(0))
        self.x11.XFlush(self.display)

    def press(self, key, hold=0.15):
        self._key(key, 1)
        time.sleep(hold)
        self._key(key, 0)
        time.sleep(0.3)

    def button(self, button, down):
        self.xtst.XTestFakeButtonEvent(self.display, button, int(down), ctypes.c_ulong(0))
        self.x11.XFlush(self.display)

    def click(self, button=3, hold=0.15):
        for down in (True, False):
            self.button(button, down)
            time.sleep(hold)
        time.sleep(0.3)

    def move(self, x, y):
        self.xtst.XTestFakeMotionEvent(self.display, -1, x, y, ctypes.c_ulong(0))
        self.x11.XFlush(self.display)
        time.sleep(0.4)

    def hold(self, key):
        self._key(key, 1)
        time.sleep(0.3)

    def release(self, key):
        self._key(key, 0)
        time.sleep(0.3)

    def picture(self, file):
        subprocess.run(["import", "-display", DISPLAY, "-window", "root", str(file)], check=True)

    def close(self):
        self.xvfb.terminate()
        self.xvfb.wait(10)


# --- the game -------------------------------------------------------------------------------------


def gradle(target, task, folder, name, *more, display=False):
    # The client gets no keyboard of its own, so nothing here reads from ours
    env = dict(os.environ)
    if display:
        env.update(DISPLAY=DISPLAY, LIBGL_ALWAYS_SOFTWARE="1", SDL_VIDEO_FORCE_EGL="1", SDL_VIDEO_X11_FORCE_EGL="1",
                   SDL_AUDIODRIVER="dummy", ALSOFT_DRIVERS="null")
        env.pop("WAYLAND_DISPLAY", None)
    return Process(["./gradlew", "--console=plain", f"-Ptargets={target}", *more, f":{target}:{task}"], ROOT, folder, name, env)


class Process(Server):
    """Started from the root of the project, with its console saved elsewhere."""

    def __init__(self, command, cwd, folder, name, env):
        folder.mkdir(parents=True, exist_ok=True)
        self.folder, self.lines, self.answered = folder, [], threading.Condition()
        self.log = open(folder / f"console-{name}.txt", "w", encoding="utf-8")
        self.process = subprocess.Popen(command, cwd=cwd, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                        text=True, encoding="utf-8", errors="replace", env=env, start_new_session=True)
        RUNNING.append(self)
        threading.Thread(target=self._read, daemon=True).start()


def game_processes(folder):
    """The games that run in a folder. Gradle's daemon starts them, so they aren't our own children."""
    found = []
    for entry in Path("/proc").iterdir():
        try:
            if entry.name.isdigit() and Path(os.readlink(entry / "cwd")) == folder and b"java" in (entry / "cmdline").read_bytes().split(b"\0")[0]:
                found.append(int(entry.name))
        except OSError:
            pass
    return found


def write_options(target, run, language):
    run.mkdir(parents=True, exist_ok=True)
    (run / "options.txt").write_text("".join(f"{k}:{v}\n" for k, v in {**OPTIONS, "lang": language}.items()))
    if re.match(r"26.*-neoforge", target):
        # Create: Adapted takes its textures and sounds from the official jar
        assets = run / "config" / "create-adapted" / "external-assets"
        assets.mkdir(parents=True, exist_ok=True)
        jar = next(v for v in json.loads(get("https://api.modrinth.com/v2/project/create/version"))
                   if "6.0.10" in v["version_number"] and "1.21.1" in v["game_versions"])["files"][0]
        shutil.copy(fetch(jar["url"], jar["filename"]), assets)
    if target.endswith("neoforge"):
        config = run / "config" / "neoforge-client.toml"
        config.parent.mkdir(parents=True, exist_ok=True)
        text = config.read_text() if config.is_file() else ""
        text = re.sub(r"(?m)^\s*showLoadWarnings\s*=.*\n?", "", text)
        config.write_text("showLoadWarnings = false\n" + text)


class Game:
    def __init__(self, target, screen, jei_version=None):
        self.target, self.screen, self.jei_version = target, screen, jei_version
        self.modern = not target.startswith("1.20.1")
        self.run = ROOT / "versions" / target / "run"
        self.pictures = fresh(WORK / "pictures" / target)
        self.failed, self.passed = [], 0
        self.server = self.client = self.barrier = None

    def say(self, state, text):
        print(f"[{self.target}] {state} {text}", flush=True)

    def check(self, what, body, *args):
        try:
            result = body(*args)
        except Exception as error:
            if not isinstance(error, Failure):
                error = traceback.format_exc()
            self.failed.append(what)
            self.say("FAILED", f"{what}: {error}")
            try:
                self.shoot("failed-" + re.sub(r"\W+", "-", what))
            except Exception:
                pass
            return None
        self.passed += 1
        self.say("ok", what)
        return result

    # --- starting ---

    def start(self):
        logs = WORK / "consoles" / self.target
        folder = self.run / "server"
        shutil.rmtree(folder / "world", ignore_errors=True)
        write_eula(folder)
        server_properties(folder, PORT)
        self.before_start(folder)
        write_datapack(folder / "world", {"line": line(LINE_Z, self.modern), **self.scenes()})
        self.script = WORK / f"run-{self.target}.init.gradle.kts"
        self.script.write_text(INIT_SCRIPT)

        self.server = gradle(self.target, "runServer", logs, "server", "-I", str(self.script))
        self.server.ready()

    def join(self, name, language="en_us", *more):
        write_options(self.target, self.run, language)
        start = len(self.server.lines)
        self.client = gradle(self.target, "runClient", WORK / "consoles" / self.target, name, "-I", str(self.script), *more, display=True)

        def joined():
            expect(self.client.process.poll() is None, "The game stopped, see build/test/consoles")
            broken = next((line for line in self.client.lines if line and "Missing or unsupported mandatory dependencies" in line), None)
            if broken:
                raise RuntimeError(f"The game can't load its mods, see build/test/consoles: {broken}")
            return self.server.wait(r"(\w+) joined the game", start, limit=2)[1]
        end = time.time() + 900
        while True:
            try:
                self.player = joined()
                break
            except Failure:
                if self.client.process.poll() is not None or time.time() > end:
                    raise
        # The first picture that isn't the loading screen
        self.command("gamemode creative @a", "time set day", "weather clear")
        time.sleep(15)

    def before_start(self, folder):
        """Gives the server another setting than the client. Only Fabric 26.x has to be tested, the other loaders do this for us."""
        if re.match(r"26.*-fabric", self.target):
            (folder / "config").mkdir(exist_ok=True)
            (folder / "config" / f"{ID}.properties").write_text("blowing.maxTemperature=960\n")
            (self.run / "config" / f"{ID}.properties").unlink(missing_ok=True)

    def close_client(self):
        for pid in game_processes(self.run):
            os.kill(pid, 15)
        try:
            self.client.process.wait(60)
        except subprocess.TimeoutExpired:
            self.client.kill()

    def close(self):
        if self.client:
            self.close_client()
        if self.server:
            try:
                self.server.send("stop")
                self.server.process.wait(120)
            except (OSError, subprocess.TimeoutExpired):
                for pid in game_processes(self.run / "server"):
                    os.kill(pid, 9)
                self.server.kill()
        for process in filter(None, (self.client, self.server)):
            try:
                process.process.stdin.close()
            except OSError:
                pass  # it still had something to say to a program that is gone

    # --- what a player does ---

    def command(self, *commands):
        for command in commands:
            self.server.send(command)

    def stand(self, x, y, z, yaw, pitch, wait=1.0):
        """Puts the player's feet somewhere, on an invisible block."""
        below = f"{int(x // 1)} {int(y // 1) - 1} {int(z // 1)}"
        self.command(f"setblock {below} minecraft:barrier keep", f"tp {self.player} {x} {y} {z} {yaw} {pitch}")
        if self.barrier and self.barrier != below:
            self.command(f"execute if block {self.barrier} minecraft:barrier run setblock {self.barrier} minecraft:air")
        self.barrier = below
        time.sleep(wait)

    def look(self, feet, at, wait=1.0):
        """Stands somewhere and looks at a point."""
        dx, dy, dz = at[0] - feet[0], at[1] - feet[1] - 1.62, at[2] - feet[2]
        yaw, pitch = math.degrees(math.atan2(-dx, dz)), -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
        self.stand(*feet, round(yaw, 1), round(pitch, 1), wait)

    def shoot(self, name):
        file = self.pictures / f"{name}.png"
        self.screen.picture(file)
        return file

    def held(self):
        answer = self.server.ask(f"data get entity {self.player} SelectedItem",
                                 r"has the following entity data: (\{.*)|(Found no elements matching)")
        return item(snbt(answer[1])) if answer[1] else None

    def inventory(self):
        text = self.server.ask(f"data get entity {self.player} Inventory", r"has the following entity data: (\[.*)")[1]
        found = {}
        for stack_ in snbt(text):
            name, count, _ = item(stack_)
            found[name] = found.get(name, 0) + count
        return found

    def give(self, slot, name, count=1, temperature=None, stress=0.0, wall="normal", later=0):
        """Glass only starts to cool {later} ticks from now."""
        data = ""
        if temperature:
            heat = f'{{temperature:{temperature}f,stress:{stress}f,wall:"{wall}",time:{self.server.time() + later}L}}'
            data = f"[{ID}:glass_heat={heat}]" if self.modern else f"{{GlassHeat:{heat}}}"
        self.command(f"item replace entity {self.player} {slot} with {name}{data} {count}")

    def empty(self):
        self.command(f"clear {self.player}")
        time.sleep(0.5)

    # --- scenes ---

    def scenes(self):
        """Machines that stand still for the pictures, away from the line."""
        z = 20
        return {"scene": [
            *crucible(z), f"item replace block 0 {Y + 1} {z} container.0 with minecraft:sand 64",
            # a machine over a depot, for a gather that we put there ourselves
            f"setblock 6 {Y} {z} create:depot", *blower(6, z, 16, "globe_mold", self.modern),
            f"setblock 11 {Y} {z} {ID}:globe_lantern", f"setblock 13 {Y + 2} {z} minecraft:stone",
            f"setblock 13 {Y + 1} {z} {ID}:globe_lantern[hanging=true]",
            # a pool
            f"fill 18 {Y - 1} {z - 1} 20 {Y - 1} {z + 1} minecraft:stone", f"fill 18 {Y} {z - 1} 20 {Y} {z + 1} minecraft:stone",
            f"setblock 19 {Y} {z} minecraft:water",
            # a wall of glass bricks, with something behind it
            f"fill 24 {Y} {z} 27 {Y + 2} {z} {ID}:glass_bricks", f"fill 24 {Y} {z - 3} 25 {Y + 2} {z - 3} minecraft:bricks",
            f"setblock 27 {Y} {z - 2} minecraft:lantern", f"setblock 30 {Y} {z} {ID}:annealing_tunnel[axis=x]",
        ]}

    def play(self):
        server, screen = self.server, self.screen
        self.command("function lines:line", "function lines:scene")
        self.stand(9.5, Y + 4, LINE_Z + 9.5, 180, 25)
        self.take_pictures_of_line()

        def bottles():
            found = server.dropped((16, Y - 2, LINE_Z - 2, 6, 5, 4))
            expect(found == {"minecraft:glass_bottle": 10}, f"Expected 10 bottles, found {found}")
        self.check("the line from the README gives 10 bottles", until, bottles, 240)
        self.by_hand()
        self.goggles()
        self.items()
        self.more()

    def take_pictures_of_line(self):
        def glowing():
            on = [name for name, _, _ in on_belt(self.server.block((1, Y, LINE_Z)))]
            expect(f"{ID}:blown_bottle" in on, f"No blown glass on the belt: {on}")
        self.check("glass gets onto the belt and is blown", until, glowing, 120, 0.3)
        self.screen.press("f1")
        self.shoot("line")
        self.stand(5.5, Y + 2, LINE_Z + 4.5, 180, 25)
        self.shoot("line-hot-end")
        self.stand(6.5, Y + 1.2, LINE_Z + 2.5, 160, 40)
        for i in range(4):
            self.shoot(f"belt-glowing-{i}")
            time.sleep(0.8)
        self.stand(18.5, Y + 2, LINE_Z + 2.5, 135, 35)
        self.shoot("tunnel-end")
        self.screen.press("f1")

    def by_hand(self):
        server, screen, z = self.server, self.screen, 20
        self.empty()
        self.look((0.5, Y + 2, z + 2.5), (0.5, Y + 1.5, z + 0.5))

        def full():
            data = server.block((0, Y + 1, z))
            expect(item(data["Output"]) and data["Molten"] >= 15, "The crucible has no glass")
        self.check("the crucible melts sand", until, full, 180)
        screen.press("f1")
        self.shoot("crucible")
        screen.press("f1")

        def take():
            screen.click()
            time.sleep(0.5)
            held = self.held()
            expect(held and held[0] == f"{ID}:glass_gather" and held[2]["temperature"] > 1000, f"The hand holds {held}")
        self.look((0.5, Y, z + 3), (0.5, Y + 1.5, z + 1))
        self.check("a click with an empty hand takes a gather", take)
        self.stand(0.5, Y, z + 5.5, 0, 0)
        self.shoot("gather-in-hand")

        def throw():
            self.look((19.5, Y + 1, z + 1.6), (19.5, Y + 0.8, z + 0.4))
            screen.press("q")

            def broken():
                found = server.dropped((17, Y - 1, z - 2, 4, 6, 4))
                expect(found == {f"{ID}:cullet": 3}, f"In the water: {found}")
            until(broken, 20)
        self.check("a gather that is thrown in water becomes 3 cullet", throw)

        def swap():
            self.empty()
            self.look((6.5, Y, z + 3.5), (6.5, Y + 2.5, z + 1))
            self.give("weapon.mainhand", f"{ID}:bottle_mold")
            time.sleep(0.7)
            screen.click()
            time.sleep(0.5)
            mold = item(server.block((6, Y + 2, z))["Mold"])
            expect(mold and mold[0] == f"{ID}:bottle_mold", f"The machine has {mold}")
            expect(f"{ID}:globe_mold" in self.inventory(), f"The player has {self.inventory()}")
        self.command("gamemode survival @a")
        self.check("a click with a mold swaps it", swap)

        def walk():
            self.empty()
            self.stand(-8.5, Y, 40.5, 0, 0)
            self.give("hotbar.0", f"{ID}:blown_bottle", 2, 110, 0.0)
            self.give("hotbar.1", f"{ID}:blown_globe", 2, 110, 1.0)
            self.give("hotbar.2", f"{ID}:glass_gather", 1, 110)
            screen.hold("w")
            time.sleep(4)
            screen.release("w")

            def settled():
                found = self.inventory()
                expect(found == {"minecraft:glass_bottle": 2, f"{ID}:cullet": 5}, f"The player has {found}")
            until(settled, 90)
        self.check("glass cools and shatters while walking", walk)
        self.empty()
        self.give("weapon.mainhand", f"{ID}:blown_brick", 2, 900)
        time.sleep(1)
        self.shoot("brick-in-hand")
        self.command("gamemode creative @a")

    def goggles(self):
        server, z = self.server, 20
        self.empty()
        self.give("armor.head", "create:goggles")
        self.look((0.5, Y, z + 3.5), (0.5, Y + 1.5, z + 1), 2)
        self.shoot("goggles-crucible")
        self.look((6.5, Y, z + 3.5), (6.5, Y + 2.4, z + 1), 2)
        self.shoot("goggles-machine-before")

        def blow():
            now = server.time()
            heat = f'{{temperature:900f,stress:0f,wall:"solid",time:{now}L}}'
            data = f'components:{{"{ID}:glass_heat":{heat}}},count:1' if self.modern else f"tag:{{GlassHeat:{heat}}},Count:1b"
            server.send(f'summon item 6.5 {Y + 1.2} {z + 0.5} {{Item:{{id:"{ID}:glass_gather",{data}}}}}')

            def halfway():
                data = server.block((6, Y + 2, z))
                expect(data["Running"] and data["Ticks"] >= 14, f"Not blowing: {data}")
            until(halfway, 30, 0.05)
            # Without its motor it stops where it is
            server.send(f"setblock 6 {Y + 2} {z - 1} minecraft:air")
            time.sleep(1.5)
            self.shoot("goggles-machine-during")
            server.send(motor(6, Y + 2, z - 1, 16))

            def done():
                data = server.block((6, Y + 2, z))
                expect(not data["Running"] and data["LastOutcome"] == 1, f"Not done: {data}")
            until(done, 30)
            time.sleep(1)
            self.shoot("goggles-machine-after")
        self.check("the machine blows a gather on a depot", blow)
        self.look((11.5, Y, LINE_Z + 3.5), (11.5, Y + 1.5, LINE_Z + 1), 2)
        server.send(f"item replace block 0 {Y + 1} {LINE_Z} container.0 with minecraft:sand 1")

        def inside():
            belt_ = server.block((1, Y, LINE_Z)).get("Inventory", {}).get("Items", [])
            expect(any(10.4 < i["Pos"] < 11.1 for i in belt_), "No glass passes this tunnel")
        self.check("glass passes the tunnel", until, inside, 120, 0.1)
        self.shoot("goggles-tunnel")
        self.look((12.5, Y, z + 3.5), (12.5, Y + 1, z + 0.5))
        self.shoot("lanterns")
        self.screen.press("f1")
        self.look((26, Y, z + 4.5), (26, Y + 1.5, z + 0.5))
        self.shoot("glass-bricks")
        self.look((29, Y + 1, z + 3), (26.5, Y + 1.5, z + 0.5))
        self.shoot("glass-bricks-close")
        self.screen.press("f1")

    def items(self):
        """Tooltips and glass in the inventory."""
        self.command("gamemode survival @a")
        self.empty()
        self.give("armor.head", "create:goggles")
        self.stand(-8.5, Y, 40.5, 0, 0)
        shown = [("crucible_furnace", {}), ("blowing_machine", {}), ("annealing_tunnel", {}),
                 ("glass_gather", dict(temperature=1100)), ("blown_bottle", dict(temperature=700)), ("blown_globe", dict(temperature=480, stress=0.6)),
                 ("blown_brick", dict(temperature=700))]
        for slot, (name, heat) in enumerate(shown):
            self.give(f"hotbar.{slot}", f"{ID}:{name}", 1, **heat)
        for slot, name in enumerate(["glass_globe", "globe_lantern", "cullet", "slumped_glass", "bottle_mold", "globe_mold", "brick_mold", "glass_bricks"]):
            self.give(f"inventory.{slot}", f"{ID}:{name}", 1)
        time.sleep(0.5)
        self.screen.press("e")
        time.sleep(1)
        # The hotbar of a 176x166 window in the middle, at twice the size
        left, top = 640 - 176, 360 - 166
        self.screen.hold("shift")
        for slot, (name, _) in enumerate(shown):
            self.screen.move(left + 2 * (8 + 18 * slot + 8), top + 2 * (142 + 8))
            time.sleep(0.4)
            self.shoot(f"tooltip-{name}")
        self.screen.release("shift")
        self.screen.press("e")
        self.command("gamemode creative @a")

    def more(self):
        """Checks for things that came after 0.2.0."""
        server, z = self.server, 20

        def hold(name, count=1, **heat):
            self.command("gamemode survival @a")
            self.empty()
            self.give("weapon.mainhand", name, count, **heat)

        def wrench():
            hold("create:wrench")
            # High up, because the eyes of a sneaking player are lower
            self.look((30.5, Y, z + 3), (30.5, Y + 0.9, z + 1))
            self.screen.hold("shift")
            try:
                self.screen.click()
            finally:
                self.screen.release("shift")

            def picked_up():
                expect(not server.is_block((30, Y, z), f"{ID}:annealing_tunnel"), "The tunnel is still there")
                expect(self.inventory().get(f"{ID}:annealing_tunnel") == 1, f"The player has {self.inventory()}")
            until(picked_up, 10)
        self.check("a sneaking player picks up a tunnel with a wrench", wrench)

        def place():
            hold(f"{ID}:glass_bricks", 2)
            self.look((26.5, Y, z + 3), (26.5, Y + 0.5, z + 1))
            self.screen.click()
            until(lambda: expect(server.is_block((26, Y, z + 1), f"{ID}:glass_bricks"), "Nothing was placed"), 10)
            self.screen.button(1, True)
            try:
                until(lambda: expect(not server.is_block((26, Y, z + 1), f"{ID}:glass_bricks"), "It doesn't break"), 20, 0.05)
            finally:
                self.screen.button(1, False)

            def everything():
                lying = server.dropped((24, Y - 1, z - 1, 5, 4, 5)).get(f"{ID}:glass_bricks", 0)
                wall = sum(server.is_block((x, y, z), f"{ID}:glass_bricks") for x in range(24, 28) for y in range(Y, Y + 3))
                found = lying + self.inventory().get(f"{ID}:glass_bricks", 0) + wall
                expect(found == 2 + 12, f"There were 2 and a wall of 12, and now {found}")
            until(everything, 10)
        self.check("glass bricks can be placed, and drop themselves", place)

        # An arm between a crucible and two depots. It gets its power from a cogwheel next to it
        x = 36
        arm_at, rim, source, target = (x + 2, Y, z + 3), (x + 0.5, Y + 1.5, z + 1), (x + 2.5, Y + 0.8, z + 0.5), (x + 4.5, Y + 0.8, z + 0.5)

        def place_arm(picture, **points):
            """Create picks what an arm works with by clicks with the arm in hand, before it is placed."""
            wanted = sorted(mode for _, mode in points.values())
            for attempt in range(6):
                server.send("setblock %d %d %d minecraft:air" % arm_at)
                hold("create:mechanical_arm")
                time.sleep(0.5)
                for at, mode in points.values():
                    self.look((x + 2.5, Y + 1, z + 3.5), at)
                    # The first click makes a block something to take from, and the second one something to put things into
                    for _ in range(1 if mode == "take" else 2):
                        self.screen.click(hold=0.05)
                self.shoot(picture)
                expect(f"{ID}:glass_gather" not in self.inventory(), "A click with the arm also took a gather")
                self.look((x + 2.5, Y, z + 6), (x + 2.5, Y, z + 3.5))
                self.screen.click()
                until(lambda: expect(server.is_block(arm_at, "create:mechanical_arm"), "The arm wasn't placed"), 10)
                time.sleep(1)
                # A slow frame can make the game count a click twice, and a player would see that and try again
                got = {str(p["Type"]): str(p["Mode"]).lower() for p in server.block(arm_at).get("InteractionPoints", [])}
                if sorted(got.values()) == wanted and got.get(f"{ID}:crucible_furnace") == points["crucible"][1]:
                    return
            raise Failure(f"The arm has {got}")

        def arm():
            for command in [*crucible(z, x), f"setblock {x + 2} {Y} {z} create:depot", f"setblock {x + 4} {Y} {z} create:depot",
                            f"setblock {x + 3} {Y} {z + 3} create:cogwheel[axis=y]", f"setblock {x + 3} {Y - 1} {z + 3} create:creative_motor[facing=up]{{ScrollValue:64}}",
                            f"setblock {x + 2} {Y - 1} {z + 3} minecraft:stone"]:
                server.send(command)
            place_arm("arm-points", depot=(source, "take"), crucible=(rim, "deposit"))
            server.send(f"summon item {x + 2.5} {Y + 1.2} {z + 0.5} {{Item:{stack('minecraft:sand', 8, self.modern)}}}")

            def fed():
                data = server.block((x, Y + 1, z))
                expect(item(data["Input"]) or data["Molten"] > 0, f"The crucible has {data}")
            until(fed, 60)
            self.empty()
            self.give("armor.head", "create:goggles")
            self.look((x + 0.5, Y, z + 3.5), (x + 0.5, Y + 1.5, z + 1), 2)
            self.shoot("goggles-crucible-waiting")
        self.check("a player sets up an arm that fills a crucible", arm)

        def arm_takes():
            # The same place, but now from the crucible to the other depot
            until(lambda: expect(item(server.block((x, Y + 1, z))["Output"]), "The crucible has no gather yet"), 60)
            place_arm("arm-points-2", crucible=(rim, "take"), depot=(target, "deposit"))
            self.look((x + 2.5, Y + 2, z + 8), (x + 2.5, Y + 1, z + 1), 0)

            def carried():
                held = server.block(arm_at).get("HeldItem")
                there = str(server.block((x + 4, Y, z)))
                expect(held and "glass_gather" in str(held) or "glass_gather" in there, f"The arm holds {held}")
            until(carried, 90, 0.1)
            for i in range(4):
                self.shoot(f"arm-with-gather-{i}")
            until(lambda: expect("glass_gather" in str(server.block((x + 4, Y, z))), "The depot has no gather"), 60)
        self.check("an arm takes gathers out of a crucible", arm_takes)

        def smash():
            until(lambda: expect(server.block((0, Y + 1, z))["Molten"] == 21, "The crucible isn't full"), 120)
            self.empty()
            self.look((0.5, Y, z + 3), (0.5, Y + 1.5, z + 1))
            self.command("gamemode survival @a")
            self.give("weapon.mainhand", "minecraft:diamond_pickaxe")
            time.sleep(1)
            self.screen.button(1, True)
            try:
                until(lambda: expect(not server.is_block((0, Y + 1, z), f"{ID}:crucible_furnace"), "It doesn't break"), 30)
            finally:
                self.screen.button(1, False)

            def everything():
                found = server.dropped((-3, Y - 1, z - 3, 6, 6, 8))
                for name, count in self.inventory().items():
                    found[name] = found.get(name, 0) + count
                glass = found.get(f"{ID}:cullet", 0) + 3 * found.get(f"{ID}:glass_gather", 0)
                expect(glass == 24, f"24 cullet of glass were inside, and this came out: {found}")
            until(everything, 20)
            self.shoot("broken-crucible")
        self.check("a player who breaks a crucible gets its glass", smash)
        self.command("gamemode creative @a")

        if re.match(r"26.*-fabric", self.target):
            self.check("the game uses the settings of the server", self.client.wait, "Using the settings of this server", 0, 10)

    def jei(self):
        """What the machines do, in JEI, and the texts in another language. This game is closed again before the other one starts."""
        minecraft, _, loader = self.target.rpartition("-")
        version, language = self.jei_version or newest_version("jei", minecraft, loader)["version_number"], LANGUAGES[self.target]
        self.say("--", f"with JEI {version} in {language}")
        more = [f"-Pjei={version}"]
        if loader == "fabric":
            # JEI wants a newer one than we build with
            more += [f"-Pdeps.fabric_api={newest_version('fabric-api', minecraft, 'fabric')['version_number']}", f"-Pdeps.fabric_loader={fabric_meta('loader')}"]
        elif loader == "neoforge":
            more += [f"-Pdeps.neoforge={neoforge_with_jei(self.target)}"]
        if self.check("the game joins with JEI", self.join, "client-jei", language, *more) is None and self.failed:
            return
        self.command("gamemode survival @a")
        self.empty()
        self.stand(-8.5, Y, 40.5, 0, 0)
        # JEI shows recipes for R and uses for U
        # The first four have no tags, so JEI has nothing to open for them but our own pages
        pages = [("glass_gather", "r"), ("blown_globe", "r"), ("blown_globe", "u"), ("bottle_mold", "u"), ("cullet", "r"), ("slumped_glass", "r")]
        machines = ["crucible_furnace", "blowing_machine", "annealing_tunnel"]
        pages += [(name, "u") for name in machines]
        for slot, (name, _) in enumerate(pages):
            self.give(f"hotbar.{slot}", f"{ID}:{name}", temperature=900 if name in ("glass_gather", "blown_globe") else None, later=24000)
        self.give("inventory.0", "minecraft:spawner")
        time.sleep(1)
        self.screen.press("e")
        time.sleep(2)

        def hover(slot, row=142):
            self.screen.move(640 - 176 + 2 * (8 + 18 * slot + 8), 360 - 166 + 2 * (row + 8))
            time.sleep(0.5)

        # Some versions of JEI start with the tags of a block. Nothing is made from a spawner, so that is all it could show
        hover(0, 84)
        before = self.shoot("jei-before")
        for _ in range(3):
            self.screen.press("u")
            time.sleep(2)
            shows_tags = difference(before, self.shoot("jei-tags")) > 0.15
            if shows_tags:
                self.screen.press("escape")
                time.sleep(1)
                break
        before.unlink()
        self.say("--", "JEI shows tags" if shows_tags else "JEI shows no tags")

        def page(slot, name, key):
            hover(slot)

            def changes(press, least):
                before = self.shoot("jei-before")

                def changed():
                    share = difference(before, self.shoot(f"jei-{name}-{key}"))
                    expect(share > least, f"Nothing opens, only {share:.0%} of the screen changed")

                def pressed():
                    press()
                    until(changed, 6)
                try:
                    # A slow game can miss a key, and a player would press it again
                    until(pressed, 30)
                finally:
                    before.unlink()

            def next_category():
                self.screen.hold("shift")
                self.screen.press("page down")
                self.screen.release("shift")
            changes(lambda: self.screen.press(key), 0.15)
            if name in machines and shows_tags:
                # Without our pages there would be nothing after the tags
                changes(next_category, 0.03)
            time.sleep(1)
            self.shoot(f"jei-{name}-{key}")
            self.screen.press("escape")
            time.sleep(1)
        for slot, (name, key) in enumerate(pages):
            self.check(f"JEI has a page for {key.upper()} on {name}", page, slot, name, key)
        self.screen.hold("shift")
        for name in machines:
            hover(pages.index((name, "u")))
            self.shoot(f"{language}-tooltip-{name}")
        self.screen.release("shift")
        self.screen.press("e")
        self.check("the log with JEI is clean", self.no_complaints, self.client)
        self.empty()
        self.close_client()
        self.client = None

    def no_complaints(self, process):
        found = process.complaints()
        expect(not found, "The log complains:\n    " + "\n    ".join(found[:15]))


def difference(one, other):
    """The share of the middle of two pictures that isn't the same."""
    a, b = (Image.open(file).convert("L").crop((320, 60, 960, 660)) for file in (one, other))
    changed = ImageChops.difference(a, b).histogram()
    return sum(changed[16:]) / sum(changed)


def sheet(game):
    """All pictures on one page."""
    files = sorted(str(p) for p in game.pictures.glob("*.png"))
    if files:
        subprocess.run(["montage", "-label", "%t", *files, "-tile", "4x", "-geometry", "640x360+4+4",
                        str(game.pictures.parent / f"{game.target}.png")], check=False)


def test(target, jei_version=None):
    screen, began = Screen(), time.time()
    game = Game(target, screen, jei_version)
    try:
        if game.check("the server starts", game.start) is None and game.failed:
            return game
        game.jei()
        if jei_version:
            return game
        if game.client:
            game.close_client()
        failed = len(game.failed)
        if game.check("the game joins a server", game.join, "client") is None and len(game.failed) > failed:
            return game
        game.play()
        if re.match(r"26.*-fabric", target):
            game.server.send("stop")
            game.check("the game goes back to its own settings", game.client.wait, "Back to our own settings", 0, 60)
        game.check("the server's log is clean", game.no_complaints, game.server)
        game.check("the game's log is clean", game.no_complaints, game.client)
    except Exception:
        game.failed.append("a crash")
        game.say("FAILED", traceback.format_exc())
        game.shoot("crash")
    finally:
        game.close()
        screen.close()
        sheet(game)
        game.say("==", f"{game.passed} ok, {len(game.failed)} failed, {time.time() - began:.0f} s")
    return game


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true")
    parser.add_argument("--only", default=",".join(TARGETS))
    parser.add_argument("--jei", help="only test the pages in JEI, with this version instead of the newest one")
    options = parser.parse_args()
    if not options.accept_eula:
        sys.exit("Read https://aka.ms/MinecraftEULA and add --accept-eula if you accept it.")
    chosen = options.only.split(",")
    if unknown := [t for t in chosen if t not in TARGETS]:
        sys.exit(f"Unknown: {', '.join(unknown)}. Pick from {', '.join(TARGETS)}")
    games = [test(target, options.jei) for target in chosen]
    failed = [f"{g.target}: {what}" for g in games for what in g.failed]
    print(f"\n{sum(g.passed for g in games)} checks passed on {len(games)} targets, {len(failed)} failed.")
    print("\n".join(failed))
    sys.exit(bool(failed))


if __name__ == "__main__":
    main()
