# PAR-WORLD-55 run notes (headless Paper 1.21.11 + vanilla 1.21.11 client)

Observations only; no verdict. Run on 2026-12-23 with the prebuilt jar
`/tmp/claude-0/s/732827633090/scratchpad/jar/TerraFirmaPlugin-0.1.0-SNAPSHOT.jar` (built 2026-12-23 04:46, not rebuilt here).
Run dir `/tmp/claude-0/s/732827633090/scratchpad/run-w58` (its `logs/` holds the server logs), game dir
`/tmp/claude-0/s/732827633090/scratchpad/game-w58`. Server port 25655 (RCON 25665), pack port 8263, display :77.
Fresh world: the priming-start world was deleted before the second start. The same run also covers PAR-WORLD-57 (see
`docs/verification/PAR-WORLD-57/notes.md`).

## Commands (in order)

```
S=/tmp/claude-0/s/732827633090/scratchpad; R=$S/run-w58; JAR=$S/jar/TerraFirmaPlugin-0.1.0-SNAPSHOT.jar
cd /home/user/TerraFirmaPlugin
PACK_PORT=8263 TFP_WORLD=1 spikes/client/server.sh paper 1.21.11 $R 25655 $JAR > $R.log 2>&1 &   # priming start
# wait for "Done (" and "Generated resource pack" in $R/logs/latest.log
spikes/client/stop.sh $R 25655                                  # -> "stopped"
rm -rf $R/world $R/world_nether $R/world_the_end
PACK_PORT=8263 spikes/client/server.sh paper 1.21.11 $R 25655 > $R.log2 2>&1 &   # second start, fresh world
MCCLIENT_CACHE=$S/mcclient-cache spikes/client/session.sh 1.21.11 25655 $S/game-w58 :77   # "joined after 54x3s", "pack applied after 1x3s", exit 0
python3 spikes/client/rcon.py 25665 "op Bot" ; ... "gamemode creative Bot" ; "tfp time set dayLength disabled"
python3 spikes/client/rcon.py 25665 "locate biome tfp:lowlands"    # [1952, 87, 1888]
python3 spikes/client/rcon.py 25665 "locate biome tfp:salt_marsh"  # [1280, 87, 2624]
python3 spikes/client/rcon.py 25665 "locate biome tfp:highlands"   # [2528, 87, 768]
spikes/client/shot.sh <png> :77
spikes/client/testroom.sh 25665 1952 70 1888                    # room at the lowlands spot
# block placement: typed in chat with spikes/client/... helper $S/chat.sh "/tfp debug place <id>" (replies in game-w58/logs/latest.log)
```

Chunk surfaces from `tfp debug chunk`: lowlands (1952, 1888) y 70; salt marsh (1280, 2624) y 64; highlands (2528, 768) y 164.

## Screenshot files (this directory)

| File | What it shows |
|---|---|
| `01-lowlands-trees-canopy.png` | Lowlands trees seen from the ground (`tp Bot 1952.5 70 1888.5 200 0`). Trunks dark, canopy blocks pale grey-blue speckled texture; rain is falling. No magenta/black missing-texture blocks in frame. |
| `02-lowlands-plants-and-crops.png` | Same spot, pitch 12. Rose plants (`tfp:plant/rose[age=1,half=upper]`, confirmed by `tfp debug block` at 1954 68 1882), tall grass, trunks and canopy. Rain. |
| `03-test-row-fallen-leaves-sapling.png` | Test row at x 1945..1952, z about 1891 (`tp Bot 1949.5 71 1894.5 180 30`, HUD hidden with F1). Grey-speckled block (a fallen-leaves or leaves-type block, not identified), dark green flat slab (fallen leaves), potted sapling at right, a bush of persistent oak leaves at top. Some placed cells lie at y 68..70, see "Placement" below. |
| `04-sapling-and-potted-sapling.png` | Sapling and potted sapling inside the test room (`tp Bot 1952.5 75 1893.5 180 45`). Both render with leaf/plant textures (no magenta). The dark trapezoid around them is the test room's leaves/shadow, not identified. |
| `05-salt-marsh-plants-and-mud.png` | Salt marsh (`tp Bot 1280.5 75 2624.5 0 20`, Bot reported at y 64). Dark mud, tall green plants with pale tips. Rain. No mangrove in frame. |
| `06-salt-marsh-wood-blocks.png` | Salt marsh, yaw 90. Tall brown bark-textured blocks (textured, not magenta), possibly logs or stumps; not identified with `debug block`. |
| `07-grass-floor-hitbox-outline.png` | Test room near 1950 1883 (`tp Bot 1950.5 72 1886.5 180 30`, after the chunks settled). The aimed block (`tfp debug block` in chat) was `minecraft:grass_block` at 1950 70 1883; the outline is that cell. The thermometer and barley placed at 1950 70 1880 and 1950 67 1881 are not in this frame. |
| `08-twig-and-wood-row-hud.png` | Crop of the full frame `w58-row-hud.png` (same position as 03, HUD on). The crop does not include the HUD. Shows the row with the bush of persistent oak leaves at top, a grey-speckled block (leaves or twig, not identified) and a dark slab. The placed twigs/logs are not identified in this crop. |

Each file was opened with Read. Frames with chunk-load gaps (black patches) or sky only were retaken or dropped; the highlands
sky-only crop was removed from PAR-WORLD-57.

## Log counts (server logs; `grep -ci`, case-insensitive)

