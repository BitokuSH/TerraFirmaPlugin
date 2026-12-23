---
id: PAR-SURV-18
title: "CE items carry TFC's item_size stack size (metal anvils stack to 64, TFC limits very heavy items to 1)"
area: SURV
status: open
wave: 29
deps: [PAR-SURV-06]
size: S
aliases: ["found by PAR-SURV-11's in-game run, 2026-12-23"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/component/size/ItemSizeManager.java"
  - "src/main/java/net/dries007/tfc/common/component/size/Weight.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/ItemStackSizes.java"
  - "tools/datagen/src/test/java/dev/tfp/datagen/ItemStackSizesTest.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/AssetPipeline.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/glassbottle/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/glassbottle/**"
  - "tools/datagen/build.gradle.kts"
ui: false
in_game_steps: []
plan:
  - "Not on the branch yet: a worker was stopped with this unfinished. One central datagen pass should give every emitted CE item TFC's stack size (block items included), keeping deliberate max_stack_size values; then re-run PAR-SURV-11."
tests:
  - "datagen: anvils stack to 1, a normal block to TFC's value"
done_criteria:
  - "Every datagen CE item has TFC's stack size; two anvils do not stack"
---

# PAR-SURV-18: TFC stack sizes on CE items

Follow `plans/parity/PROTOCOL.md`.
