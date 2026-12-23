# PAR-WORLD-57 run notes (headless Paper 1.21.11 + vanilla 1.21.11 client)

Observations only; no verdict. Same run as PAR-WORLD-55: the setup commands, the cache layout, the log counts and the
world history are in `docs/verification/PAR-WORLD-55/notes.md`. Run dir `/tmp/claude-0/s/732827633090/scratchpad/run-w58`,
game dir `/tmp/claude-0/s/732827633090/scratchpad/game-w58`, server port 25655 (RCON 25665), pack port 8263, display :77.
Jar: `/tmp/claude-0/s/732827633090/scratchpad/jar/TerraFirmaPlugin-0.1.0-SNAPSHOT.jar` (not rebuilt here). Fresh world of the
second start (the priming-start world was deleted).

Harness facts used here:
- `/tfp debug block` and `/tfp debug place` are typed in chat (`xdotool`, helper `/tmp/claude-0/s/732827633090/scratchpad/chat.sh`),
  not sent over RCON. Replies are in `game-w58/logs/latest.log` as `[System] [CHAT]` lines.
- `tfp time set dayLength disabled` freezes the day; `weather clear` does not stop TFC rain.
- A bot inside terrain or in water sees a dark or blue frame; a far teleport shows sky or black chunks for 30 to 60 s.
- Killed once by suffocation after a far teleport to y 72 at the lowlands spot (`You Died`); respawned by clicking Respawn.

## Commands (this directory's images)

```
python3 spikes/client/rcon.py 25665 "tp Bot 2528.5 164 768.5 90 10"     # highlands, yaw 90
python3 spikes/client/rcon.py 25665 "tp Bot 1280.5 75 2624.5 270 10"    # salt marsh, yaw 270
python3 spikes/client/rcon.py 25665 "tp Bot 1280.5 75 2624.5 180 60"    # salt marsh, pitch 60
python3 spikes/client/rcon.py 25665 "tp Bot 2528.5 166 768.5 200 30"    # highlands, looking down
python3 spikes/client/rcon.py 25665 "tp Bot 2528.5 164 768.5 0 10"      # highlands, yaw 0
spikes/client/shot.sh <png> :77
```

## Screenshot files (this directory)

| File | What it shows |
|---|---|
| `01-loose-rocks-salt-marsh.png` | Salt marsh (`tp Bot 1280.5 75 2624.5 180 60`), yellow-brown sand-like ground with grey rock pieces (loose-rock style, three flat pieces and a rounded pile) inside a thin hitbox outline (the targeted entity-style hitbox). Textured, no magenta. Rain. Near the salt marsh locate point; the TFC block id was not read from a `debug block` reply. |
| `03-highlands-cliff-stone.png` | Highlands at 2528.5 164 768.5, yaw 90, pitch 10 (`w58-highlands-d`). Grey stone cliff with snow-capped ledges and a snow-covered slope to the right. Snow falling. No boulder identified. |
| `04-soil-row-duff-clay-path-muddy-roots.png` | Soil blocks placed by chat at the test room (see "Soil blocks" below), viewed from the ground at y 67 (`tp Bot 1956.5 72 1879.5 0 40`; the bot stood at y 67). Three large brown blocks: a reddish-brown block (clay-duff-like), a darker brown block, and an orange-brown textured block at right. The four soil types are not clearly separated in this frame; the cubes are full-size (not flat). Identity not confirmed. |

Each file was opened with Read.
Removed from this directory: a highlands frame that showed sky and snow only.

## Step-by-step

### Step 1: fresh world; loose rocks, small ore indicators, shore groundcover, boulders in highlands

- Loose rocks: seen on the salt marsh shore (`01-loose-rocks-salt-marsh.png`), not near spawn. Spawn was not checked.
  The `tfp debug block` on the rock pieces was not obtained (the aimed block in the hitbox outline was not read).
- The earlier run's loose-rock check near the test room (`tp Bot -640.5 70 2232.5 180 45`) was not repeated: the test room of this run is
  at 1952 70 1888.
- Small ore indicators above a vein: not searched (no vein located).
- Shore groundcover: the salt marsh shore carried the loose-rock pieces above; the groundcover models were not identified separately.
- Boulders in highlands: `locate biome tfp:highlands` (console) → `[2528, 87, 768]`. Frames at yaw 0, 90, 200 and pitch 10 to 30
  showed stone cliffs and snow (`03-highlands-cliff-stone.png`). No boulder identified in any frame.
- Cave floor (step 3): not attempted; no cave located.

### Step 2: moved from PAR-WORLD-09: loose rocks and indicators in a fresh world

- Partly covered by step 1: loose rocks visible at the salt marsh; indicators not found.

### Step 3: cave floor with an air floor below y 60

- Not attempted.

### Step 4 (PAR-WORLD-42): duff, clay duff, grass path, muddy roots in a row

Soil blocks (chat, `/tfp debug place`, the bot standing at z-3 with pitch 45, yaw 0, creative). Placement replies:

- `tfp:duff/alfisol` → `1954 67 1881`
- `tfp:clay_duff/alfisol` → `1955 67 1881`
- `tfp:grass_path/alfisol` → `1956 67 1881`
- `tfp:muddy_roots/alfisol[axis=x]` → `1957 67 1881`
- `tfp:muddy_roots/alfisol[axis=y]` → `1957 67 1882`
- `tfp:muddy_roots/alfisol[axis=z]` → `1957 70 1884`

Earlier in the same run, a first attempt with a mis-parsed teleport aimed at the highlands and placed the same six ids at
`2528 165 770` (stray blocks in the highlands; not captured in a frame).

- Not done: GUI scale 2 (needs an options change and a relaunch), a clean overview of the six blocks, walking onto the grass path (the 1/16-lower check).
- The row is partly visible in `04-soil-row-duff-clay-path-muddy-roots.png`; the axes of the muddy roots are not identified.

## Summary of what was not captured

- Small ore indicators above a vein, cave floors, shore groundcover as separate models, boulders in highlands (none identified).
- A `debug block` reply with `tfp:rock/loose/<rock>[count=n]`.
- GUI scale 2 and the grass-path walk for the soil blocks.
- Visible thermometer: see `docs/verification/PAR-WORLD-55/notes.md`.
