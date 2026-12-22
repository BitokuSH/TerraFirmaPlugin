---
id: PAR-SURV-17
title: "Jug and glass bottle drinks add intoxication (the PAR-POT-07 call into PAR-SURV-08 was never made)"
area: SURV
status: done
wave: 28
deps: [PAR-SURV-08, PAR-POT-07]
size: S
aliases: ["follow-up of PAR-SURV-13 (2026-12-22 in-game run)"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/items/JugItem.java"
  - "src/generated/resources/data/tfc/tfc/drinkable/alcohol.json"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/jug/**"
  - "paper/src/test/java/dev/tfp/paper/jug/**"
ui: false
in_game_steps: []
plan:
  - "Done: JugListener reports each drink's fluid to IntoxicationService.drink (TFC Drinkable.onDrink); JugListenerMockBukkitTest aDrinkTellsTheIntoxicationHookTheFluid. In-game confirmation is PAR-SURV-13's."
tests:
  - "paper: a drink calls the hook, a refused drink does not"
done_criteria:
  - "Drinking beer from a jug or glass bottle adds 4000 ticks of intoxication"
---

# PAR-SURV-17: Jug and bottle drinks add intoxication

Follow `plans/parity/PROTOCOL.md`.
