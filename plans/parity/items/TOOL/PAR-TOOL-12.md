---
id: PAR-TOOL-12
title: "Chisel use that starts a real collapse is aborted (follow-up of PAR-TOOL-09)"
area: TOOL
status: done
wave: 48
deps: [PAR-TOOL-09, PAR-PHYS-07]
size: S
aliases: ["follow-up of PAR-TOOL-09"]
tfc_refs:
  - "src/main/java/net/dries007/tfc/common/items/ChiselItem.java"
  - "src/main/java/net/dries007/tfc/common/recipes/CollapseRecipe.java"
files_owned:
  - "paper/src/main/java/dev/tfp/paper/collapse/**"
  - "paper/src/test/java/dev/tfp/paper/collapse/**"
  - "paper/src/main/java/dev/tfp/paper/chisel/**"
  - "paper/src/test/java/dev/tfp/paper/chisel/**"
ui: false
in_game_steps: []
plan:
  - "TFC's ChiselItem.useOn returns before placing, giving or damaging anything when CollapseRecipe.tryTriggerCollapse is true (a real collapse). CollapseService.trigger(Block) decides on a worker and returns nothing, so PAR-TOOL-09 triggers it and chisels anyway."
  - "Add a variant of CollapseService.trigger that completes with whether a real collapse was decided (false for none, fake, unloaded or a block without the tag), and apply the chisel use in its continuation on the block's owner thread, with the existing re-validation of the block and the tools."
  - "Done: CollapseService.trigger completes with whether a real collapse was decided; ChiselListener applies the use in its continuation and drops it (hit sound only, no cooldown) on a real one. Tests: ChiselMockBukkitTest +2, CollapseMockBukkitTest assertions on the outcome."
tests:
  - "paper: a real collapse leaves the block, the chisel and the inventory unchanged; a fake one or none chisels"
done_criteria:
  - "A chisel use that starts a real collapse does not chisel the block"
---

# PAR-TOOL-12: Chisel use that starts a real collapse is aborted
Follow-up created by PAR-TOOL-09. Follow `plans/parity/PROTOCOL.md`.
