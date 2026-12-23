---
id: PAR-INFRA-70
title: "Devices removed for lost support drop no block loot"
area: INFRA
status: done
wave: 55
deps: [PAR-INFRA-69]
size: S
aliases: ["found by PAR-INFRA-69"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/devices/BottomSupportedDeviceBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/rotation/CrankshaftBlock.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/pot/PaperPotEffects.java"
  - "paper/src/main/java/dev/tfp/paper/grill/PaperGrillEffects.java"
  - "paper/src/main/java/dev/tfp/paper/firepit/PaperFirepitEffects.java"
  - "paper/src/main/java/dev/tfp/paper/lamp/PaperLampEffects.java"
  - "paper/src/main/java/dev/tfp/paper/crankshaft/CrankshaftDevices.java"
  - "paper/src/test/java/dev/tfp/paper/device/SupportLossDropMockBukkitTest.java"
ui: false
in_game_steps:
  - "place a lamp on stone, remove the stone: the lamp item drops"
plan:
  - "These breakBlock / checkShaft paths call CustomBlocks.remove, which drops nothing (CraftEngineBlocks.remove, dropLoot false). Check per TFC block whether its loss drops loot (updateShape to air destroys with drops) and, where it does, take the loot before the removal as PaperBarrelEffects.collapse does (PAR-INFRA-69). Read every breakBlock caller first: some are not support loss."
  - "Done: the pot, grill, firepit and lamp breakBlock and the crankshaft shaft check take Block::getDrops before CraftEngine's removal and drop it after. paper: SupportLossDropMockBukkitTest (5). ui false, no server run."
tests:
  - "paper: each support-loss removal drops what TFC drops"
done_criteria:
  - "An unsupported device drops what TFC drops"
---

# PAR-INFRA-70: Support-loss drops of devices

Follow-up created by PAR-INFRA-69. Follow `plans/parity/PROTOCOL.md`.
