---
id: PAR-INFRA-68
title: "A block removed by a support rule must drop its own item (power loom loses it today)"
area: INFRA
status: open
wave: 53
deps: [PAR-INFRA-10]
size: S
aliases: ["found by PAR-MECH-22"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/devices/BottomSupportedDeviceBlock.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/neighbour/**"
  - "paper/src/test/java/dev/tfp/paper/neighbour/**"
ui: false
in_game_steps:
  - "place tfp:power_loom on stone, remove the stone: the loom item drops"
plan:
  - "Seen in game 2026-12-23: WorldBlocks.write sets air with no loot, so a shape rule that returns air loses the block item. TFC's updateShape-to-air drops it. Check which ShapeRules return air (PowerLoomSupport, BowlSupport, RackSupport, PlacedSupport, BeamShapeRule, ScrapingSupport, CharcoalPileSupport, CoralSupport) and whether each TFC block drops loot; only the power loom was checked in game."
tests:
  - "paper: a rule-driven removal drops the block's loot when the rule says so"
done_criteria:
  - "Each block removed by a support rule drops what TFC drops"
---

# PAR-INFRA-68: Support-rule removal drops the block
> Claimed: agent-a5da1b54f9d087b79, 2026-12-23

Follow-up created by PAR-MECH-22. Follow `plans/parity/PROTOCOL.md`.
