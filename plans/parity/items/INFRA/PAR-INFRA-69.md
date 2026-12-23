---
id: PAR-INFRA-69
title: "Coral support removal drops nothing; stale charcoal pile comment and bowl off-hand test"
area: INFRA
status: open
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
ui: false
in_game_steps:
  - "place a coral on stone, remove the stone: the coral item drops"
plan:
  - "CoralSupportQueue.commit calls CustomBlocks.remove (CraftEngine removeBlock, no drops); coral loot is delegated to LootService, which only hears player breaks and explosions. Roll the table (LootService.dropBlock) on removal; sea pickle drops its pickle count."
  - "CharcoalPileSupport's comment says 'no drop'; TFC's updateShape to air drops one charcoal (and PAR-INFRA-68 does)."
  - "BowlDevicesMockBukkitTest.anEmptyOffHandDoesNothing fails since PAR-INFRA-67 (the off-hand follow-up is now consumed): adjust the expectation."
tests:
  - "paper: an unsupported coral drops its TFC loot"
done_criteria:
  - "An unsupported coral or sea pickle drops what TFC drops"
---

# PAR-INFRA-69: Coral support drops
> Claimed: agent-a9eda7d8608b1d9e3 (session_011osUp7HQecRq5FGnD5Lu9X), 2026-12-23

Follow-up created by PAR-INFRA-68. Follow `plans/parity/PROTOCOL.md`.
