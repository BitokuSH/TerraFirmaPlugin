---
id: PAR-INFRA-67
title: "Device use: the vanilla client's off-hand use after the main hand must not act on the device"
area: INFRA
status: done
wave: 49
deps: []
size: S
aliases: ["found by PAR-MECH-18 (2026-12-22): a windmill blade used on an axle was taken straight back out"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/devices/DeviceBlock.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/device/DeviceService.java"
  - "paper/src/test/java/dev/tfp/paper/device/**"
ui: false
in_game_steps: []
plan:
  - "A real vanilla client predicts no result for a click on a CraftEngine block, so it sends a second use with the off hand even when the server consumed the main hand's. A device that acts on an empty hand (take an item out, open a screen) then acts twice: after the last item of a stack goes in with the main hand, both hands are empty and the off-hand use takes it back. PAR-MECH-18 guards the windmill only (WindmillDevices.useWithItem). Guard it once in DeviceService.use: drop an OFF_HAND use with an empty off hand (no TFC device needs it: the empty main hand does the same), or drop an OFF_HAND use in the same tick as a consumed main-hand use."
  - "Check the Bukkit listeners that use an empty hand on CraftEngine blocks for the same."
  - "Done: DeviceService.use consumes the off-hand use on the same block within 150 ms of a consumed main-hand use; DeviceRoutingMockBukkitTest (new offHandFollowUpOfAConsumedUseReachesNoHandler), paper dev.tfp.paper.device.* green. Listeners outside DeviceService were not audited."
tests:
  - "MockBukkit: an empty off-hand use after a consumed main-hand use changes nothing"
done_criteria:
  - "No device acts a second time from the client's off-hand use"
---

# PAR-INFRA-67: Off-hand use on devices

All fields live in the front matter above; the loop parses them. Follow `plans/parity/PROTOCOL.md`.
