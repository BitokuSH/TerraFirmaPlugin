---
id: PAR-METAL-30
title: "Bellows placed by hand always faces north: TFC faces it from the player's look direction"
area: METAL
status: open
wave: 56
deps: [PAR-METAL-26]
size: S
aliases: ["found by PAR-MECH-25"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/devices/BellowsBlock.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/bellows/**"
  - "paper/src/test/java/dev/tfp/paper/bellows/**"
ui: true
in_game_steps:
  - "place tfp:bellows looking east: it faces west (toward the player); sneaking: it faces east"
plan:
  - "Seen in game 2026-12-23: no placement listener, so the facing property keeps its default north. TFC getStateForPlacement: facing = the look direction's opposite, or the look direction when sneaking. Same pattern as PowerLoomListener."
tests:
  - "paper: the placed facing per yaw and sneak"
done_criteria:
  - "A bellows placed by a player faces as TFC"
---

# PAR-METAL-30: Bellows facing on placement

Follow-up created by PAR-MECH-25. Follow `plans/parity/PROTOCOL.md`.
