---
id: PAR-MECH-30
title: "Power loom visuals: the spinning bar, the cloth strips and their weaving motion"
area: MECH
status: done
wave: 55
deps: [PAR-MECH-22, PAR-PROC-48]
size: M
aliases: ["found by PAR-MECH-22"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/client/render/blockentity/PowerLoomBlockEntityRenderer.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/powerloom/**"
  - "paper/src/test/java/dev/tfp/paper/powerloom/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/powerloom/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/powerloom/**"
  - "docs/verification/PAR-MECH-30/**"
ui: true
in_game_steps:
  - "a powered loom with yarn: the bar turns, the cloth grows, the strips move; unpowered: still"
plan:
  - "Display entities as the hand loom's cloth (PAR-PROC-48) and the axle shafts (PAR-MECH-12); no per-tick packets (particles and animation only where the lazy design allows)."
  - "Done 2026-12-23: PowerLoomVisuals/PowerLoomDisplays, two render cubes in datagen; in game on Paper 1.21.11 (docs/verification/PAR-MECH-30/verdict.md)."
tests:
  - "paper: the display set follows the yarn count and progress"
done_criteria:
  - "Yarn and progress are visible on the power loom"
---

# PAR-MECH-30: Power loom visuals

Follow-up created by PAR-MECH-22. Follow `plans/parity/PROTOCOL.md`.
