# PAR-MECH-19 verdict (PAR-MECH-12 in-game check)

Date 2026-11-25, HEAD 14fd4e2 plus the PAR-MECH-24 content fix, Paper 1.21.11, vanilla 1.21.11 client.
Setup of PAR-MECH-16 at speed step 8.

| Criterion | Result | Evidence |
|---|---|---|
| the axles are drawn as shafts, in a network at 30 rpm | PASS: the x line and the z axle are drawn (line-overview in docs/verification/PAR-MECH-16) | |
| the shaft turns | PASS qualitatively: eight consecutive screenshots of the z axle seen end-on show it at eight different angles | z-axle-frames-end-on.png |
| a quarter turn in 10 ticks, opposite hands either side of the gearbox, step 0 stops them, relog sees them turning, break removes the display | NOT MEASURED: screenshots are not tick-aligned (about 0.3 s apart) so rate and hand cannot be read from them; step 0, relog and break not run | |
| 26.3 client/server | NOT RUN | |

Verdict: partial. The spinning display works; speed, hand and 26.x stay Pending in-game check (a tick-accurate capture needs a frame recorder
or a debug readout of the display's rotation).

## 2026-12-23: full run (supersedes the partial verdict above)

In-game check of PAR-MECH-12. Paper 1.21.11 build 132 and Paper 26.3 build 277, each with its vanilla client (headless, software
rendering), bot placing and hammering by right-click, motor at step 8.

Method: end-on view of a free shaft end, `tick rate 2`, one screenshot per second (= 2 ticks), angle between consecutive frames by
rotating one crop onto the next (correlation 0.97-0.99). The x line has no free end with the gearbox in place, so its frames were
taken after breaking the gearbox and the east axle. An extra axle on a hammered east face of the gearbox was added to the item's setup.

| Criterion | 1.21.11 | 26.3 |
|---|---|---|
| 30 rpm (18 degrees per 2 ticks) | PASS: x +17.9, east -18.0, z +18.5 (means, clockwise positive) | PASS: x +18, east -18, z +18 (long run of 44 steps: 43 at 17-19, one at 10) |
| opposite hands either side of the gearbox | PASS: west line clockwise, east axle counter-clockwise, as seen from the east; matches `/tfp debug rotation` (hand east / west) and TFC's renderer sign | PASS |
| step 0 stops them where they are | PASS: 6 frames identical | PASS: 6 frames identical |
| a relog sees them already turning | PASS | PASS |
| a broken axle loses its display | PASS | PASS |

Frames: `frames-1.21.11.png`, `frames-26.3.png` (rows: x line, east axle, z axle, east axle after a relog; 10 frames each). Stop and
break states: `states-1.21.11.jpg`, `states-26.3.jpg`.

Notes:
- The first 26.3 capture after a teleport and tick-rate change had short first steps (12 and 6.5 degrees); the long run had one
  10 degree step. Not seen at the later segment boundaries, so not taken as a shaft defect.
- 26.3 does not boot with the current jar (PAR-DATA-25). The 26.3 run used a test-only copy of the jar with the trim materials
  removed and `display.background` dropped from non-root advancements. Neither touches the rotation code or the axle pack content.
- 26.3 client in this container needs the packages `libegl1`, `libegl-mesa0` and `mesa-vulkan-drivers`.
- Step 8 to 0 and back takes 8 instant clicks (`xdotool click`); a held click can repeat and step twice.
