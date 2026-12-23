---
id: PAR-DATA-26
title: "Items for the TFC creative tab members that have no CE item (follow-up of PAR-DATA-15)"
area: DATA
status: done
wave: 58
deps: [PAR-DATA-15]
size: M
aliases: ["follow-up of PAR-DATA-15: reports/creative-tabs.json entries owned by PAR-DATA-26"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/TFCCreativeTabs.java"
  - "src/main/java/net/dries007/tfc/common/items/TFCItems.java"
  - "src/main/java/net/dries007/tfc/common/blocks/TFCBlocks.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/blockitems/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/blockitems/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/category/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/category/**"
  # widened by the DATA area owner: double wild crop placement, the thatch bed follow-up
  - "paper/src/main/java/dev/tfp/paper/crop/wild/WildCropDevice.java"
  - "paper/src/test/java/dev/tfp/paper/crop/wild/WildCropPlaceTest.java"
  - "plans/parity/items/DECO/PAR-DECO-42.md"
ui: false
plan:
  - "Current (PAR-DATA-15, 2026-12-23): 97 TFC tab members have no CE item and no open owner, so /ce item browser cannot hand them out. The exact ids are in content/generated/content/reports/creative-tabs.json."
  - "Groups: 29 wild crops; 21 rock bricks; 20 wood lumber; 10 coral fans; 9 unfinished metal lamps; firepit, grill, pot, stove pot, dead bush, sea ice, icicle and thatch bed."
  - "For each group check first how players get the thing today (Paper-side item, vanilla stand-in, or nothing). Ship the missing CE item (and block where the block is not loaded) in the owning family's generator or a new one here; where that needs another area's files, split a follow-up per area. Items that TFC only has as a placed block with no useful item behaviour still need a browser entry."
  - "Remove each owner from CreativeTabs.DONE_WITHOUT_ITEM once its items exist."
  - "Done: blockitems/TabBlockItems (96 items, all but the thatch bed; no block states), dead_bush id lookup fix, double wild crop top half on placement and its survival; thatch bed split to PAR-DECO-42. Tests: TabBlockItemsTest, CreativeTabsTest, WildCropPlaceTest. In-game check of placing pending."
tests:
  - "tools/datagen: no member of reports/creative-tabs.json is owned by PAR-DATA-26"
done_criteria:
  - "Every TFC creative tab member is in its browser category or owned by an open parity item or NOT-PARITY entry other than this one"
---

# PAR-DATA-26: Items for the creative tab members without a CE item

All fields live in the front matter above; the loop parses them. Follow `plans/parity/PROTOCOL.md`.
