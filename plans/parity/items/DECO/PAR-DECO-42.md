---
id: PAR-DECO-42
title: "Thatch bed item (follow-up of PAR-DATA-26)"
area: DECO
status: done
wave: 59
deps: [PAR-DECO-34, PAR-DATA-26]
size: S
aliases: ["follow-up of PAR-DATA-26: the one TFC creative tab member still without a CE item"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/devices/ThatchBedBlock.java"
  - "src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/bed/**"
  - "paper/src/test/java/dev/tfp/paper/bed/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/bed/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/category/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/category/**"
ui: false
plan:
  - "Current: the thatch bed is a vanilla white bed with two item displays, built by using a hide on thatch (PAR-DECO-34). TFC also has a BedItem in its functional blocks tab; we have no tfp:thatch_bed item."
  - "Add the tfp:thatch_bed item (TFC models/item/thatch_bed.json) and place a thatch bed when it is used (BedStore record and displays), then remove the thatch_bed entry from CreativeTabs.FOLLOW_UPS."
  - "Done: tfp:thatch_bed item (datagen bed/ThatchBedRender) placed by paper/bed BedListener.onPlaceItem; CreativeTabs.FOLLOW_UPS empty; tests BedMockBukkitTest (+2), ThatchBedRenderTest (+1), CreativeTabsTest."
tests:
  - "paper: placing the item makes a tracked thatch bed; datagen: creative-tabs report has no unmapped member"
done_criteria:
  - "The item browser hands out a thatch bed item that places TFC's thatch bed"
---

# PAR-DECO-42: Thatch bed item (follow-up of PAR-DATA-26)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`.
