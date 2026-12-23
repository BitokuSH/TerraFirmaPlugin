---
id: PAR-SURV-18
title: "CE items carry TFC's item_size stack size (metal anvils stack to 64, TFC limits very heavy items to 1)"
area: SURV
status: done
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
  - "Before: only foods, materials, pottery, drops and a few devices carried max_stack_size; CE block items (anvils included) stacked to 64."
  - "Done: ItemStackSizes post-pass in Datagen.generate (about 3500 entries gain a size; datagen test heap 3g); ItemSizes reads NeoForge c: members and vanilla parent tags; glass bottles 64 -> 16. Tests: ItemStackSizesTest, GlassBottleItemsTest. In-game anvil check: re-run PAR-SURV-11."
tests:
  - "datagen: anvils stack to 1, golden rows for blocks, logs, ingots, devices, bottles and unchanged explicit values"
done_criteria:
  - "Every datagen CE item has TFC's stack size; two anvils do not stack (in-game part: PAR-SURV-11)"
---

# PAR-SURV-18: TFC stack sizes on CE items

Follow `plans/parity/PROTOCOL.md`.
