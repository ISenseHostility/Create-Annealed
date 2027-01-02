<div align="center">

<img src="branding/banner.gif" alt="Create: Annealed. A pixel-art glass line: white-hot gathers leave the crucible, get blown into bottles and cool down on the belt" width="100%">

<img src="branding/badge-lts.png" alt="LTS for Minecraft 1.20.1, 1.21.1 and 26.x" height="30">
<img src="branding/badge-loader-neoforge.png" alt="NeoForge" height="30">
<img src="branding/badge-loader-forge.png" alt="Forge" height="30">
<img src="branding/badge-loader-fabric.png" alt="Fabric" height="30">
<a href="LICENSE"><img src="branding/badge-license.png" alt="MIT license" height="30"></a>

### A glassworks addon for Create, where the belt is part of the recipe

Hot glass cools down while it travels. Where you put a machine, how fast the belt runs<br>and how long the line is decide what comes out at the end.

</div>

<h2><img src="branding/header-how-it-works.gif" alt="How it works" height="66"></h2>

1. **Melt** sand or broken glass in a Crucible Furnace. It hands out white-hot *gathers*, and from that moment they cool.
2. **Blow** a gather into a mold while it is in the working range. Too hot and it slumps, too cold and it cracks.
3. **Anneal** the result in a tunnel. Glass that cools through 540 to 440°C in open air picks up *hidden stress*. It looks perfect, and then shatters in your pocket.

<img src="branding/heat-scale.gif" alt="Heat scale: too runny above 950°, blow it between 950° and 700°, soft down to 540°, strain range from 540° to 440°, set below 440°" width="100%">

Nothing is lost for good: slumped and shattered glass goes straight back into the crucible. Put on **Engineer's Goggles** to see temperatures, how the last gather arrived, and the stress that nobody else can see.

<h2><img src="branding/header-machines.gif" alt="The machines" height="66"></h2>

<table>
<tr>
<td width="160"><img src="branding/crucible-furnace.gif" alt="Crucible Furnace" width="144"></td>
<td><b>Crucible Furnace</b><br>Sits on a Blaze Burner and melts sand, red sand and broken glass. Gives out a gather every 4 seconds at about 1100°C, or 1300°C when superheated. Funnels, chutes, Mechanical Arms and bare hands can all take one. If you break it, the molten glass inside comes out as cullet, ready to be melted again.</td>
</tr>
<tr>
<td><img src="branding/blowing-machine.gif" alt="Blowing Machine" width="144"></td>
<td><b>Blowing Machine</b><br>Goes two blocks above a belt or depot, like a Mechanical Press. Right-click it with a Bottle Mold, a Globe Mold or a Brick Mold. Spin it faster for thinner walls: more items from each gather, but far less room for error.</td>
</tr>
<tr>
<td><img src="branding/annealing-tunnel.gif" alt="Annealing Tunnel" width="144"></td>
<td><b>Annealing Tunnel</b><br>Covers the belt and cools glass slowly enough that no stress builds up. Glass has to go in above 540°C and stay in until it is below 440°C, so make the tunnel long or the belt slow.</td>
</tr>
<tr>
<td><img src="branding/globe-lantern.gif" alt="Globe Lantern" width="144"></td>
<td><b>Globe Lantern</b><br>Your first product: a glass globe with a warm light inside. It can stand or hang.</td>
</tr>
<tr>
<td><img src="branding/glass-bricks.png" alt="Glass Bricks" width="144"></td>
<td><b>Glass Bricks</b><br>Blow a gather with a Brick Mold and anneal it, and you get clear building blocks: one to three from each sand, depending on the walls. You can mine them with anything, and they drop themselves.</td>
</tr>
</table>

Made a mistake? Sneak and right-click a machine with Create's Wrench to pick it up.

