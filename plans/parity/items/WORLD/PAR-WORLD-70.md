---
id: PAR-WORLD-70
title: "Full tripwire, sugar cane and sapling pools: switch CraftEngine's demo pack off and free its visual states"
area: WORLD
status: done
wave: 57
deps: [PAR-WORLD-44, PAR-WORLD-59]
size: S
aliases: ["PAR-WORLD-55 headless run 2026-12-22 (docs/verification/PAR-WORLD-55)"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/wood/FallenLeavesBlock.java"
files_owned:
  - "core/src/main/java/dev/tfp/core/install/ConfigEdit.java"
  - "core/src/main/java/dev/tfp/core/install/ThirdPartyEdits.java"
  - "core/src/test/java/dev/tfp/core/install/ThirdPartyEditsTest.java"
  - "core/src/test/resources/install/default-assets-pack.yml"
  - "paper/src/main/java/dev/tfp/paper/install/Installer.java"
  - "paper/src/main/java/dev/tfp/paper/install/VisualStateCache.java"
  - "paper/src/test/java/dev/tfp/paper/install/InstallerTest.java"
  - ".claude/skills/dependency-bootstrap/SKILL.md"
ui: true
in_game_steps:
  - "Fresh server: the log has no 'maximum capacity' and no 'already been bound to model' line"
  - "/tfp debug place tfp:wood/twig/oak; screenshot"
  - "Walk across tfp:wood/fallen_leaves/oak[layers=8] placed on top of the floor (not in it)"
plan:
  - "The datagen budget is right: twigs, land plants and kelp use 126 tripwire, 15 sugar_cane, 8 sapling and 25 kelp states of 126/15/8/25. CraftEngine's own demo pack resources/default_assets (on by default: its pack.yml has no enable key) takes 7 tripwire, 7 sugar_cane and 1 sapling states (pebble, magma_plant, reed ...), so 20 twigs and 10 plants did not load. Its palm door, trapdoor and gate also bind models to vanilla states ours use: 69 'already bound' errors."
  - "Edit default_assets/pack.yml to enable: false like remove_shulker_head (ThirdPartyEdits). On a server that already ran, CraftEngine keeps the demo entries of cache/visual_block_states.json reserved for good: the run that applies the edit removes them (VisualStateCache)."
  - "Fallen leaves: no defect. All 8 layer states sit on red_mushroom, which has no collision. The test had replaced floor blocks with leaves (y 67, the floor row), and the bot stood at y 67.0 inside that cell, stopped by the next floor block."
  - "Done: default_assets switched off by the installer, its cached states freed once; ThirdPartyEditsTest.demoPackDisabled and InstallerTest. Pending in-game check."
tests:
  - "core: ThirdPartyEditsTest.demoPackDisabled on the shipped descriptor"
  - "paper: InstallerTest: the edit on first start; the demo entries leave the cache once, ours and an owner's later ones stay"
done_criteria:
  - "No visual state group overflows on a fresh or an upgraded server"
  - "In game: a twig places and renders (Pending in-game check)"
---

# PAR-WORLD-70: Full tripwire, sugar cane and sapling pools: switch CraftEngine's demo pack off and free its visual states

All fields live in the front matter above; the loop parses them. Follow `plans/parity/PROTOCOL.md`.
