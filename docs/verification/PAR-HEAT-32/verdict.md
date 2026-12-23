# PAR-HEAT-32: partial
HEAD 98fa68a, Paper 1.21.11 headless server + vanilla 1.21.11 client, 2026-12-23.
- Firebox screen with four coal (firebox-4-coal.png); firestarter held 6 s lights it (r2-firestarter-hold6s.png); a later run could not light it with the headless client.
- A crucible put onto the lit firebox read 0 C in one run (r2-crucible-info-10s.png); the firebox state at that moment was not confirmed. Not a bug: the self-test firebox.crucible now covers this order and passes on Paper (1414 C).
- Not run: kiln chamber with vessels, hot floor, comparator, hoppers (the first two are covered by firebox.kiln and unit tests only for heating).
