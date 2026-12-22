# Visual budget (PAR-DECO-15)

Re-check of the vanilla visual-state budget with every block family emitted so far (1,695 CE blocks, 1,971 appearances, 715
distinct visuals at `level-1` and `level-2`, 795 at `level-0`; datagen at TFC `c3b4d9536`, 2026-12-22). Source: the
generated `reports/visual-allocation-<profile>-<family>.md` and `visuals/index.json`. Guard: `VisualBudgetTest`
(`everyProfileKeepsTheSolidPoolReserveWithAllFamiliesLoaded`, plus the default-profile pool budgets) and
`ProfilePoolGuardTest` (every shipped allocation, pool by pool).

Rule: the CE `solid` auto-state pool keeps at least 500 slots free for other CraftEngine packs
(`Profile.SOLID_RESERVE_WARNING`).

## Free `solid` pool slots

| Profile | MC family | Nether/End off | Nether/End on |
|---|---|---|---|
| level-0 | 1.21 | 939 of 1289 | 1006 of 1289 |
| level-1 | 1.21 | 1019 of 1289 | 1086 of 1289 |
| level-2 (default) | 1.21 | 1019 of 1289 | 1086 of 1289 |
| level-0 | 26 | 1143 of 1489 | 1210 of 1489 |
| level-1 | 26 | 1223 of 1489 | 1290 of 1489 |
| level-2 (default) | 26 | 1223 of 1489 | 1290 of 1489 |

All twelve allocations are above the 500 reserve (the lowest margin is level-0 on 1.21 with Nether/End off: 939, 439 above).
Explicit states used (Nether/End off): 445 (1.21) and 449 (26) at level-1 and level-2, 445 and 449 at level-0 as well; the
identity, absent-clean and absent-minor pools are full by design, the overflow goes to `solid`.

## Decision

- Profiles stay `level-0`, `level-1`, `level-2` (ARCHITECTURE.md §9.1); no profile change is needed.
- Ores are overlays in every profile (NP-VIS-01), so the ore demand is 0 and does not enter the budget.
- Families that are not emitted yet and take budget when they land: none of the remaining DECO follow-ups adds full cubes
  (rope, boat, potted, krummholz and bed blocks use hitbox-only carriers); wood stairs and slabs reuse shared twins. Re-run
  the guard when PAR-DECO-16, PAR-DECO-18, PAR-DECO-19 and PAR-DECO-22 land (more rock and sandstone shapes).
