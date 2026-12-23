# PAR-INFRA-53 in-game notes (partial; headless Paper 1.21.11 + vanilla 1.21.11 client)

Observations only; no verdict. Run on 2026-12-23 (07:30 to 07:42 UTC), same server and client as PAR-INFRA-51
(`docs/verification/PAR-INFRA-51/notes.md` has the start-up commands). Run dir
`/tmp/claude-0/s/732827633090/scratchpad/run-p71`, port 25655, display :77. Server stopped with `stop.sh`; the client was
killed by its own `game-p71/client.pid` (3594). 26.x was not run. Most steps of the item are NOT done (see the end).

## Commands used

```
P="python3 spikes/client/rcon.py 25665"
# platform and markers as in PAR-INFRA-51; glass markers on the row z=3 at x -8,-6,-4,-2,0,2,4
for x in -8 -6 -4 -2 0 2 4; do $P "setblock $x 131 3 glass"; done
$P "tp Bot <x>.5 131 5.5 180 17"; bash $S/chat.sh "/tfp debug place <state>"   # one per class, Bot looks at the marker
$P "tp Bot -8.5 131 3.5 180 35"; sleep 5; spikes/client/shot.sh <png> :77; xdotool key F1; sleep 1.5; spikes/client/shot.sh <png> :77; xdotool key F1
```

## What `/tfp debug place` did (server log lines)

| Class | Command | Log reply | Where |
|---|---|---|---|
| grill | `tfp:grill` | `Placed tfp:grill at world 4 131 -5.` | on the row (PAR-INFRA-51) |
| pot | `tfp:pot` | `Placed tfp:pot at world -9 130 0.` | y 130, inside the platform stone |
| loose rock, count 1 | `tfp:rock/loose/granite[count=1]` | `Placed ... at world -7 130 0.` | y 130 |
| charcoal pile, 3 layers | `tfp:charcoal_pile[layers=3]` | `Placed ... at world -5 130 0.` | y 130 |
| barrel | `tfp:barrel[facing=north]` | `tfp:barrel is not a loaded custom block.` | not placed |
| large vessel | `tfp:ceramic/large_vessel` | `Placed ... at world 0 131 3.` | on the row z=3 |
| crucible | `tfp:crucible` | `Placed ... at world 2 131 3.` | on the row z=3 |
| tool rack | `tfp:tool_rack` | `tfp:tool_rack is not a loaded custom block.` | not placed |

The three y 130 placements (pot, loose rock, charcoal pile) did not land on the glass markers (the markers are at y 131, z 3);
the reason was not found. They replaced platform stone. In the overview they show as dark recesses in the stone, and no
block model of them is identified in the frames.

## Outline screenshots (F1 pairs: `*-f1-on.png` with the outline, `*-f1-off.png` with the HUD hidden)

Crops are in this folder:
- `outline-pot-rock-charcoal-vessel-crucible.png`: five pairs (pot, rock count 1, charcoal layers 3, vessel, crucible), each
  pair on then off, Bot at (x+0.5, 131, z+3.5) or (0.5 / 2.5, 131, 7), yaw 180, pitch 35. For pot, rock and charcoal the
  crosshair hit the platform stone in front of them, so the outline drawn is the stone's, not the block's.
- `outline-vessel-crucible-closer.png`: the vessel and crucible again with Bot at z 4.6 (pitch 35): vessel on = a thin
  outline over the top edge, off = none; crucible on and off look the same at this crop.
- `row-overview-from-south.png`: half-size view of the row from Bot at (-4.5, 132, 8.5), yaw 180, pitch 25.

## Not done

- Outline comparison for the grill and pot against the hitbox-carriers report, and for the other classes.
- Stand height (`data get entity Bot Pos[1]`) and the survival walk-through (no-collision classes).
- Break tests and drop checks for any class.
- Loose rocks counts 2 and 3, small ore, groundcover (SMALL, MEDIUM, FLAT, PIXEL_HIGH), charcoal pile layers 1 to 8 except 3,
  composter stages: not placed (no ids checked, or not run).
- Barrel (not a loaded block), large vessel seal and heavy_core checks, crucible GUI, tool rack (not loaded), shelf (not
  attempted), placed items, gesture negatives, seal toggles.
- The 20 fps frame capture of any of the above.
