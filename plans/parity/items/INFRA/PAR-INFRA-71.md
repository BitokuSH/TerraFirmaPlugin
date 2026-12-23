---
id: PAR-INFRA-71
title: "Restore a green ./gradlew check"
area: INFRA
status: open
wave: 56
deps: [PAR-INFRA-51]
size: L
aliases: ["named by PAR-INFRA-51's verification note"]
tfc_refs:
  - "src/main/java/net/dries007/tfc"
files_owned:
  - "core/src/**"
  - "paper/src/**"
  - "tools/datagen/src/**"
  - "dist/src/**"
ui: false
in_game_steps: []
plan:
  - "The shared branch is red: checkLicenseHeaders in core, paper and tools:datagen; core/paper/dist test failures; datagen test failures (several stop at their first failing assertion and hide later ones, including expectations changed by PAR-INFRA-51). Judge each: a product bug is fixed in the code, a stale pin is updated only after checking TFC or the intended change. No test is deleted, skipped or weakened; work that needs a design decision or belongs to a claimed item becomes a follow-up."
tests:
  - "./gradlew check -Ptfc.checkout=/opt/tfc with generated content"
done_criteria:
  - "./gradlew check is green on the shared branch"
---

# PAR-INFRA-71: Restore a green ./gradlew check

> Claimed: PAR-INFRA-71 worker (session_011osUp7HQecRq5FGnD5Lu9X), 2026-12-23

Follow `plans/parity/PROTOCOL.md`.
