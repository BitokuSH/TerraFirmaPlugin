---
id: PAR-DECO-41
title: "Rack extras: shelf placed items, lectern book, bookshelf power and signal, better carriers, waterlogging (follow-up of PAR-DECO-05)"
area: DECO
status: done
wave: 47
deps: [PAR-DECO-05]
size: M
aliases: ["was listed in STATUS.md as a second PAR-DECO-29 without an item file"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/blocks/wood/Wood.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/rack/**"
  - "paper/src/test/java/dev/tfp/paper/rack/**"
  - "tools/datagen/src/main/java/dev/tfp/datagen/rack/**"
  - "integration/craftengine/src/main/java/dev/tfp/integration/craftengine/device/**"
ui: true
in_game_steps:
  - "put items on a shelf and a book on a lectern; read a comparator next to a bookshelf; place a rack in water"
plan:
  - "Ledger rows of PAR-DECO-05 that name this follow-up."
tests:
  - "paper: rack"
done_criteria:
  - "shelf holds items, lectern holds a book and signals, bookshelf gives a comparator signal"
---

# PAR-DECO-41: Rack extras (follow-up of PAR-DECO-05)

All fields live in the front matter above. Follow `plans/parity/PROTOCOL.md`.

Done: the shelf holds an item per quadrant, the lectern a book (written books open), lectern and bookshelf give a comparator signal. Waterlogging, better carriers, TFC's rack sound and enchanting power are left as ledger divergences. Test: `RackMockBukkitTest`.
Pending in-game check (container cannot run client).
