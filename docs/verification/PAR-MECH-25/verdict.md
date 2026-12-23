# PAR-MECH-25 verdict: crankshaft drives a bellows into a charcoal forge (PAR-MECH-21)

2026-12-23, Paper 1.21.11 build 132, vanilla 1.21.11 client (headless). Setup: creative motor (axis z), two axles, crankshaft facing
east, steel rod shaft, bellows two blocks east of the base, charcoal forge one ahead of and below the bellows, set in a stone floor.
The forge was placed with `/tfp debug place`, fuelled with dropped charcoal and lit with `/tfp debug charcoalforge`. The bellows was
placed with `/tfp debug place` facing east, because a bellows placed by hand always faces north (PAR-METAL-30).

| Step | Result |
|---|---|
| crankshaft placed looking north, rod grows the shaft east | PASS |
| `/tfp debug rotation` at motor step 8 | PASS: crankshaft listed at 30.00 rpm, 4 blocks |
| the forge's air rises with no click on the bellows | PASS: air 560-600, forge to 1950 C, heat level 7 (`forge-heated.jpg`) |
| axle broken: the pushes stop | PASS: air 600, 500 after 2 s, 140 after 17 s, 0 after 37 s with the forge still lit |
| shaft mined: drops a steel rod, base stays | PASS |
| base mined: drops the crankshaft, the shaft goes with it | PASS |
| blow sound about every 0.8 s | not checked (the headless client has no audio) |
| water wheel as the source | not run (the item allows the creative motor) |
