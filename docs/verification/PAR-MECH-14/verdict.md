# PAR-MECH-14 verdict (also the PAR-MECH-09 in-game steps)

Date 2026-12-22, HEAD 1905268, Paper 1.21.11 build 133, vanilla 1.21.11 client (Xvfb), CraftEngine 26.9.2,
BetterModel 3.5.1, BetterHud 2.2.0-SNAPSHOT-449, PacketEvents 2.14.0, TFC world. Blocks placed and clicked by the bot with xdotool.

| Step | Result | Evidence |
|---|---|---|
| creative motor, oak axle, crankshaft (steel rod shaft) facing the steel pump; 10 steel pipes ending in a lake; motor at step 8 | PASS: 30 rpm on the crankshaft, `/tfp debug pump`: source fluid water, a water source in front of the pump | layout.png, outlet-on.png |
| break the crankshaft | PASS: base and shaft gone, the placed water removed within 5 s | outlet-off.png |
| pipe run of 17 | PASS: source fluid none. Control: the same column one shorter (16) gives water | (debug chat) |
| pipe and pump: pick-block, outline, survival mining cracks, `/fill` leaves no display | PASS (outline is the full cube: the recorded PAR-MECH-09 divergence) | pipe-crack.png |

Not checked: sounds (the headless client has no audio), particles, mining time against TFC, light at night.

Notes: the lowest pipe must be placed into the water (waterlogged), as in TFC. Many wood log, leaf and fruit-tree blocks of the
world draw as the missing model in the generated pack (older, outside MECH; also in the PAR-MECH-16 screenshots).
