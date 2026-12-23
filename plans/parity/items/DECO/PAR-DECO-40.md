---
id: PAR-DECO-40
title: "Wattle and daub (follow-up of PAR-DECO-19)"
area: DECO
status: done
wave: 50
deps: [PAR-DECO-19]
size: M
aliases: ["split from PAR-DECO-19: a multipart block with in-place building steps needs datagen and a Paper runtime"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/WattleBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/StainedWattleBlock.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/building/**"
  - "paper/src/main/java/dev/tfp/paper/wattle/**"
  - "paper/src/test/java/dev/tfp/paper/wattle/**"
ui: true
in_game_steps:
  - "place tfp:wattle; add 4 sticks, daub, dye; screenshot each step"
plan:
  - "Wattle and the stained variants: multipart (top, bottom, left, right, fence, woven, sticks), add sticks, daub and dye in place, connections through the neighbour runner."
tests:
  - "datagen counts; paper: building steps"
done_criteria:
  - "Wattle building steps work"
---

# PAR-DECO-40: Wattle and daub (follow-up of PAR-DECO-19)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`.

Done: 18 blocks (`building.WattleBlocks`, `configuration/wattle/wattle.yml`) and the building steps (`paper/wattle`). Tests: `WattleBlocksTest`, `WattleMockBukkitTest`.
Pending in-game check (container cannot run client).
