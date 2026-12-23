# PAR-MECH-23 verdict: bladed axle in game (PAR-MECH-20)

2026-12-23, Paper 1.21.11 build 132, vanilla 1.21.11 client (headless), GUI scale 2.

| Step | Result |
|---|---|
| oak axle + steel ingot in the 2x2 grid gives `tfp:wood/bladed_axle/oak` | PASS (shapeless) |
| placed by item between two axles on a creative motor, step 8 | PASS |
| `/tfp debug rotation` lists it at 30.00 rpm in the line | PASS (4 blocks) |
| the blade turns with the shaft; at rest it stands still | PASS: `rest-turning-crafted.jpg` (top left at rest; top right and bottom left are two turning frames) |
| mined in survival with a steel axe: drops itself, the display goes | PASS: `broken.jpg` |
