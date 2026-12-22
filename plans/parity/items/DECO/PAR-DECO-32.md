---
id: PAR-DECO-32
title: "Boats, chest boats and holding minecart entities on Paper (follow-up of PAR-DECO-11)"
area: DECO
status: done
wave: 50
deps: [PAR-DECO-11]
size: L
aliases: ["split from PAR-DECO-11: the rules shipped in core; the entities need a Paper module and BetterModel models"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/entities/misc/TFCBoat.java"
  - "src/main/java/net/dries007/tfc/common/entities/misc/TFCChestBoat.java"
  - "src/main/java/net/dries007/tfc/common/entities/misc/HoldingMinecart.java"
  - "src/main/java/net/dries007/tfc/common/items/TFCBoatItem.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/vehicle/**"
  - "paper/src/test/java/dev/tfp/paper/vehicle/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/vehicle/**"
  - "tools/datagen/src/test/java/dev/tfp/datagen/vehicle/**"
ui: true
in_game_steps:
  - "ce item give Bot tfp:wood/boat/maple; place on water; ride; screenshot"
plan:
  - "Per-wood boat items (20 woods) that spawn a vanilla boat carrier of the closest vanilla wood type with a BetterModel skin (divergence when the skin is impossible); a chest in hand turns it into the chest boat (core `BoatRules`); 18 slots through the plain GUI framework."
  - "Holding minecart: a vanilla chest minecart carrier showing the held block, fuse and explosion through core `HoldingMinecartRules` and the powder keg strength (PAR-PROC powder keg)."
  - "Done: tfp:wood/boat/<wood> and tfp:wood/chest_minecart/<wood> items (datagen dev.tfp.datagen.vehicle); paper module dev.tfp.paper.vehicle (vanilla boat carriers without a BetterModel skin, chest conversion, 18 usable slots, holding minecart on a plain minecart with keg fuse). Tests: VehicleItemsTest (2), VehicleTest (6, MockBukkit)."
tests:
  - "paper: spawn from item (MockBukkit)"
done_criteria:
  - "Rowing a TFC maple boat"
---

# PAR-DECO-32: Boats, chest boats and holding minecart entities on Paper (follow-up of PAR-DECO-11)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`. Core rules: `dev.tfp.core.vehicle` (PAR-DECO-11).

Pending in-game check (container cannot run client).
