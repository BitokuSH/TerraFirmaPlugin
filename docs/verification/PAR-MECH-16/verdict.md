# PAR-MECH-16 verdict (also PAR-MECH-01 and PAR-MECH-11 in-game steps)

Date 2026-11-25, tree HEAD 14fd4e2 plus a local datagen fix for PAR-MECH-24 (jar built in a scratch worktree), Paper 1.21.11 build 132,
vanilla 1.21.11 client (Xvfb), CraftEngine 26.9.2, BetterModel 3.5.1, BetterHud 2.2.0-SNAPSHOT-449, PacketEvents 2.14.0, TFC world, Bot creative.

Finding first: with the committed content, right-clicking with the motor/axle item throws `ClassCastException: Direction$Axis$1 cannot be
cast to String` in CraftEngine's HardcodedPropertyBlockBehavior and places nothing (axis is written as a string property). Recorded as
PAR-MECH-24 with the verified fix; the run below used the fixed content.

| Step | Result | Evidence |
|---|---|---|
| motor (axis x) + 5 oak axles + oak gearbox (hammer west and south faces) + encased axle south + axle beyond, placed by item and hammered by click; 8 right-clicks on the motor | PASS: gearbox state west=true,south=true after the hammer clicks | line-overview.png |
| `/tfp debug rotation`: every block 30.00 rpm | PASS: 9 blocks, hand east on the x line and south after the gearbox, all 30.00 rpm | debug-rotation-30rpm.png |
| a powered clutch cuts the line, unpowered joins it | PASS: clutch in the line = 9 blocks at 30 rpm; redstone block beside it: network -, 0.00 rpm, 1 block; removed: 9 blocks again | clutch-powered-disconnected.png |
| restart with the line standing: debug without touching shows the network | PASS: after a server restart the first debug (aimed at the far axle) reads 9 blocks, 30.00 rpm | after-restart-debug.png |
| sixth axle in the line breaks after 4 ticks | NOT RUN (an extra axle at the end of the z line stayed and joined the network: 10 blocks; the 6-axle straight run was not built) | |
| feel checklist (cracks, sounds, light, outline, /fill, TNT, pick-block, distance) | NOT RUN | |
| rotation.stress itest on Paper and Folia with spikes/run-matrix.sh | NOT RUN | |

Verdict: the in-game placement, hammering, network and restart parts pass; the item stays open for the sixth axle, the feel checklist and the
itest (Pending in-game check). Placing by item needs PAR-MECH-24 first.

## Second run, 2026-12-22 (Paper 1.21.11 build 133, vanilla client, blocks placed by item with xdotool)

| Step | Result | Evidence |
|---|---|---|
| sixth axle in a straight line breaks and drops itself | PASS: five axles stay, the sixth is gone and lies as a `tfp:wood/axle/oak` item | (RCON block tests) |
| feel: encased axle, clutch, gearbox, motor at noon, midnight, by torch; survival cracks; pick-block | PASS | feel-light-cracks.jpg |
| feel: axle outline, distance, `/fill` and TNT leave no shaft display | PASS. The outline is `minecraft:cactus[age=10]`, the recorded PAR-MECH-15 divergence (the item's "lightning-rod carrier" step is superseded) | feel-outline-far-fill-tnt.jpg |
| sounds | not checked: the headless client has no audio | |

| rotation.stress itest, Paper 1.21.11 and Folia 1.21.11 (primed run dir, `-Dtfp.selftest=true`) | PASS on both: 8 lines of 6 blocks, 2 unload/load rounds; the thread-ownership case passes on Paper | selftest logs |

The case needed a longer wait for the first load of its far chunks (TFC region generation), fixed in `RotationStressCase`. Other
self-test cases still fail on both platforms, and the Folia log has thread-check failures from the fruit-tree/farmland path
(`FarmlandRules.minCostWater`) and `TfcWorldRules.apply`; none comes from the rotation code. Verdict: **PASS**.
