/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/items/RottenCompostItem.java @ c3b4d9536 (useOn)
 */
package dev.tfp.paper.farm.fertilizer;

import dev.tfp.core.crop.CropHarvest;
import dev.tfp.core.crop.CropPlant;
import dev.tfp.core.crop.CropType;
import dev.tfp.paper.advancement.criteria.AdvancementTriggerEvent;
import dev.tfp.paper.advancement.criteria.CriteriaMap;
import dev.tfp.paper.crop.CropIds;
import dev.tfp.paper.crop.CropWorld;
import dev.tfp.paper.device.DeviceKind;
import dev.tfp.paper.device.DeviceService;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

/**
 * PAR-DATA-24: rotten compost used on a living crop kills it (a full grown one leaves its mature dead block), with the
 * fertilizer sound and one item used up. Runs on the thread of the click, which owns the crop.
 */
public final class RottenCompostListener implements Listener {
    static final String ITEM = "tfp:rotten_compost";

    private final CustomBlocks blocks;
    private final Supplier<DeviceService> devices;
    private final CropWorld crops;
    private final Function<ItemStack, String> ids;

    /** @param ids our or the vanilla id of a stack, {@code ""} for none */
    public RottenCompostListener(CustomBlocks blocks, Supplier<DeviceService> devices, CropWorld crops, Function<ItemStack, String> ids) {
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.crops = Objects.requireNonNull(crops, "crops");
        this.ids = Objects.requireNonNull(ids, "ids");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack stack = event.getItem();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null || stack == null || event.getHand() == null
                || event.useItemInHand() == Event.Result.DENY || !ITEM.equals(ids.apply(stack))
                // vanilla: an item cannot be used on a block in adventure mode or by a spectator
                || player.getGameMode() == GameMode.ADVENTURE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (!kill(event.getClickedBlock(), player)) {
            return;
        }
        event.setCancelled(true);
        if (player.getGameMode() != GameMode.CREATIVE) {
            ItemStack left = stack.clone();
            left.setAmount(stack.getAmount() - 1);
            player.getInventory().setItem(event.getHand(), left.getAmount() <= 0 ? ItemStack.empty() : left);
        }
        AdvancementTriggerEvent.publish(player, CriteriaMap.ROTTEN_COMPOST); // TFC ROTTEN_COMPOST_KILL
    }

    @SuppressWarnings("unchecked")
    private boolean kill(Block clicked, Player player) {
        Block crop = blocks.stateAt(clicked).filter(s -> CropIds.type(s.id()).isPresent() && CropIds.isTop(s)).isPresent()
            ? clicked.getRelative(BlockFace.DOWN) : clicked;
        if (living(crop).isEmpty()) {
            return false;
        }
        // the crop is lazy: the visit brings its growth up to now (it may turn out to have died already)
        devices.get().neighbourChanged(crop);
        Optional<BlockStateRef> state = living(crop);
        if (state.isEmpty()) {
            return false;
        }
        CropType type = CropIds.type(state.get().id()).orElseThrow();
        if (!player.isSneaking() && ripe(type, state.get())) {
            return false; // TFC: the block's own use comes first, the fruit is picked
        }
        Optional<DeviceKind<?>> kind = devices.get().kinds().find(state.get().id());
        if (kind.isEmpty()) {
            return false;
        }
        Optional<CropPlant> plant = devices.get().edit(crop, (DeviceKind<CropPlant>) kind.get(), (record, now) -> record)
            .map(record -> record.state());
        if (plant.isEmpty()) {
            return false;
        }
        crops.die(crop, type, state.get(), plant.get().state().growth() >= 1f);
        FertilizerListener.sound(crop);
        return true;
    }

    private Optional<BlockStateRef> living(Block block) {
        return blocks.stateAt(block).filter(s -> CropIds.type(s.id()).isPresent() && !CropIds.isTop(s));
    }

    private static boolean ripe(CropType type, BlockStateRef state) {
        CropHarvest.Fruits fruits = CropHarvest.fruits(type);
        return fruits != null
            && CropHarvest.fruit(CropIds.age(state), type.stages().maxAge(), fruits.first() != null) != CropHarvest.Fruit.NONE;
    }
}
