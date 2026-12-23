# PAR-MECH-27 verdict: trip hammer on an anvil in game

2026-12-23, Paper 1.21.11 build 132, vanilla 1.21.11 client (headless). Trip hammer facing east, bronze anvil in front of it,
oak bladed axle above on a creative motor, bronze hammer put in by right click, hot bronze ingot with the rod plan.
`trip-hammer.jpg`: the layout; the forging screen before (cursor 80), after one strike (68); the layout after the run.

| Step | Result |
|---|---|
| place the hammer, put a bronze hammer in | PASS (survival: the hammer leaves the hand) |
| motor at 3.75 rpm: the trip hammer works the ingot | PASS: work 80, then 68 (14 s), 58 (30 s), and the third light hit at the target completes the rod (45 s); TFC's forced completion |
| motor turned the wrong way | PASS: the trip hammer breaks and its bronze hammer drops |
| the broken trip hammer drops its own block | FAILED in game (only the hammer dropped); fixed in `TripHammerService` after this run, covered by `TripHammerMockBukkitTest`, not re-run in game |
| hit sound | not checked (the headless client has no audio) |
| swinging hammer head | not drawn (ledger row of PAR-MECH-27) |
