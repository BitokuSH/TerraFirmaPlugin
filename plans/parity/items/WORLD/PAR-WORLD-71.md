---
id: PAR-WORLD-71
title: "Tree leaves on a see-through carrier with their foliage colour: today grey cut-out textures on opaque solid-pool states"
area: WORLD
status: open
wave: 57
deps: [PAR-WORLD-69]
size: M
aliases: ["PAR-WORLD-69 follow-up"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/client/TFCColors.java"
  - "src/main/resources/assets/tfc/models/block/wood/leaves/dense_leaves/oak.json"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/AssetPipeline.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/visuals/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/visuals/**"
ui: true
in_game_steps:
  - "Screenshot a forest in summer from inside and outside the canopy: green leaves, sky visible through the holes, no x-ray"
plan:
  - "Found while fixing PAR-WORLD-69: the visual allocator treats the 20 tfp:wood/leaves/* as opaque full cubes and puts them on the solid pool or on repurposed cubes (oak_wood, command blocks). TFC's dense_leaves textures are grey (tinted by a block colour) with 60 to 110 of 256 texels transparent, so they will draw grey, with black holes on 1.21.x, and cull the faces behind them. PAR-WORLD-10's plan was the tintable leaves pool."
  - "Give them CraftEngine's tintable leaves states (20 needed; the leaves pool is nearly full, count every family that uses it first), or bake the foliage colour as WoodPlantBlocks does for the fallen leaves and use any leaves state. The ledger's seasonal rows assume the biome tint."
tests:
  - "datagen: every leaves block is on a leaves-type visual; the leaves pool total stays within 117"
done_criteria:
  - "Leaves are coloured and see-through in game"
---

# PAR-WORLD-71: Tree leaves on a see-through carrier with their foliage colour: today grey cut-out textures on opaque solid-pool states

> Claimed: PAR-WORLD-71 worker (session_011osUp7HQecRq5FGnD5Lu9X), 2026-12-23

All fields live in the front matter above; the loop parses them. Follow `plans/parity/PROTOCOL.md`.
