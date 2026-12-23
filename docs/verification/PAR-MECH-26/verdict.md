# PAR-MECH-26 verdict: crankshaft moving parts in game

2026-12-23, Paper 1.21.11 build 132, vanilla 1.21.11 client, the PAR-MECH-25 layout at 30 rpm, `tick rate 2`, one frame a second.
`wheel-and-stroke-frames.jpg`: rows 1-2 from the west (6 frames), rows 3-4 from the south (6 frames).

| Step | Result |
|---|---|
| the wheel turns with the axle | PASS: about the axle's axis (z), clockwise seen from the south as the axle. The item text says "facing axis"; TFC's renderer turns about its local X after the facing yaw, which is the axle's axis, so the port matches TFC |
| the arm and slider follow the stroke | PASS: the arm's end moves with the wheel, the slider stays on the shaft's line |
| axle stub toward the connected axle | drawn; not told apart from the neighbouring axle in these views |
| outlines | PAR-MECH-28 |