With [JEI](https://www.curseforge.com/minecraft/mc-mods/jei) installed, press <kbd>U</kbd> on a mold or a machine, or <kbd>R</kbd> on glass, to see what goes in, what comes out, and which temperature and speed it takes. Newer versions of JEI open the tags of a block first, and our page is on the next tab. JEI is optional, and needs to be at least 15.20 on 1.20.1, 19.21 on 1.21.1, 29.5 on 26.1.2, 30.2 on 26.2 or 31.14 on 26.3.

The mod is in English, German, Spanish, French, Brazilian Portuguese, Russian, Simplified Chinese and Japanese. Found a mistake in a translation? The texts are in [`src/main/resources/assets/create_annealed/lang`](src/main/resources/assets/create_annealed/lang).

<h2><img src="branding/header-first-line.gif" alt="Your first line" height="66"></h2>

One straight row with a belt that is 17 blocks long and runs at **16 RPM**:

| Belt block | What goes there |
|:---:|---|
| before 1 | A fuelled Blaze Burner with a **Crucible Furnace** on top |
| 1 | An Andesite Funnel on the side of the crucible, above the belt |
| 4 | A **Blowing Machine** two blocks above the belt, at 32 RPM, with a Bottle Mold |
| 8 to 16 | An **Annealing Tunnel** on top of the belt |
| 17 | The end of the belt, where finished glass bottles drop off |

Put sand into the crucible. Every sand turns into two bottles. This exact line is one of the automated tests, so it works on every version below.

<details>
<summary><b>Planning your own line</b></summary>
<br>

The speed of the Blowing Machine sets how thin the walls are:

| Machine speed | Walls | Items per gather | Coldest gather it takes |
|---|---|:---:|:---:|
| below 32 RPM | thick | 1 | 700°C |
| from 32 RPM | normal | 2 | 775°C |
| from 128 RPM | thin | 3 | 850°C |

Distances in blocks, for a belt at 16 RPM (32 RPM in brackets):

| Walls | Crucible to Blowing Machine | Shortest tunnel |
|---|:---:|:---:|
| thick | 2 to 6 (4 to 12) | 8 (16) |
| normal | 2 to 4 (4 to 9) | 6 (11) |
| thin | 2 to 3 (4 to 7) | 4 (8) |

The tunnel has to start before the glass is below 540°C, so begin it a few blocks early.

A Mechanical Arm can fill the crucible and carry gathers away. Hold the arm and right-click the crucible: one click to take gathers from it, two clicks to put sand into it. Then pick the other end the same way and place the arm. Gathers cool down in its hand too, so spin the arm fast and put the Blowing Machine close to where it drops them.

A Redstone Comparator can keep an eye on the line for you:

| Comparator next to | What the signal means |
|---|---|
| Crucible Furnace | How full it is, from 0 (empty) to 15 (8 gathers) |
| Blowing Machine | How the last gather arrived: 5 too cold, 10 just right, 15 too hot. 0 before the first one |

Glass keeps cooling while its chunk is unloaded, but the belt stands still. A few pieces can be cullet when you come back to a line that you left running.

</details>

<h2><img src="branding/header-versions.gif" alt="Versions and LTS" height="66"></h2>

<div align="center"><img src="branding/lts-versions.gif" alt="Long-term support: 1.20.1 on Forge, NeoForge and Fabric. 1.21.1 on NeoForge and Fabric. 26.x on NeoForge and Fabric" width="90%"></div>

**1.20.1, 1.21.1 and 26.x are all LTS (long-term support) versions.** They are built from the same source, get the same features and fixes at the same time, and none of them is dropped because a newer Minecraft came out.

| Minecraft | Support | Loader | Create that you need | That Create is |
|---|:---:|---|---|---|
| **1.20.1** | LTS | Forge, NeoForge | [Create](https://www.curseforge.com/minecraft/mc-mods/create) 6.0.8 or newer | official |
| **1.20.1** | LTS | Fabric | [Create Fabric](https://modrinth.com/mod/create-fabric) 6.0.8.1 or newer | official |
| **1.21.1** | LTS | NeoForge | [Create](https://www.curseforge.com/minecraft/mc-mods/create) 6.0.10 or newer | official |
| **1.21.1** | LTS | Fabric | [Create Refabricated](https://github.com/The-Refabricators/Create) 6.0.0 or newer | unofficial |
| **26.1.2, 26.2, 26.3** | LTS | NeoForge | [Create: Adapted](https://www.curseforge.com/minecraft/mc-mods/create-adapted) 6.0.11-adapted-1.31 or newer | unofficial, experimental |
| **26.1.2, 26.2, 26.3** | LTS | Fabric | [Create Fly](https://modrinth.com/mod/create-fly) 6.0.9-1 or newer | unofficial, beta on 26.2 and 26.3 |

Create: Adapted also needs the official Create 6.0.10 jar for 1.21.1 as a source for its textures and sounds. It isn't a normal mod file, so follow the steps on its page.

**Why is there no Forge build after 1.20.1?** Create moved from Forge to NeoForge, so on newer versions there is no Create for Forge that an addon could add to.

**What does "unofficial" mean?** The Create team hasn't released Create for 26.x yet, nor for Fabric on 1.21.1. Those builds rely on community ports, which can have bugs of their own. Please don't report those to the Create team.

<h2><img src="branding/header-install.gif" alt="Installing" height="66"></h2>

1. Install the loader and the version of Create from the table above. On Fabric you also need [Fabric API](https://modrinth.com/mod/fabric-api).
2. Put the jar that matches **both** your Minecraft version and your loader into `mods`. The name tells you which one it is: `create-annealed-0.6.0+1.21.1-neoforge.jar`.
3. In multiplayer, the server and every player need the mod.

<h2><img src="branding/header-config.gif" alt="Tuning" height="66"></h2>

Cooling speed, working range, furnace heat and stress tolerance can all be changed:

- **Most versions:** `config/create_annealed-server.toml`. Clients get the values from the server.
- **Forge and NeoForge 1.20.1:** the same file, but in the world folder under `serverconfig/`.
- **NeoForge 26.3:** `config/create_annealed-synced.toml`.
- **Fabric 26.x:** `config/create_annealed.properties`. Clients get the values from the server here too, if both have 0.3.0 or newer.

<h2><img src="branding/header-building.gif" alt="Building" height="66"></h2>

One source tree for every version, with [Stonecutter](https://stonecutter.kikugie.dev/) for the parts that differ. You need JDK 25 to run Gradle, and JDK 17 and 21 for the older versions.

```bash
# everything, jars end up in build/jars
./gradlew collectJar
# only one version, much faster
./gradlew -Ptargets=1.20.1-forge :1.20.1-forge:build
# play it
./gradlew :1.21.1-neoforge:runClient
# the same with a version of JEI
./gradlew -Pjei=19.76.1.484 :1.21.1-neoforge:runClient
# the tests, which build real lines in a headless server
./gradlew :1.21.1-neoforge:runGameTestServer
# the finished jars on real servers, and the real game without a screen
python3 tools/test_jars.py --accept-eula --only 1.21.1-neoforge
python3 tools/client_test.py --accept-eula --only 1.21.1-neoforge
# only the pages in JEI, with an older version of it
python3 tools/client_test.py --accept-eula --only 1.21.1-neoforge --jei 19.21.0.247
```

| Folder | What is in it |
|---|---|
| `versions/<target>/gradle.properties` | Dependencies of one Minecraft version and loader |
| `src/main/java/…/heat` | How glass cools. Every balance number is in `GlassTuning` |
| `src/main/java/…/compat` | The pages for JEI |
| `src/main/java/…/platform` | The little that is different on each loader |
| `src/main/resources` | Recipes, models and tags, written for 1.21.1. `AdaptResources` converts them for the rest |
| `tools` | Tests that run the finished jars and the real game |

**Publishing to CurseForge** happens on GitHub, under **Actions → Publish to CurseForge → Run workflow**. It builds the jars and uploads each one with its version, loaders and required mods filled in. Raise `mod.version` and add that version to [`CHANGELOG.md`](CHANGELOG.md) first. The repository needs a secret `CURSEFORGE_TOKEN` and a variable `CURSEFORGE_PROJECT_ID`.

<h2><img src="branding/header-license.gif" alt="License" height="66"></h2>

[MIT](LICENSE), code and artwork alike. Use it, change it, put it in your modpack. No need to ask.

<sub>Create: Annealed is a fan-made addon. It isn't made or endorsed by the Create team or by Mojang.</sub>

<img src="branding/footer.gif" alt="" width="100%">
