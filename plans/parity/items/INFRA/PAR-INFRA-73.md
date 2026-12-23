---
id: PAR-INFRA-73
title: "Fit the content under CraftEngine's 100000 real block state cap: growing branch saplings 1..4 as in TFC"
area: INFRA
status: done
wave: 58
deps: []
size: S
aliases: ["split from PAR-INFRA-72, 2026-12-23"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/TFCBlockStateProperties.java"
  - "src/main/java/net/dries007/tfc/common/blocks/plant/fruit/GrowingFruitTreeBranchBlock.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/fruittree/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/fruittree/**"
  - "paper/src/main/java/dev/tfp/paper/fruittree/**"
  - "paper/src/test/java/dev/tfp/paper/fruittree/**"
  - "core/src/main/java/dev/tfp/core/install/ThirdPartyEdits.java"
  - "core/src/test/java/dev/tfp/core/install/ThirdPartyEditsTest.java"
ui: false
in_game_steps:
  - "covered by PAR-INFRA-72"
plan:
  - "CraftEngine 26.9.2 reads block.serverside-blocks as min(value, 100000) (Config, block.serverside-blocks); our content has 102047 states, so 2047 fail. TFC's saplings property is 1..4, ours 0..4: the 8 growing branches waste 512 states each (4096 total). Also clamp the sized value to the cap."
  - "Done: PAR-INFRA-73 commit. Growing branch saplings 1..4 (was 0..4): 102047 -> 97951 states; serversideBlocks clamps to 100000. Tests: ThirdPartyEditsTest, FruitTreeBlocksTest, paper fruittree."
tests:
  - "core: serversideBlocks never exceeds 100000"
done_criteria:
  - "The generated content has at most 100000 CraftEngine states"
---

# PAR-INFRA-73: State budget under CraftEngine's cap

Follow `plans/parity/PROTOCOL.md`.
