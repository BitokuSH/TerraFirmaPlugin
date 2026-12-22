---
id: PAR-WORLD-69
title: "Missing models: wood block models and tfc: render models in the pack, and a datagen guard for unresolved references"
area: WORLD
status: done
wave: 57
deps: [PAR-WORLD-10]
size: S
aliases: ["PAR-WORLD-55 headless run 2026-12-22 (docs/verification/PAR-WORLD-55)"]
tfc_refs:
  - "src/main/resources/assets/tfc/blockstates/wood/**"
  - "src/main/resources/assets/tfc/models/block/wood/**"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/ModelRefGuard.java"
  - "tools/datagen/src/test/java/dev/tfp/datagen/ModelRefGuardTest.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/device/DeviceBlockSpec.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/crop/FruitBlocks.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/fruittree/FruitTreeBlocks.java"
ui: true
in_game_steps:
  - "Fresh world: tp Bot to a forest (locate biome tfp:lowlands); screenshot logs and canopy; no magenta"
  - "Screenshot wild crops, a growing crop, a pumpkin and melon, a fruit tree, a berry bush and a thermometer"
plan:
  - "The pack lacked block/wood/{log,wood,stripped_log,stripped_wood,leaves/dense_leaves}/<wood>: AssetPipeline copied block models only as parents of item models, and these items have none. Copy the models the blockstate draws."
  - "609 display items and 36 pool appearances named tfc:block/... (crops, dead and wild crops, berry bushes, fruit trees, banana, fruit blocks, thermometer) while the copies are tfp:. Rename in DeviceBlockSpec.Builder.renderItem and the two pool generators."
  - "ModelRefGuard runs last in Datagen.generate and fails on any model or texture of ours (or tfc:) the pack lacks: CE YAML, visual allocations, model parents and textures, item definitions, fonts and images. minecraft: refs are excluded."
  - "Done: the wood models are copied by PAR-DECO-20 (AssetPipeline.copyWoodBlockModels, landed at the same time), 645 tfc: model names renamed, ModelRefGuard in Datagen.generate (skipped for the small fixture checkouts, which have blockstates without models); ModelRefGuardTest 3; the full generation has no unresolved reference. Pending in-game check. Leaves carrier and tint: PAR-WORLD-71."
tests:
  - "datagen: ModelRefGuardTest (small trees, both causes fail); every full generation passes the guard"
done_criteria:
  - "No unresolved tfp:/tfc: model or texture reference in the generated content"
  - "In game: no magenta trees, crops or bushes (Pending in-game check)"
---

# PAR-WORLD-69: Missing models: wood block models and tfc: render models in the pack, and a datagen guard for unresolved references

All fields live in the front matter above; the loop parses them. Follow `plans/parity/PROTOCOL.md`.
