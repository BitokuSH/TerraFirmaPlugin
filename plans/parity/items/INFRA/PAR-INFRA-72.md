---
id: PAR-INFRA-72
title: "A clean install runs out of CraftEngine real block states: chests, trapped chests, sluices, drying bricks, thatch and aspen wood fail to load"
area: INFRA
status: open
wave: 57
deps: []
size: S
aliases: ["found by the PAR-WORLD-55/57 headless run, 2026-12-23"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/install/**"
  - "paper/src/test/java/dev/tfp/paper/install/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/Report.java"
ui: false
in_game_steps:
  - "fresh run dir, priming start and second start: the server log has no 'Cannot allocate enough real block states' line"
plan:
  - "Second start of a fresh run dir (jar from 2f23941, Paper 1.21.11): 130 'Cannot allocate enough real block states' lines (wood/chest 34, wood/sluice 40, wood/trapped_chest 32, drying_bricks 16, thatch 2, aspen log/wood/stripped_wood 6) with block.serverside-blocks 128000. The installer sizes serverside-blocks from report.ceStates (PAR-PROC-37); the count or the rounding is too low, or CraftEngine needs headroom for its cached assignments."
tests:
  - "paper: the sized serverside-blocks covers every generated state"
done_criteria:
  - "A clean install loads every generated block"
---

# PAR-INFRA-72: Real block state budget

> Claimed: agent par-infra-72, 2026-12-23

Follow `plans/parity/PROTOCOL.md`.
