---
id: PAR-FARM-31
title: "Potted banana sapling"
area: FARM
status: open
wave: 56
deps: [PAR-FARM-09]
size: S
aliases: ["found by PAR-INFRA-71: no CE block and no open owner for tfc:plant/potted/banana_sapling"]
tfc_refs:
  - "src/main/resources/assets/tfc/blockstates/plant/potted/banana_sapling.json"
  - "src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/banana/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/banana/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/coverage/BlockCoverage.java"
  - "paper/src/main/java/dev/tfp/paper/banana/**"
ui: true
in_game_steps:
  - "use a banana sapling on a flower pot: the potted sapling shows; use again with an empty hand: the sapling comes back"
plan:
  - "PAR-WORLD-47 (done) owned it through the plant/.+ coverage rule but generated no block. Generate it as TFC's flower pot variant and remove the owner rule; decide whether the eight potted fruit tree saplings (families/fruit_tree.yml) belong here too."
tests:
  - "datagen: the potted block exists with TFC's model; coverage lists it as generated"
done_criteria:
  - "tfc:plant/potted/banana_sapling is a loaded CE block"
---

# PAR-FARM-31: Potted banana sapling

Follow-up created by PAR-INFRA-71. Follow `plans/parity/PROTOCOL.md`.
