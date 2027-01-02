# Changelog

The publish workflow uses the part under the current `mod.version` as the changelog on CurseForge.

## 0.6.0

- **JEI shows what the machines do.** With [JEI](https://www.curseforge.com/minecraft/mc-mods/jei) installed, it has pages for melting, glassblowing and annealing: what goes in, what comes out, and which temperature and speed it takes. Press U on a mold or a machine, or R on anything made of glass. Newer versions of JEI open the tags of a block first, and our page is on the next tab. The numbers follow the settings of your server. Cullet and Slumped Glass explain what went wrong. JEI stays optional.
- **The mod now speaks seven more languages:** German, Spanish, French, Brazilian Portuguese, Russian, Simplified Chinese and Japanese. Nobody who speaks them has checked the translations yet, so please [report](https://github.com/ISenseHostility/Create-Annealed/issues) what sounds wrong.
- Hot glass in the creative menu no longer claims to have normal walls, because it wasn't blown yet.

## 0.5.0

Update the server and the players together.

- **Mechanical Arms work with the Crucible Furnace.** Hold the arm and right-click the crucible: one click to take gathers from it, two clicks to put sand or broken glass into it. Gathers keep cooling in the arm's hand, so spin it fast.
- **Goggles show what is waiting to melt in a Crucible Furnace,** so you can see why it doesn't take anything else.

## 0.4.0

The server and the players have to update together, because there are new blocks and items.

- **Glass Bricks, a clear block to build with.** Craft a Brick Mold from iron sheets and a brick, and put it in a Blowing Machine. The rest of the line stays as it is: one sand gives 1, 2 or 3 Glass Bricks, depending on the walls. You can mine them with anything, and they drop themselves.
- **Create's Wrench picks up a Crucible Furnace and an Annealing Tunnel** when you sneak and right-click, as it already did with the Blowing Machine. Glass and sand that were in a crucible drop next to it.

## 0.3.0

- **Breaking a Crucible Furnace no longer loses the molten glass inside.** It comes out as cullet, which melts into just as much glass again. A gather that was ready to be taken comes out too.
- **Goggles tell the truth about an Annealing Tunnel.** They showed hidden stress that wasn't there, sometimes even in red. The glass itself was always fine.
- **Comparators can read the machines.** Next to a Crucible Furnace, a Redstone Comparator shows how full it is. Next to a Blowing Machine it shows how the last gather arrived: 5 too cold, 10 just right, 15 too hot. That way a line can ring a bell when something is wrong.
- **Fabric 26.x: players now get the settings from the server,** as they already did on the other versions. Goggles and tooltips show the server's numbers, and your own settings come back when you leave. The server and the players both need 0.3.0 for this.

## 0.2.0

The first public release.

- **Hot glass that cools as it travels.** Melt sand in the Crucible Furnace, shape it with the Blowing Machine and take the stress out in the Annealing Tunnel.
- Glass bottles and glass globes, with thinner walls and more items from each gather when the machine runs faster.
- The Globe Lantern, which stands or hangs.
- Engineer's Goggles show temperatures, how the last gather arrived, and hidden stress.
- Slumped and broken glass can be melted again.
- For Minecraft 1.20.1, 1.21.1 and 26.x, all with long-term support, on NeoForge and Fabric, and on Forge for 1.20.1.
