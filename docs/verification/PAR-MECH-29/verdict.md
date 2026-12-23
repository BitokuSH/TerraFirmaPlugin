# PAR-MECH-29 in-game check

2026-12-23, HEAD 5d54c8b, Paper 1.21.11, vanilla 1.21.11 client (Xvfb), headless.

| Step | Result | Evidence |
|---|---|---|
| water wheel in a river with an axle on its axis | PASS: wheel turns, axle and wheel one network at -10.61 rpm | water-wheel-1.jpg, water-wheel-2.jpg, water-wheel-debug.jpg |
| windmill with five blades | PASS: all turn (9.53 rpm); red and the splayed rustic blade are recognisable | windmill-1.jpg, windmill-2.jpg, windmill-noon-1.jpg |
| controlled windmill: blue, blue, lattice | PASS: each shows its colour or grid, 120 degrees apart, turning | two-blades-1.jpg, two-blades-2.jpg |

The five-blade windmill's setup clicks were not proven one by one; its frames show no blue or lattice blade, so blue and
lattice are judged from the controlled windmill. Scale, the five-rustic extras ring and 26.x were not checked.
