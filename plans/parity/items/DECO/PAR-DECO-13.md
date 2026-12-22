---
id: PAR-DECO-13
title: "Potted plants and krummholz"
area: DECO
status: done
wave: 49
deps: [PAR-WORLD-12]
size: S
aliases: []
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/plant/KrummholzBlock.java"
files_owned:
  - "tools/datagen/src/main/java/dev/tfp/datagen/potted/**"
  - "content/generated/content/craftengine/tfp/configuration/potted/**"
ui: true
in_game_steps:
  - "tfp debug showcase potted"
plan:
  - "Generate potted variants and krummholz (with potted krummholz) blocks."
tests:
  - "datagen counts"
done_criteria:
  - "Showcase screenshot"
---

# PAR-DECO-13: Potted plants and krummholz

All fields live in the front matter above; the loop parses them. Paths in `tfc_refs` are relative to the TFC checkout (`/opt/tfc`, pinned commit in `docs/porting/ledger.md`). Follow `plans/parity/PROTOCOL.md`.

Scope note: `PottedBlocks` emits the 93 potted non-sapling plants (TFC's 98 potted blockstates minus the five fruit and banana saplings that their own families emit) and the five krummholz blocks (8 states each, `tip`, `snowy`, `bottom`), all on the `minecraft:barrier` carrier with TFC's models as item displays; TFC's loot tables are delegated to the runtime. The carriers in `HitboxDemands` (flower pot and column outlines), the krummholz behaviour (snow item, column freezing, tip and bottom updates, survival) and pot filling need files outside this item's globs and moved to PAR-DECO-33.

Pending in-game check (container cannot run client).

Done: `PottedBlocks`, one `Datagen.generate` line, `PottedBlocksTest` (1); ledger row and divergences.
