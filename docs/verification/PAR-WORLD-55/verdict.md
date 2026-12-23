# PAR-WORLD-55 verdict: PARTIAL, not passed (2026-12-23)

Paper 1.21.11 + client 1.21.11, plugin jar built from 2f23941. Steps and raw observations: notes.md.

| Criterion | Result |
|---|---|
| Dead forests and mangroves appear in their biomes | Not shown: neither found |
| Saplings and potted saplings show TFC textures | Pass (04) |
| Fallen leaves and twigs show textures, no collision | Not proven: walk test invalid (holes in the test floor) |
| Leaf decay drops fallen leaves and twigs | Not attempted |

Also seen: tree canopies draw as grey stone-like cubes (01), tracked in PAR-WORLD-71. No missing-texture blocks. The server log has
130 "Cannot allocate enough real block states" lines, tracked in PAR-INFRA-72.
