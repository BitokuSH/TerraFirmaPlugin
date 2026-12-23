---
id: PAR-DECO-31
title: "Rope blocks, rope item and rope knot on Paper (follow-up of PAR-DECO-10)"
area: DECO
status: done
wave: 50
deps: [PAR-DECO-10]
size: M
aliases: ["split from PAR-DECO-10: the rules shipped in core; blocks need hitbox rows and carriers, the item and knot need a Paper module"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/AbstractRopeBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/GroundedRopeBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/HangingRopeBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/RopeAnchorBlock.java"
  - "src/main/java/net/dries007/tfc/common/items/RopeItem.java"
  - "src/main/java/net/dries007/tfc/common/entities/misc/RopeKnot.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/rope/**"
  - "paper/src/test/java/dev/tfp/paper/rope/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/rope/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/rope/**"
  - "content/generated/content/craftengine/tfp/configuration/rope/**"
ui: true
in_game_steps:
  - "place rope anchor; use rope down; climb; screenshot"
plan:
  - "Blocks: tfp:rope (facing 4 x ascending 2), tfp:hanging_rope (facing 4), the steel rope anchor (facing, has_rope, fluid) from TFC's blockstates and models (horizontal_rope, slope_rope, vertical_rope_side, steel_rope_anchor*); needs HitboxDemands rows and carriers (the hanging rope must be climbable: vanilla `climbable` tag / ladder-like carrier; grounded ropes have no collision in TFC's visual shape)."
  - "Paper module: rope item use on an anchor or rock spike (binds a knot leash entity), second use throws via core `RopeRules.throwRope` (decide async, apply sync), right click on an anchor recalls via `RopeRules.recall`, neighbour updates break unattached ropes via `RopeRules.canSurvive` and the removal cascades."
tests:
  - "paper: place rope chain (MockBukkit)"
  - "tools/datagen: RopeBlocksTest"
done_criteria:
  - "Climb a rope down a shaft"
---

# PAR-DECO-31: Rope blocks, rope item and rope knot on Paper (follow-up of PAR-DECO-10)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`. Core rules: `dev.tfp.core.rope.RopeRules` (PAR-DECO-10). Rock rope anchors are PAR-DECO-22.

Pending in-game check (container cannot run client).

Done: `RopeBlocks` (3 blocks, rope item, loot, names), hitbox demands with the climbable vine carrier, `paper/rope` (knot, throw, recall, survival and removal cascades). Rock spikes as anchors wait for PAR-DECO-22 (`RopeStates.canTie`). Tests: `RopeMockBukkitTest` (11), `RopeBlocksTest` (1).
