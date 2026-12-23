---
id: PAR-DECO-38
title: "Metal chains (follow-up of PAR-DECO-21)"
area: DECO
status: done
wave: 49
deps: [PAR-DECO-21, PAR-DECO-31]
size: S
aliases: ["split from PAR-DECO-21: a chain needs a thin column hitbox, the same problem as the ropes of PAR-DECO-31"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/TFCChainBlock.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/MetalFamilies.java"
  - "tools/datagen/src/test/java/dev/tfp/datagen/MetalFamiliesTest.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/hitbox/**"
ui: true
in_game_steps:
  - "place tfp:metal/chain/copper in a row and a column; screenshot"
plan:
  - "9 metals x axis x, y, z, TFC's model turned by the blockstate x / y; reuse the thin column carrier chosen for the ropes."
tests:
  - "tools/datagen: MetalFamiliesTest"
done_criteria:
  - "The nine chains are CE blocks with TFC strength, models, drops and names"
---

# PAR-DECO-38: Metal chains (follow-up of PAR-DECO-21)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`.

Done: nine metal chains (`MetalFamilies`, axis x / y / z, TFC's model as an item display, hitbox-only on the allocated thin outlines). Test: `MetalFamiliesTest`.
Pending in-game check (container cannot run client).
