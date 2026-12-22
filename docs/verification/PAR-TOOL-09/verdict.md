# PAR-TOOL-09 in-game check: pass

- Date: 2026-12-22. Code: this item's commit, built on `8eee5c2` (rebased before the push).
- Server: Paper 1.21.11 build 133, CraftEngine 26.9.2, BetterModel 3.5.1, BetterHud 2.2.0-SNAPSHOT-449, PacketEvents 2.14.0.
  Client: vanilla 1.21.11 under Xvfb, driven with xdotool. GUI scale 2 only.
- Steps: copper chisel in the main hand, copper hammer in the off hand, survival; raw granite placed on a stone platform.
  Right click, sneak + F, right click, sneak + F; a second raw granite, right click.

| Criterion | Result |
|---|---|
| Raw granite becomes smooth granite, then a slab | pass (`sequence.png` 1, 2, 4) |
| Sneak + F shows the next mode on the action bar | pass (`sequence.png` 3, 5) |
| The other slab goes to the player; damage 1 per use (0, 1, 2 read over RCON) | pass (4) |
| Stair mode: stairs that face the player's direction | pass (6) |
| The mode survives a rejoin and a server restart | pass (stair mode was kept) |

Found and fixed here: the chiseled slab and stairs were black until the next light update in the chunk
(`before-relight.png`: hand-placed slab right, chiseled stairs in the middle). `ChiselRelight` sends the chunk again once the
server's light reached the block.

Not checked in game: a collapse started by a chisel use, the corner stair shapes, Folia, 26.x.
