---
id: PAR-HEAT-39
title: "Pot screen fluid band: TFC's tinted 24 x 6 sprite (or jam texture) over the pot drawing"
area: HEAT
status: done
wave: 51
deps: [PAR-HEAT-37]
size: S
aliases: ["found in game: the pot screen never drew TFC's fluid band"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/client/screen/PotScreen.java"
  - "src/main/java/net/dries007/tfc/common/recipes/SoupPotRecipe.java"
  - "src/main/resources/assets/tfc/textures/gui/fire_pit_cooking_pot.png"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/pot/gui/**"
  - "paper/src/test/java/dev/tfp/paper/pot/gui/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/potgui/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/potgui/**"
ui: false
plan:
  - "Done 2026-12-23: tfp:gui/pot_band glyph strip at window (131, 35), one frame per fluid or soup colour and per jam texture; PotBand picks the frame; PotScreenLink passes the output's frame (hub line). Tests: PotScreenArtTest (pixels), PotScreenLayoutTest. Pending in-game check (band screenshot step of PAR-HEAT-38)."
tests:
  - "PotScreenArtTest, PotScreenLayoutTest"
done_criteria:
  - "The band shows the output's or the tank's colour at TFC's place, none for an empty tank"
  - "Deferred check tracked in PAR-HEAT-38"
---

# PAR-HEAT-39: Pot screen fluid band

All fields live in the front matter above; the loop parses them. Follow `plans/parity/PROTOCOL.md`.
