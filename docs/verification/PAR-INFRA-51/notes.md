# PAR-INFRA-51 in-game notes (headless Paper 1.21.11 + vanilla 1.21.11 client)

Observations only; no verdict. Run on 2026-12-23 (server log 07:30 to 07:42 UTC) with the jar
`/tmp/claude-0/s/732827633090/scratchpad/jar/TerraFirmaPlugin-0.1.0-SNAPSHOT.jar` (not rebuilt; no gradle, no datagen).
Run dir `/tmp/claude-0/s/732827633090/scratchpad/run-p71` (second-start world of PAR-WORLD-71), client dir
`/tmp/claude-0/s/732827633090/scratchpad/game-p71`, server port 25655 (RCON 25665), pack port 8263, display :77.
Frame recordings and extracted frames: `/tmp/claude-0/s/732827633090/scratchpad/rec71/` (`*.mp4`, `*-frames/f001.png`...).

Not done: the 26.x half of every step (no 26.x server or client was started in this session).

## Commands

```
S=/tmp/claude-0/s/732827633090/scratchpad; R=$S/run-p71; JAR=$S/jar/TerraFirmaPlugin-0.1.0-SNAPSHOT.jar
cd /home/user/TerraFirmaPlugin
PACK_PORT=8263 spikes/client/server.sh paper 1.21.11 $R 25655 $JAR > $R.log3 2>&1 &   # "Done (39.358s)" 07:30:46
MCCLIENT_CACHE=$S/mcclient-cache spikes/client/session.sh 1.21.11 25655 $S/game-p71 :77  # joined after 30x3s, pack applied after 1x3s
P="python3 spikes/client/rcon.py 25665"
$P "op Bot"; $P "gamemode creative Bot"; $P "time set noon"; $P "weather clear"; $P "tfp time set dayLength disabled"
# platform: stone y=130 x,z -10..10 (after a fill from y=145 so the chunks load); smooth_quartz wall z=-7, y 131..136
$P "fill -10 131 -7 10 136 -7 smooth_quartz"; $P "fill -10 130 -10 10 130 10 stone"
$P "item replace entity Bot hotbar.0 with minecraft:snow"          # held item (later hotbar.1 cobblestone, hotbar.2 iron_hoe)
# row at y=131 on the platform: glass marker, then Bot looks at it and types the debug command
$P "setblock -4 131 -5 glass"; $P "setblock 0 131 -5 glass"; $P "setblock 4 131 -5 glass"; $P "setblock 8 131 -5 glass"
$P "tp Bot -3.5 131 -2.5 180 17"; bash $S/chat.sh "/tfp debug place tfp:charcoal_forge[heat_level=0]"   # log: Placed ... at world -4 131 -5
bash $S/chat.sh "/tfp debug place tfp:quern[has_handstone=true]"    # Placed at world 0 131 -5
bash $S/chat.sh "/tfp debug place tfp:grill"                        # Placed at world 4 131 -5
bash $S/chat.sh "/tfp debug place tfp:bellows[facing=north]"        # Placed at world 8 131 -5
# one capture (clip.sh: ffmpeg x11grab :77, 1280x720, 20 fps, 2.6 s; xdotool click 3 at 0.5 s; frames with fps=20)
$P "tp Bot -3.5 131 -2.5 180 22"; $S/rec71/clip.sh forge-snow   # 52 frames
$P "tp Bot 0.5 131 -2.5 180 22";  $S/rec71/clip.sh quern-snow
$P "tp Bot 4.5 131 -2.5 180 22";  $S/rec71/clip.sh grill-snow
$P "tp Bot -3.5 131 -2.5 180 22"; $S/rec71/clip.sh forge-cobble  # slot 2 selected with key 2 (hotbar.1 = cobblestone)
$P "tp Bot 8.5 131 -2.5 180 22";  $S/rec71/clip.sh bellows-hoe   # slot 3 selected with key 3 (hotbar.2 = iron_hoe)
spikes/client/stop.sh $R 25655     # "stopped"; client killed by its own client.pid
```

Log lines (server `run-p71/logs/latest.log`, client chat echo): `Placed tfp:charcoal_forge[heat_level=0] at world -4 131 -5.`,
`Placed tfp:quern[has_handstone=true] at world 0 131 -5.`, `Placed tfp:grill at world 4 131 -5.`,
`Placed tfp:bellows[facing=north] at world 8 131 -5.`

## Observations per step (1.21.11)

Held item: vanilla `minecraft:snow` in the selected slot (client shows the snow layer in the right hand). Bot stood at
x = block x + 0.5, y 131, z -2.5, yaw 180, pitch 22 (the spec's pitch from 2 blocks), aimed at the top face.

| Clip | Target | What the 52 frames (20 fps, 2.6 s) show |
|---|---|---|
| forge-snow | charcoal_forge[heat_level=0] | f001 to f019: the forge stays a dark block with its outline; no white snow block on or above it. The held snow item shows its swing from about f018. f020 onward: the Charcoal Forge screen is open (the click was taken by the server's use handler). |
| quern-snow | quern[has_handstone=true] | f001 to f024 checked: grey quern with handstone, unchanged, no white snow block, outline unchanged. Held snow swing from about f018. |
| grill-snow | grill | f001 to f024 checked: grill unchanged, no white snow block. Held snow swing from about f019. |
| forge-cobble | charcoal_forge, held cobblestone | f001 to f015: forge unchanged, no cobblestone on or above it. f016 to f019: a tall box outline appears above the forge (not identified; it is not in f001 to f015). f020 to f024: Charcoal Forge screen open. An advancement toast ("Stone Age") is visible top left in f001 to f019. |
| bellows-hoe | bellows[facing=north], held iron_hoe | f001 to f020: bellows model unchanged, outline unchanged, no other block seen on it. f021 to f024: a second, lower outline box and a blue and green surface below the bellows base are visible (not identified from the frames). No composter shape seen. The hoe result (till) was not otherwise observed. |

Crop sheets (eight frames per clip, centre crop 480x400 at +400+200, half size, colour-reduced) in this folder:
`forge-snow-frames-sheet.png`, `quern-snow-frames-sheet.png`, `grill-snow-frames-sheet.png`,
`forge-cobble-frames-sheet.png`, `bellows-hoe-frames-sheet.png`. Frames numbered f001 f004 f008 f012 f016 f018 f020 f022.

## Limits and not done

- No 26.x run (the hoe-on-bellows check is documented for 26.x in the item; only the 1.21.11 frames above exist).
- Client frame rate was not measured during the clips. An F3 read-out earlier in the session (other scene) showed 4 fps, so
  20 fps capture may repeat frames; the snow flash lasts 50 to 150 ms and can fall between frames.
- The block-item ghost (cobblestone on the forge) was observed for 15 frames with no ghost; the GUI opened on the click.
- The hoe clip is 1.21.11 only. The bellows was placed with `debug place` at the glass spot; no separate dirt_path block was set up
  beside it, and the till result of the hoe was not checked in the frames.
