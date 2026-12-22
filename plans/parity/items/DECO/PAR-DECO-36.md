---
id: PAR-DECO-36
title: "Weather snow on krummholz (follow-up of PAR-DECO-33)"
area: DECO
status: open
wave: 51
deps: [PAR-DECO-33]
size: S
aliases: ["split from PAR-DECO-33: the snow service needs a hook for custom blocks"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/util/tracker/WeatherHelpers.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/weather/**"
  - "paper/src/test/java/dev/tfp/paper/weather/**"
ui: false
plan:
  - "When snow falls on or melts from a krummholz, set the column's snow with core `KrummholzRules.freezing` (TFC `updateFreezingInColumn`)."
tests:
  - "paper: snow cycle reaches krummholz (MockBukkit)"
done_criteria:
  - "krummholz columns freeze and thaw with the weather"
---

# PAR-DECO-36: Weather snow on krummholz (follow-up of PAR-DECO-33)

> Claimed: DECO B session, 2026-12-22

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`.
