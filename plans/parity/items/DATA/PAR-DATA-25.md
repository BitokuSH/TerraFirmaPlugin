---
id: PAR-DATA-25
title: "Paper 26.3 does not boot: the bootstrap datapack's trim materials and advancements are in the 1.21.11 format"
area: DATA
status: done
wave: 58
deps: [PAR-DATA-11, PAR-DATA-03]
size: S
aliases: ["found by PAR-MECH-19"]
tfc_refs:
  - "src/main/resources/data/tfc/trim_material"
  - "src/main/resources/data/tfc/advancement"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/registry/PaintingsAndTrims.java"
  - "tools/datagen/src/test/java/dev/tfp/datagen/registry/PaintingsAndTrimsTest.java"
  - "tools/datagen/src/main/java/dev/tfp/datagen/advancement/**"
ui: false
in_game_steps: []
plan:
  - "Done 2026-12-23: trim materials carry asset_name and palette_id (palettes also under textures/palettes/trim), only roots keep a background. datagen AdvancementsTest, PaintingsAndTrimsTest pass; Paper 26.3 and 1.21.11 boot with no registry errors (self-test run). Not checked in game: how a TFC trim looks on a 26.3 client."
  - "Seen 2026-12-23 on Paper 26.3 build 277: startup stops with 'Registry loading errors'. 14 trim materials fail with 'No key palette_id'; 113 non-root advancements fail with 'Only advancement roots can have background'. Compare both formats with the vanilla 26.3 data; write output that loads on 1.21.11 and 26.3 (per-version datapack output or overlay), and check `/tfp trim` and the armor_trims atlas on 26.3. More errors may follow once these two are fixed."
tests:
  - "datagen: no non-root advancement has display.background for 26.x; trim materials carry the field 26.x requires"
done_criteria:
  - "Paper 1.21.11 and 26.3 both boot with the built jar and load the datapack with no registry errors"
---

# PAR-DATA-25: Paper 26.3 does not boot

Follow-up created by PAR-MECH-19. Follow `plans/parity/PROTOCOL.md`.