Files: `$R/logs/latest.log` (second start, `Done (` at 04:50:03), `$R/logs/2026-12-23-1.log.gz` (priming start, `Done (` at 04:48:20).

| Pattern | Priming start | Second start (latest.log) |
|---|---|---|
| `maximum capacity` | 0 | 0 |
| `cannot allocate` | 8674 | 130 |
| `missing model` | 0 | 0 |
| `missing texture` | 0 | 0 |

Samples (second start; the same lines in the priming start, 04:48:19 onward, have the same form):
```
[04:49:43] [Server thread/WARN]: [CraftEngine] [1] blocks.tfp:wood/chest/oak.states - Cannot allocate enough real block states. Consider increase the number of server-side blocks in config.yml
[04:49:43] [Server thread/WARN]: [CraftEngine] [2] blocks.tfp:wood/trapped_chest/oak.states - Cannot allocate enough real block states. Consider increase the number of server-side blocks in config.yml
[04:49:43] [Server thread/WARN]: [CraftEngine] [1] blocks.tfp:wood/log/aspen.states - Cannot allocate enough real block states. Consider increase the number of server-side blocks in config.yml
```
Second-start families: `wood/sluice` 40, `wood/chest` 34, `wood/trapped_chest` 32, `drying_bricks` 16, `wood/log` 2 (aspen), `wood/wood` 2,
`wood/stripped_wood` 2, `thatch` 2. Zero `twig` lines in the second start (the twig placements below succeeded).
The CraftEngine solid pool line reads `1289 states` (`Visual profile level-2 ... 1019 solid state(s) free`).

## Placement and results

- Test row (chat, `/tfp debug place`), all accepted, in this order: `tfp:wood/sapling/oak` (1952 70 1891), `potted_sapling/oak`
  (1952 70 1890), `fallen_leaves/oak[layers=1..8]` (layers 1 at 1952 70 1889; layers 2..8 all reported at 1952 68 1887 or 1888,
  so later placements replaced earlier cells, not one row), `twig/oak` (1952 68 1887), `log/oak` (1945 58 1892), `log/maple`
  (1946 70 1891), `leaves/oak` (1948 70 1891), `leaves/mangrove` (1948 70 1891, replaced the oak leaves), `twig/maple` (1949 70 1891),
  `twig/birch` (1950 70 1891), `twig/mangrove` (1951 70 1891), `sapling/birch` (1952 69 1890).
- Twigs: `tfp:wood/twig/oak` was REFUSED in the earlier run (PAR-WORLD-55 step 2, capacity 126 of `tripwire`). In this run it was
  accepted (1943 74 1885, 1948 70 1884). Walk-through test needed a clean floor, see below.
- `tfp:thermometer` (item id from `id_map.json`, the TFC id `tfc:thermometer`; there is no `tfp:instrument thermometer`) was accepted by
  `/tfp debug place tfp:thermometer` at 1950 70 1880. It is not visible in any saved frame.
- `tfp:crop/barley[age=7]` accepted at 1950 67 1881. Not visible in a saved frame.
- Placements at the aimed position landed at different heights (y 58..74). Several replaced the grass cells of the test room, so the
  room floor has holes at x 1945..1952, z 1887..1891 (the bot fell to y 60 when it walked north at x 1949.5 from z 1893.5).
- Stray placements in highlands at 2528 165 770 (the first soil attempt aimed at the wrong spot): duff, clay duff, grass path,
  muddy roots (three axes). Not captured in a frame.

## Walk-through (collision)

- Test 1 (survival, `gamemode survival Bot`, `xdotool keydown w` for 2.5 s, `data get entity Bot Pos` before and after): from 1949.5 71 1893.5
  the bot ended at 1949.5 60 1890.3 (fell through the holed floor). Not a collision result.
- Test 2 (walk over the placed twig at 1943 74 1885): the bot ended at 1943.5 59.7 1891.5, outside the test room (natural terrain).
  Not a collision result.
- Test 3 (short walk across the twig at 1948 70 1884, from 1948.5 71 1878.5, 1.5 s): the bot went from z 1878.5 to 1878.7 and stopped.
  Cause not identified (possibly the bot's position or the key focus; not checked).
- Result: the walk-through check is NOT done; the floor was not clean enough and the three runs gave no usable collision result.

## Other observations

- `tfp debug block` at 1954 68 1882 (lowlands rose area) -> `tfp:plant/rose[age=1,half=upper]`.
- `tfp debug block` at 1950 70 1883 -> `minecraft:grass_block[snowy=false]`, `custom: none`.
- Mangroves: not found. The salt marsh locate point and the views at yaw 0, 90, 180, 270 did not show mangrove trees or roots.
- Dead forest: not identified. The lowlands trees look grey-blue textured; no biome label was checked.
- Weather: rain in the lowlands, salt marsh and test room in spite of `weather clear` (TFC weather).
- Account check: the client log has an `InvalidCredentialsException: Status: 401` (authlib, offline-mode login). Not related to the plugin.
- The client was stopped with `kill` on `game-w58/client.pid` (pid 7539); the server with `spikes/client/stop.sh`.

## Not captured or not done

- Mangrove and dead forest in their biomes: not found.
- Walk-through with no collision: not done cleanly (see above).
- Visible thermometer and barley: placed, not seen in a saved frame.
- Fallen leaves stack and twig in one tidy row: placements overlapped (see above).
- Leaf decay (step 3): not attempted in this run.
