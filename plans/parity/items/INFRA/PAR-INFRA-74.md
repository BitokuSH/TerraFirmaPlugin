---
id: PAR-INFRA-74
title: "The floor under the bellows is culled: terrain shows through when the bellows moves"
area: INFRA
status: open
wave: 58
deps: [PAR-INFRA-71]
size: S
aliases: ["found by the PAR-INFRA-51 headless run, 2026-12-23"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/devices/BellowsBlock.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/hitbox/**"
  - "tools/datagen/src/main/resources/dev/tfp/datagen/hitbox/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/**"
ui: true
in_game_steps:
  - "place tfp:bellows on a platform in the air, push it: nothing below the platform is visible through the floor"
plan:
  - "The bellows carrier is farmland (dirt_path before PAR-INFRA-51). Its full bottom face makes the client cull the top face of the block below, while the item display does not cover it during the push (PAR-HEAT-36 moved the firepit off the daylight detector for the same reason). Selector rule: a carrier under a display-drawn or moving model must not occlude the face below; check every `transparent: true` appearance for the same."
tests:
  - "datagen: no transparent display-drawn appearance sits on a downward-occluding carrier"
done_criteria:
  - "No see-through floor under the bellows or any other display-drawn device"
---

# PAR-INFRA-74: Culled floor under the bellows

Follow `plans/parity/PROTOCOL.md`.
