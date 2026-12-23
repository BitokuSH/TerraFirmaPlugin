# PAR-INFRA-51: PARTIAL pass (2026-12-23)

Paper 1.21.11 + client 1.21.11. Commands and observations: notes.md. 26.x was not run.

| Criterion | Result |
|---|---|
| No held-snow ghost on forge, quern, grill | Pass on 1.21.11 (no ghost in any frame; the client rendered slowly, so a very short flash could be missed) |
| No carrier flash when a hoe is used on the bellows (26.x) | Not run (26.x) |

Found: the floor under the bellows is culled, so terrain below shows through when the bellows moves (PAR-INFRA-74).
