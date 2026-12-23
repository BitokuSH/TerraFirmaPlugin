---
id: PAR-INFRA-69
title: "Coral support removal drops nothing; stale charcoal pile comment and bowl off-hand test"
area: INFRA
status: done
wave: 54
deps: [PAR-INFRA-68]
size: S
aliases: ["found by PAR-INFRA-68"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/plant/coral/TFCCoralPlantBlock.java"
  - "src/main/resources/data/tfc/loot_table/blocks/sea_pickle.json"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/coral/**"
  - "paper/src/test/java/dev/tfp/paper/coral/**"
  - "paper/src/main/java/dev/tfp/paper/charcoal/CharcoalPileSupport.java"
  - "paper/src/test/java/dev/tfp/paper/bowl/BowlDevicesMockBukkitTest.java"
  - "paper/src/main/java/dev/tfp/paper/barrel/PaperBarrelEffects.java"
  - "paper/src/test/java/dev/tfp/paper/barrel/BarrelCollapseDropMockBukkitTest.java"
ui: false
in_game_steps:
  - "place a coral on stone, remove the stone: the coral item drops"
plan:
  - "CoralSupportQueue.commit calls CustomBlocks.remove (CraftEngine removeBlock, no drops); coral loot is delegated to LootService, which only hears player breaks and explosions. Roll the table (LootService.dropBlock) on removal; sea pickle drops its pickle count."
  - "CharcoalPileSupport's comment says 'no drop'; TFC's updateShape to air drops one charcoal (and PAR-INFRA-68 does)."
  - "BowlDevicesMockBukkitTest.anEmptyOffHandDoesNothing fails since PAR-INFRA-67 (the off-hand follow-up is now consumed): adjust the expectation."
  - "Done: coral/sea pickle support removal rolls TFC's loot; an unsupported barrel drops its item (ledger row was wrong: CraftEngine's remove drops nothing); charcoal comment; bowl off-hand test. CoralSupportQueueTest 7, BarrelCollapseDropMockBukkitTest 1, BowlDevices 15; other support removals: PAR-INFRA-70."
tests:
  - "paper: an unsupported coral drops its TFC loot"
done_criteria:
  - "An unsupported coral or sea pickle drops what TFC drops"
---

# PAR-INFRA-69: Coral support drops

Follow-up created by PAR-INFRA-68. Follow `plans/parity/PROTOCOL.md`.
