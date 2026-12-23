---
id: PAR-DECO-39
title: "Aqueduct connections and water, ropes on rock spikes (follow-up of PAR-DECO-22)"
area: DECO
status: done
wave: 50
deps: [PAR-DECO-22, PAR-DECO-31]
size: M
aliases: ["split from PAR-DECO-22: the blocks exist, their Paper runtime does not"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/rock/AqueductBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/rock/RockRopeAnchorBlock.java"
files_owned:
  - "core/src/main/java/dev/tfp/core/aqueduct/**"
  - "paper/src/main/java/dev/tfp/paper/aqueduct/**"
  - "paper/src/main/java/dev/tfp/paper/rope/**"
  - "paper/src/test/java/dev/tfp/paper/aqueduct/**"
ui: true
in_game_steps:
  - "place three aqueducts in a row from a water source; screenshot; tie a rope to a rock spike tip"
plan:
  - "Open sides (updateOpenSides) and the fluid from the facing side with TFC's 5 and 20 tick delays; decide async, apply sync."
  - "RopeStates.canTie accepts a rock spike tip and turns it into tfp:rock/rope_anchor/<rock>."
tests:
  - "paper: open sides, flow, tie"
done_criteria:
  - "an aqueduct line carries water and a rope ties to a rock spike"
---

# PAR-DECO-39: Aqueduct connections and water, ropes on rock spikes (follow-up of PAR-DECO-22)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`.

Done: `paper/aqueduct` (open sides, water) and ropes on rock spike tips (`paper/rope`). Tests: `AqueductMockBukkitTest`, `RopeMockBukkitTest`.
Pending in-game check (container cannot run client).
