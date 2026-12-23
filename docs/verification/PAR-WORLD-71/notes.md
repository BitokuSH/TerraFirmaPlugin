# PAR-WORLD-71 run notes (headless Paper 1.21.11 + vanilla 1.21.11 client)

Observations only; no verdict. Run on 2026-12-23 (server log times 07:00 to 07:08 UTC) with the prebuilt jar
`/tmp/claude-0/s/732827633090/scratchpad/jar/TerraFirmaPlugin-0.1.0-SNAPSHOT.jar` (not rebuilt here; no gradle, no datagen).
Run dir `/tmp/claude-0/s/732827633090/scratchpad/run-p71` (server logs in `run-p71/logs/`), game dir
`/tmp/claude-0/s/732827633090/scratchpad/game-p71`. Server port 25655 (RCON 25665), pack port 8263, display :77.
Setup as in `docs/verification/PAR-WORLD-55/notes.md` and `docs/testing/headless.md`.

## Commands (in order)

```
S=/tmp/claude-0/s/732827633090/scratchpad; R=$S/run-p71; JAR=$S/jar/TerraFirmaPlugin-0.1.0-SNAPSHOT.jar
cd /home/user/TerraFirmaPlugin
PACK_PORT=8263 TFP_WORLD=1 spikes/client/server.sh paper 1.21.11 $R 25655 $JAR > $R.log 2>&1   # priming start
# "Done (66.3s)" at 07:00:06, "Generated resource pack in 5213ms" at 07:00:19
spikes/client/stop.sh $R 25655                                    # -> "stopped"
rm -rf $R/world $R/world_nether $R/world_the_end
PACK_PORT=8263 spikes/client/server.sh paper 1.21.11 $R 25655 > $R.log2 2>&1   # second start, fresh world
# "Done (44.364s)" at 07:01:17; CraftEngine "Successfully uploaded resource pack" at 07:01:38
MCCLIENT_CACHE=$S/mcclient-cache spikes/client/session.sh 1.21.11 25655 $S/game-p71 :77   # "joined after 42x3s", "pack applied after 1x3s", exit 0
python3 spikes/client/rcon.py 25665 "op Bot"                     # Made Bot a server operator
python3 spikes/client/rcon.py 25665 "gamemode creative Bot"       # Set Bot's game mode to Creative Mode
python3 spikes/client/rcon.py 25665 "time set 6000"               # Set the time to 6000
python3 spikes/client/rcon.py 25665 "weather clear"               # Set the weather to clear
python3 spikes/client/rcon.py 25665 "tfp time set dayLength disabled"
python3 spikes/client/rcon.py 25665 "locate biome tfp:lowlands"   # [608, 76, -688] (160 blocks away)
python3 spikes/client/rcon.py 25665 "tp Bot 608.5 110 -687.5 0 0"  # then sleep 35 s; Bot Pos [608.5, 82.08, -687.5]
```

The chat helper (`chat.sh`) was not used; all commands went through RCON.

## Log counts (`grep -ci`, case-insensitive, second start `run-p71/logs/latest.log`)

| Pattern | Count |
|---|---|
| `Cannot allocate` | 0 |
| `maximum capacity` | 0 |
| `missing model` | 0 |
| `missing texture` | 0 |

No matching lines, so no samples. For comparison, PAR-WORLD-55's second start (`run-w58`) had 130 `Cannot allocate` lines.
The `consider increase` text (the rest of that CraftEngine warning) also has 0 matches here.
The CraftEngine solid pool line in this run reads `1289 states, 0 used by other packs, 250 needed by level-2 (264 allocated)`,
and `Visual profile level-2 ... fits: 1039 solid state(s) free` (PAR-WORLD-55 second start: 1019 free).
Other warnings in this log (not counted here): `Model 'tfp:block/metal/chain/...' cannot find parent model
'assets/minecraft/models/block/chain.json'` in the priming start (07:00:22), the `[EULA]` flag line on every start.

## Screenshots (this directory)

Full frames were 1280x720 from the display; each was opened with Read. Frames that were sky only, or that showed the wrong
place, were retaken (the sky-only and in-canopy-by-mistake frames are not kept). The chat line of the RCON command echo
(bottom left) is cut off by the crop height.

| File | What it shows | Bot position and view |
|---|---|---|
| `01-forest-outside-west-edge.png` | Lowlands forest seen from its west edge, on the ground outside the lowlands biome (`execute ... if biome` probe: x 552 not lowlands, x 580 and 608 lowlands). Dense leaf canopy in the upper and middle part, tree trunks and flowering plants on the ground in the left gap, sky between the crowns. HUD top left: "June 1, 1000 (Early Summer)", 6.4 C. | `tp Bot 552.5 100 -687.5 270 5`, Bot Pos y 78 after the fall. Crop of the 1280x720 frame, resized to 960 px wide. |
| `02-forest-under-canopy-look-up.png` | From the forest floor looking straight up (pitch -75): leaf canopy on both sides and above, a gap of sky and clouds with the sun in the middle. HUD: 8.3 C. | `tp Bot 592.5 100 -687.5 0 -75`, Bot Pos y 67 after the fall. Crop, resized to 960 px wide. |
| `03-hotbar-oak-leaves-x4.png` | Hotbar slot 1 with the oak leaves item, count 4 (`4` in the corner). | After `ce item give Bot tfp:wood/leaves/oak 4`. Crop of the hotbar, 380x64 px. |

Notes on the give: the RCON reply was `Gave 4 tfp:wood/leaves/oak to Bot`; `data get entity Bot Inventory` showed the stack in
slot 0 with `count: 4`, `minecraft:item_model: "tfp:wood/leaves/oak"`, `minecraft:custom_data` with `craftengine:id`, and
`id: "minecraft:paper"` (the base item id, as CraftEngine reports it).

## Not done or not as asked

- Creative flight did not toggle (two `xdotool key space` presses in the window did not start flying; `abilities` kept
  `flying: 0b`, `mayfly: 1b`). The "outside" view was therefore taken from the ground at the forest's west edge, not from
  the air.
- "Forest from outside" is close (about 30 blocks from the nearest lowlands tree); no wider view was taken.
- Rain: `weather clear` was set, the bot's HUD showed no weather text in the frames kept. Not checked further.
- The second `tp` and screenshot pairs that were retaken (for example the first "under canopy" frame at 1 y above ground that
  showed only sky) are not kept.
