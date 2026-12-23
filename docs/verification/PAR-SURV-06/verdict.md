# PAR-SURV-06 item size in game (run by PAR-SURV-11): PASS
HEAD dfa6f9e, Paper 1.21.11 headless server + vanilla 1.21.11 client, 2026-12-23, after PAR-SURV-18.
- Tooltip "Very Heavy / Huge": PASS (r2-02; GUI scale 2 and 3 also in anvil_tooltip_gs2.png, anvil_stack_tooltip_gs3.png from the earlier run).
- Two anvils take separate slots: PASS (r2-03). Overburdened, cannot walk: PASS (r2-18, r2-19). Jumping not tried.
- One anvil: Exhausted and walking works: PASS (r2-06).
- Chest refuses the anvil by click, shift-click and number key, an ingot goes in: PASS (r2-10 to r2-13).
- Creative with two anvils walks: PASS with a weak measurement (moved 0.8 blocks in r2-17); back in survival overburdened again: PASS (r2-18).
The first run on 2026-12-23 failed the overburdened criterion because anvils stacked; PAR-SURV-18 fixed it.
