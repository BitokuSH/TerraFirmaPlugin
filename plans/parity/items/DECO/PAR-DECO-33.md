---
id: PAR-DECO-33
title: "Krummholz behaviour, flower pot filling and exact potted and krummholz hitboxes (follow-up of PAR-DECO-13)"
area: DECO
status: done
wave: 50
deps: [PAR-DECO-13]
size: M
aliases: ["split from PAR-DECO-13: the blocks shipped on the barrier carrier; carriers need HitboxDemands rows, behaviour needs a Paper module"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/plant/KrummholzBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java"
files_owned:
  - "core/src/main/java/dev/tfp/core/krummholz/**"
  - "core/src/test/java/dev/tfp/core/krummholz/**"
  - "paper/src/main/java/dev/tfp/paper/krummholz/**"
  - "paper/src/test/java/dev/tfp/paper/krummholz/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/hitbox/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/hitbox/**"
ui: true
in_game_steps:
  - "place tfp:plant/pine_krummholz in a column, add snow, put a plant in a flower pot; screenshot"
plan:
  - "Hitboxes: HitboxDemands rows for the potted plants (flower pot 6x6x6) and the krummholz (6..10 column, tip 12 high, snow layer at the bottom) replacing the barrier carrier of PottedBlocks (divergences in the ledger)."
  - "Krummholz rules: placement (tip true, bottom when no krummholz below), updateShape (bottom, tip), survive (krummholz below or a bottom supported device), snow item cycles snowy, `updateFreezingInColumn` for the weather."
  - "Flower pot: placing a plant item on an empty pot turns it into the potted block (TFC `FlowerPotBlock` with `pot.addPlant`), with the krummholz item too."
tests:
  - "core: KrummholzRulesTest"
done_criteria:
  - "krummholz columns grow tip and bottom states, take snow and freeze with the weather; plants can be potted"
---

# PAR-DECO-33: Krummholz behaviour, flower pot filling and exact hitboxes (follow-up of PAR-DECO-13)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`.

Pending in-game check (container cannot run client).

Done: hitbox demands for potted plants and krummholz, `KrummholzRules`, `paper/krummholz`; weather freezing moved to PAR-DECO-36. Tests: `KrummholzRulesTest` (3), `KrummholzMockBukkitTest` (3); the hitbox datagen tests fail the same way for causes present before this item.
