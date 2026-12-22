# PAR-MECH-04 verdict (run by PAR-MECH-18)

Date 2026-12-22, HEAD e971959 plus the off-hand fix, Paper 1.21.11 build 133, vanilla 1.21.11 client (Xvfb), CraftEngine 26.9.2.

| Step | Result | Evidence |
|---|---|---|
| axle (axis x) at y130; white, red, lattice and rustic blades used on it; 35 s; `/tfp debug rotation` | PASS after the fix below: windmill at 5.54 rpm, 4 blades drawn | windmill.jpg |
| a stone block 3 below in its plane | PASS: 0.00 rpm | (debug chat) |

Defect found and fixed: the vanilla client sends an off-hand use after the main hand's (it predicts no result on a CraftEngine
block), and the empty off hand took the inserted blade out again, turning the windmill back into its axle. The windmill now
ignores an empty off hand (`WindmillMockBukkitTest.anEmptyOffHandTakesNothing`).

Not checked here: blade colours and kinds on the model (static white blades; PAR-MECH-29).
