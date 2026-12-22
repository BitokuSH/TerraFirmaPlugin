---
id: PAR-DECO-35
title: "Golden bamboo stripping and the light block's runtime on Paper (follow-up of PAR-DECO-30)"
area: DECO
status: done
wave: 51
deps: [PAR-DECO-30]
size: S
aliases: ["split from PAR-DECO-30: the CraftEngine blocks shipped there; stripping and the light block's right click and random removal need Java"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/BambooBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/TFCLightBlock.java"
files_owned:
  - "core/src/main/java/dev/tfp/core/misc/**"
  - "core/src/test/java/dev/tfp/core/misc/**"
  - "paper/src/main/java/dev/tfp/paper/misc/**"
  - "paper/src/test/java/dev/tfp/paper/misc/**"
ui: false
plan:
  - "Golden bamboo block: an axe right click turns tfp:golden_bamboo_block into minecraft:stripped_bamboo_block with the same axis (BambooBlock.getToolModifiedState: copyProperties of the axis), the axe takes one damage, the strip sound plays."
  - "Light block: a right click by a player who can use game master blocks cycles level 0..15 and wraps (TFCLightBlock.useWithoutItem); a random tick removes the block with chance 1/20, lazily (timestamp and catch-up, no ticking)."
  - "Game masters only for the cycle; survival players never change the level."
tests:
  - "core: level cycle and removal chance; paper: stripping keeps the axis (MockBukkit)"
done_criteria:
  - "an axe strips the golden bamboo block on every axis and the light block cycles for game masters"
---

# PAR-DECO-35: Golden bamboo stripping and the light block's runtime (follow-up of PAR-DECO-30)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`. PAR-DECO-30 shipped the blocks (`MiscShapedBlocks`, `MiscShapedHitbox`, `configuration/misc/shaped.yml`); this item adds what needs Paper Java.

Done: golden bamboo stripping had already shipped with PAR-GATHER-08 (`strip/StripListener`, tested). Light block: `core/misc/LightBlockRules`, `paper/misc/{LightBlockListener, LightStore, LightBlockModule}`.
Pending in-game check (container cannot run client).
