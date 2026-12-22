---
id: PAR-HEAT-32
title: "Firebox kiln and heat consumers: placed items heat in an insulated chamber, the crucible above heats (self-test), hot floor, comparator"
area: HEAT
status: done
wave: 34
deps: [PAR-HEAT-31, PAR-POT-01, PAR-METAL-12]
size: M
aliases: ["follow-up of PAR-HEAT-12 (its crucible self-test and the kiln heating need the crucible and placed items, which do not exist yet; PROTOCOL 3)"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blockentities/FireboxBlockEntity.java"
  - "src/main/java/net/dries007/tfc/common/blocks/FireboxBlock.java"
  - "src/main/java/net/dries007/tfc/common/blockentities/CrucibleBlockEntity.java"
  - "src/main/java/net/dries007/tfc/common/component/heat/HeatCapability.java"
files_owned:
  - "core/src/main/java/dev/tfp/core/firebox/kiln/**"
  - "core/src/test/java/dev/tfp/core/firebox/kiln/**"
  - "paper/src/main/java/dev/tfp/paper/firebox/kiln/**"
  - "paper/src/test/java/dev/tfp/paper/firebox/kiln/**"
  - "itest/src/main/java/dev/tfp/itest/cases/FireboxCrucibleCase.java"
  - "docs/verification/PAR-HEAT-32/**"
  - "core/src/main/java/dev/tfp/core/firebox/FireboxData.java"
  - "core/src/main/java/dev/tfp/core/firebox/FireboxSim.java"
  - "integration/craftengine/src/main/java/dev/tfp/integration/craftengine/device/DeviceBlockBehaviour.java"
  - "itest/src/main/java/dev/tfp/itest/SelfTestSuite.java"
  - "itest/src/test/java/dev/tfp/itest/SelfTestSuiteTest.java"
  - "paper/src/main/java/dev/tfp/paper/charcoalforge/CharcoalForgeDevice.java"
  - "paper/src/main/java/dev/tfp/paper/crucible/CrucibleDevice.java"
  - "paper/src/main/java/dev/tfp/paper/crucible/CrucibleModule.java"
  - "paper/src/main/java/dev/tfp/paper/device/{ComparatorUpdates,DeviceKind,DeviceRouter,DeviceService}.java"
  - "paper/src/main/java/dev/tfp/paper/firebox/*.java"
  - "paper/src/main/java/dev/tfp/paper/firepit/world/*.java"
  - "paper/src/main/resources/META-INF/services/dev.tfp.paper.module.FeatureModule"
  - "paper/src/test/java/dev/tfp/paper/device/DeviceComparatorTest.java"
  - "paper/src/test/java/dev/tfp/paper/firebox/FireboxMockBukkitTest.java"
  - "paper/src/test/java/dev/tfp/paper/firepit/world/FirepitWorldRulesMockBukkitTest.java"
ui: true
in_game_steps:
  - "Bot runs /tfp debug place tfp:firebox[lit=false], then places a tfp:crucible on top; right-click 4 coal into the firebox and light it with a firestarter; /tfp debug crucible Bot info while looking at the crucible, twice 10 s apart: the temperature climbs; /tfp time add ticks 1500: about 1415 C; screenshot the firebox screen and the crucible screen (/tfp debug crucible Bot open)"
  - "Build a closed 3 x 3 x 3 chamber (inside) of tfp:fire_bricks over a firebox, with tfp:ceramic/unfired_vessel placed inside (hold right-click for 1 s); 8 coal, light it, close the chamber; within 200 ticks the firebox screen's status reads 'Heating 27 blocks in ...'; /tfp time add ticks <the time shown in ticks + 1500>; within 200 ticks the vessels are fired (tfp:ceramic/vessel); open a wall and screenshot"
  - "Bot steps onto a lit firebox in survival and adventure: 1 hot-floor damage per hurt cooldown; creative and spectator: none"
  - "A comparator with its back to the firebox: with 5 coal lit (4 waiting) the wire in front has power 3; a hopper pointing into the side adds coal, a hopper below takes slot 0"
done_criteria:
  - "Firebox under a crucible heats it (self-test FireboxCrucibleCase on Paper and Folia)"
  - "Placed items inside an insulated kiln over a lit firebox reach the firebox temperature and fire after TFC's getTimeToHeat, lazily (performHeating / performSkippedHeating)"
  - "A lit firebox hurts entities standing on it (hot floor) per game mode; the comparator reads TFC's getAnalogOutputSignal"
plan:
  - "Deferred from PAR-HEAT-12: the firebox runtime is done (core/firebox FireboxSim lazy serverTick with the heat runs, FireboxKiln flood fill, FireboxData timer; paper/firebox FireboxDevice, HeatConsumers registry: a device registers HeatConsumers.Consumer for its block id and receives the firebox's heat runs (from, to, temperature) on its region thread, re-supplied every FireboxDevice.HEAT_PERIOD ticks while lit)."
  - "Crucible: PAR-METAL-12's crucible registers its HeatConsumers.Consumer (TFC IHeatConsumer.setTemperature per tick of the run, CrucibleTemperature) and the self-test places a firebox under a crucible, lights it and checks the crucible temperature rises. Re-check CrucibleTemperature.setTemperature against TFC (TFC sets the target and the stability window, not the temperature)."
  - "Kiln: with PAR-POT-01's placed items, apply TFC performHeating (addTemp to each heatable placed item, recipes every 20 ticks) and performSkippedHeating (setTemperatureIfWarmer, recipe, cooling for the ticks after the fuel ran out) to FireboxKiln's positions from the firebox's catch-up, without a per-tick pass (lazy: the heating span is known from the firebox's heat runs and timer)."
  - "Hot floor (FireboxBlock.stepOn: hotFloor 1 while lit) and the comparator (FireboxSim.analogOutput, fireboxEnableAutomation) through whatever PAR-HEAT-30 and PAR-INFRA-60 build for the firepit."
  - "files_owned widened as area owner for the wiring: the kiln runs in core/firebox, the comparator in paper/device and the CraftEngine device behaviour, the run hand-over (HeatConsumers, charcoal forge, crucible), the hot floor in paper/firepit/world, the service line, the self-test list and its test."
  - "Finding: TFC's CrucibleBlockEntity.setTemperature at the pinned commit does set the temperature (and the stability window) when the new one is not lower; CrucibleTemperature.setTemperature already matches, so the re-check asked for above needs no change."
  - "Finding (by reading the code): the crucible caught itself up to now on the first of several heat runs, so later runs of one catch-up (after a calendar jump) were lost; HeatConsumers.Consumer now takes all runs of a catch-up in one call."
  - "Finding: the kiln's interior test read Block.getType().isOccluding(), and CraftEngine reports an occluding stand-in material for its blocks, so placed items would have closed the chamber; it now reads the block data. Confirmed by firebox.kiln: 27 blocks with a placed item inside."
  - "Pending in-game check (container cannot run client)"
  - "Done: kiln heating, crucible hookup, hot floor, comparator and hoppers, lazily; tests core KilnItemHeatTest 9, paper FireboxKilnMockBukkitTest 7 + DeviceComparatorTest 1 + a firebox case in FirepitWorldRulesMockBukkitTest; itest FireboxCrucibleCase (firebox.crucible, firebox.kiln) passes on Paper and Folia 1.21.11 (2026-12-22); divergences in the ledger; no screenshots yet."
  - "Self-test fix: the first server run failed in the test, not the runtime: an empty server stops the calendar (enableTimeStopWhenServerEmpty), so nothing burned; the case now sets CalendarService.setRunWhenEmpty and restores it. It also expected a hot fired vessel, but TFC gives ceramic/vessel no item heat."
  - "A fresh run directory needs runSelfTest twice: the first start only raises CraftEngine's block.serverside-blocks, and tfp:firebox loads after the restart."
tests:
  - "itest: FireboxCrucibleCase; paper: kiln heating of placed items (MockBukkit)"
---

# PAR-HEAT-32: Firebox kiln and heat consumers

All fields live in the front matter above; the loop parses them. Paths in `tfc_refs` are relative to the TFC checkout (`/opt/tfc`, pinned commit in `docs/porting/ledger.md`). Follow `plans/parity/PROTOCOL.md`.
