# PAR-MECH-22 verdict: power loom in game

2026-12-23, Paper 1.21.11 build 132, vanilla 1.21.11 client (headless). Setup: loom on stone, facing east, one oak axle on its
south face, a creative motor behind it; every block placed by right-click. Times are from the last yarn click to the cloth in the
inventory, polled with one empty-hand click a second.

| Step | Result |
|---|---|
| loom placed, axle into its sink face, motor at step 8 | PASS: `/tfp debug rotation` 30.00 rpm on the axle (`setup.jpg`) |
| 16 `tfp:wool_yarn`, one per click (the recipe's count; the item text says 8, TFC's recipe is 16) | PASS |
| weaves by itself; `tfp:wool_cloth` taken with an empty hand | PASS: 24.6 s at 30 rpm (16 steps of 30 ticks = 24 s) |
| speed | PASS: 33.8 s at 7.5 rpm (a push each quarter turn = 40 ticks, 16 x 40 = 32 s + 1 s) |
| axle broken mid-weave | PASS: no cloth 45 s later |
| axle placed again | PASS: weaving resumes with its progress (8 s before the break, 17.3 s after) |
| server restart mid-weave | PASS: the cloth was in the loom 70 s after the rejoin with no click before. In a first run with polling it took 37 s after the rejoin, longer than expected; not explained |
| sneaking takes the yarn back | PASS |
| floor broken | the loom becomes air and the yarn drops. The loom item itself does not drop (TFC drops it): PAR-INFRA-68 |
| weave sound | not checked (the headless client has no audio) |
| cloth strips and moving bar (TFC `PowerLoomBlockEntityRenderer`) | not drawn (`loom-with-yarn.jpg`): ledger divergence, PAR-MECH-30 |
