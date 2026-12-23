---
id: PAR-WORLD-72
title: "Tree leaves leftovers: non-occluding for the ore overlays, foliage colour on the item icon"
area: WORLD
status: done
wave: 58
deps: [PAR-WORLD-71]
size: S
aliases: ["PAR-WORLD-71 follow-up"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/client/ClientEventHandler.java"
  - "src/main/java/net/dries007/tfc/client/TFCColors.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/oreoverlay/OreOverlays.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/AssetPipeline.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/wood/WoodPlantBlocks.java"
  - "tools/datagen/src/test/java/dev/tfp/datagen/WoodBlocksTest.java"
ui: true
in_game_steps:
  - "Inventory with every wood's leaves item: green icons"
  - "An ore block touching a leaves block: the ore overlay shows on the face behind the leaves"
plan:
  - "OreOverlays.occludingJson lists every allocator demand as occluding, so the 20 see-through tfp:wood/leaves/* hide the ore overlay of a face they touch. Leave out VisualDemand.treeLeaves()."
  - "TFC tints the leaves item with TFCColors.getFoliageColor(null) (registerColorHandlerItems); our item model has no tint, so the icon is grey. Give the CraftEngine item model a constant tint of the colour WoodPlantBlocks.foliageColor computes."
  - "Done: PAR-WORLD-72 commit. OreOverlays.occludingJson leaves out VisualDemand.treeLeaves(); the 20 leaves items are literal entries with a minecraft:constant tint of WoodPlantBlocks.foliageColor. Tests: WoodBlocksTest.leavesDoNotOccludeAndTheItemIsTinted. Pending in-game check (no client run)."
  - "In-game check passed 2026-12-23: docs/verification/PAR-WORLD-71/verdict.md"
tests:
  - "datagen: no wood/leaves id in the occluding list; every leaves item model has the foliage tint"
done_criteria:
  - "Leaves items are coloured in the inventory and ores show their overlay next to leaves"
---

# PAR-WORLD-72: Tree leaves leftovers: non-occluding for the ore overlays, foliage colour on the item icon

All fields live in the front matter above; the loop parses them. Follow `plans/parity/PROTOCOL.md`.
