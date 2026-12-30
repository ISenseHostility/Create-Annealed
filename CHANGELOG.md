# Changelog

The publish workflow uses the part under the current `mod.version` as the changelog on CurseForge.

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
