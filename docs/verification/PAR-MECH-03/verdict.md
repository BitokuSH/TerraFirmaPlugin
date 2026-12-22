# PAR-MECH-03 verdict (run by PAR-MECH-18)

Date 2026-12-22, HEAD e971959, Paper 1.21.11 build 133, vanilla 1.21.11 client (Xvfb), CraftEngine 26.9.2, TFC world.

| Step | Result | Evidence |
|---|---|---|
| oak water wheel in a river (surface y62, wheel at y63, flow west), axis z, one axle on its axis; 20 s; `/tfp debug rotation` | PASS: wheel and axle one network at 14.54 rpm (TFC full river 15 rpm) | wheel-river.jpg |

Notes: the wheel's axis comes from the player's look direction (TFC). A wheel in a river cell whose flow is parallel to the axis,
or in "fresh water, flow none" cells, stays at 0 rpm. The model is static (spin: PAR-MECH-29).
