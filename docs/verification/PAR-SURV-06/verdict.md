# PAR-SURV-06 item size in game (run by PAR-SURV-11): FAIL (one criterion)
HEAD 98fa68a, Paper 1.21.11 headless server + vanilla 1.21.11 client, 2026-12-23.
- Tooltip "Very Heavy / Huge": PASS. Chest refuses the anvil by click, shift-click and number key, an ingot goes in: PASS (chest-*.png).
- Two anvils overburden: FAIL. CE block items have no TFC stack size, so anvils stack to 64 and one stack counts once (TFC counts stacks; very heavy items stack to 1). Fix is PAR-SURV-18 (not finished).
- Creative switch: not run.
