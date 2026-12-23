# PAR-MECH-30 verdict: power loom visuals

2026-12-23, Paper 1.21.11 build 132, vanilla 1.21.11 client (headless). Power loom, oak axle, creative motor.
`yarn.jpg`: empty, 8 yarn, 16 yarn (motor stopped). `weaving-frames.jpg`: from above, motor at 30 rpm.

| Step | Result |
|---|---|
| bars, shuttle bar and shaft inside the frame | PASS |
| yarn put in shows and widens | PASS |
| the motor runs: the bars, shuttle and weft move, the cloth grows | PASS (frames) |
| the finished cloth shows; taken, only shaft and bars stay | PASS (display entities counted) |
| the loom broken: no display left | PASS |
| smoothness of the motion | not judged: one pose per 10 ticks with client interpolation, seen only as stills |
