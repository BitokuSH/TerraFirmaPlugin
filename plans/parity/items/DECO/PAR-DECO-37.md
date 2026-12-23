---
id: PAR-DECO-37
title: "Chest extras, third part: trapped chest signal, waterlogging, better carrier, screen title (follow-up of PAR-DECO-27)"
area: DECO
status: done
wave: 49
deps: [PAR-DECO-27]
size: M
aliases: ["split from PAR-DECO-27: what needs files outside the chest globs"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/wood/TFCTrappedChestBlock.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/chest/**"
  - "paper/src/test/java/dev/tfp/paper/chest/**"
  - "paper/src/main/java/dev/tfp/paper/integration/craftengine/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/chest/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/device/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/hitbox/**"
ui: true
in_game_steps:
  - "place a trapped chest next to a lamp; open it; place a chest in water"
plan:
  - "Trapped chest: redstone signal equal to the viewers (CraftEngine signal behaviour or a powered property)."
  - "Waterlogging on every chest variant; a 14 x 14 x 14 carrier (15 wide halves) instead of the barrier; the screen title shows the chest's custom name."
tests:
  - "paper: signal; datagen: waterlogged variants and carriers"
done_criteria:
  - "a trapped chest powers a lamp while open and a chest holds water"
---

# PAR-DECO-37: Chest extras, third part (follow-up of PAR-DECO-27)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`.

Done: trapped chest signal (`tfp:device` behaviour), waterlogging on placement into water, the custom name as screen title. The 14 x 14 x 14 carrier stays a barrier (no free state, ledger).
Pending in-game check (container cannot run client).
