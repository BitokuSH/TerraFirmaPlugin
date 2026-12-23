---
id: PAR-INFRA-75
title: "The two datagen tests PAR-INFRA-71 left red: carriers of blocks without collision, and explicit states outside the selector"
area: INFRA
status: open
wave: 57
deps: [PAR-INFRA-71]
size: L
aliases: ["found by PAR-INFRA-71"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/plant/BodyPlantBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/plant/EpiphytePlantBlock.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/hitbox/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/hitbox/**"
  - "docs/verification/PAR-INFRA-75/**"
ui: true
in_game_steps:
  - "swim through a kelp column and walk through a hanging vine: nothing blocks the player"
plan:
  - "HitboxCarrierTest.containers (real product bug): growing plants without collision in TFC (kelp, columns, kelp tree flower, plant_shape) sit on minecraft:cactus, which collides, and epiphytes on a colliding leaves pool. PAR-INFRA-71 tried the hard filter 'an empty TFC collision takes no colliding carrier' in HitboxCarrier.filter: the allocation then overflows (first at tfp:plant/artists_conk#eeast_*). Needs a carrier budget decision (which outlines share which non-colliding states)."
  - "GeneratedCarrierTest.everyExplicitStateInTheGeneratedYamlComesFromTheSelector: its premise (every explicit state is a HitboxDemands entry) no longer holds for renderer families and others written without a demand (18269 appearances: barrier 9426, red_mushroom 6712, cactus[age=10] 1542, ...), and its id list misses about 1650 of their ids and still names tfp:thatch (on a pool now). The size failure had hidden this. Decide: route those carriers through the selector, or declare them (as hitbox/FixedCarriers does for literals) and check them against the declaration; then rebuild the id list. The later assertions of that method (mappings, pool counts) are unverified."
tests:
  - "HitboxCarrierTest.containers and GeneratedCarrierTest pass"
done_criteria:
  - "Both tests pass without weakening, and no TFC state without collision is drawn on a colliding carrier"
---

# PAR-INFRA-75: Carriers without collision and the explicit-state guard

Follow-up created by PAR-INFRA-71. Follow `plans/parity/PROTOCOL.md`.
