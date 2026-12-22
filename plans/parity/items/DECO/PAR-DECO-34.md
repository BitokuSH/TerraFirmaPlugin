---
id: PAR-DECO-34
title: "Thatch bed block, block entity and Paper runtime (follow-up of PAR-DECO-14)"
area: DECO
status: done
wave: 50
deps: [PAR-DECO-14]
size: M
aliases: ["split from PAR-DECO-14: the rules shipped in core; the block and the listeners need hitbox rows, a block entity and a Paper module"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/ThatchBedBlock.java"
  - "src/main/java/net/dries007/tfc/common/blockentities/ThatchBedBlockEntity.java"
  - "src/main/java/net/dries007/tfc/util/InteractionManager.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/bed/**"
  - "paper/src/test/java/dev/tfp/paper/bed/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/bed/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/bed/**"
  - "content/generated/content/craftengine/tfp/configuration/bed/**"
ui: true
in_game_steps:
  - "place thatch bed from a hide on two thatch blocks; sleep at night; screenshot"
plan:
  - "Block: tfp:thatch_bed with `part` (head, foot), `facing` (4), `occupied`; 16 x 9 x 16 outline; a vanilla bed carrier (`minecraft:white_bed`) so the client lets the player sleep, TFC's look as item display; strength 0.6 / 0.4, thatch sounds, flammable 50 / 100, push reaction destroy."
  - "Runtime: the hide interaction (core `ThatchBedRules.buildBed`: two `thatch_bed_thatch` blocks), the right click decision (`ThatchBedRules.use`), the head block entity holding the thatch states and the hide (drops them on destroy), the config values, the vanilla sleep call and spawn restore (decide async, apply sync)."
tests:
  - "paper: config gates (MockBukkit)"
  - "tools/datagen: ThatchBedBlocksTest"
done_criteria:
  - "Sleeping in a thatch bed skips the night"
---

# PAR-DECO-34: Thatch bed block, block entity and Paper runtime (follow-up of PAR-DECO-14)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`. Core rules: `dev.tfp.core.bed.ThatchBedRules` (PAR-DECO-14).

Pending in-game check (container cannot run client).

Done: `paper/bed` (`BedModule`, listener, chunk store, displays, settings), datagen `bed/ThatchBedRender`, `thatch_bed` classed `vanilla:minecraft:white_bed` in `BlockCoverage`; the server block is a marked vanilla bed, not a CE block (ledger). Tests: `BedMockBukkitTest` (7), `ThatchBedRenderTest` (1).
