/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Ported from TerraFirmaCraft (https://github.com/TerraFirmaCraft/TerraFirmaCraft),
 * file: src/main/java/net/dries007/tfc/common/blocks/ThatchBedBlock.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/common/blockentities/ThatchBedBlockEntity.java @ c3b4d9536
 * file: src/main/java/net/dries007/tfc/util/InteractionManager.java @ c3b4d9536 (THATCH_BED_HIDES)
 */
package dev.tfp.paper.bed;

import com.destroystokyo.paper.event.player.PlayerSetSpawnEvent;
import dev.tfp.core.bed.ThatchBedRules;
import dev.tfp.core.world.Direction;
import dev.tfp.paper.device.StackCodec;
import dev.tfp.paper.integration.BlockStateRef;
import dev.tfp.paper.integration.CustomBlocks;
import dev.tfp.paper.integration.CustomItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import org.bukkit.ExplosionResult;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Bed;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;

/**
 * PAR-DECO-34 (and the bed item, PAR-DECO-42): the thatch bed. The server block is a vanilla white bed (only a real bed block can be slept in) marked by
 * {@link BedStore} and drawn over with TFC's model. Events run on the bed's region thread; the two halves are neighbours.
 */
final class BedListener implements Listener {
    /** PAR-DECO-42: TFC's {@code BedItem} of the thatch bed. */
    static final String BED_ITEM = "tfp:thatch_bed";
    /** What a bed placed from the item is made of ({@code ThatchBedBlock.setPlacedBy}). */
    static final String DEFAULT_THATCH = "tfp:thatch";
    static final String DEFAULT_HIDE = "tfp:large_raw_hide";

    private final ThatchBedRules.Config config;
    private final BedStore store;
    private final BedDisplays displays;
    private final CustomItems items;
    private final CustomBlocks blocks;
    private final Predicate<Block> thatch;
    private final Predicate<ItemStack> hide;
    private final StackCodec codec;
    private final BiConsumer<Player, String> message;

    BedListener(ThatchBedRules.Config config, BedStore store, BedDisplays displays, CustomItems items, CustomBlocks blocks,
            Predicate<Block> thatch, Predicate<ItemStack> hide, StackCodec codec, BiConsumer<Player, String> message) {
        this.config = config;
        this.store = store;
        this.displays = displays;
        this.items = items;
        this.blocks = blocks;
        this.thatch = thatch;
        this.hide = hide;
        this.codec = codec;
        this.message = message;
    }

    /** The head block of the marked bed {@code block} belongs to. */
    Optional<Block> headOf(Block block) {
        if (!(block.getBlockData() instanceof Bed bed) || block.getType() != Material.WHITE_BED) {
            return Optional.empty();
        }
        Block head = bed.getPart() == Bed.Part.HEAD ? block : block.getRelative(bed.getFacing());
        return store.get(head).isPresent() ? Optional.of(head) : Optional.empty();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || clicked == null || event.getHand() == null
                || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack held = event.getItem();
        boolean sneakingWithItem = player.isSneaking() && !StackCodec.isEmpty(held);
        if (event.getHand() == EquipmentSlot.HAND && !sneakingWithItem) {
            Optional<Block> head = headOf(clicked);
            if (head.isPresent()) {
                use(event, player, head.get());
                return;
            }
        }
        if (!StackCodec.isEmpty(held) && hide.test(held) && thatch.test(clicked)) {
            build(event, player, clicked, held);
        }
    }

    private void use(PlayerInteractEvent event, Player player, Block head) {
        World world = head.getWorld();
        Bed data = (Bed) head.getBlockData();
        ThatchBedRules.Use use = ThatchBedRules.use(false, world.getEnvironment() == World.Environment.NORMAL,
            data.isOccupied(), false, world.isThundering(), config);
        switch (use) {
            // vanilla's bed use does these: sleeping (and setting the spawn), the occupied message and waking villagers
            case SLEEP, KICK_VILLAGER, OCCUPIED_MESSAGE -> {
                return;
            }
            case THUNDERING_MESSAGE -> message.accept(player, "thatch_bed.thundering");
            case SET_SPAWN_ONLY -> {
                message.accept(player, "thatch_bed.use_no_sleep_spawn");
                Location at = head.getLocation();
                at.setYaw(0f);
                player.setRespawnLocation(at, false);
            }
            case NOTHING -> message.accept(player, "thatch_bed.use_no_sleep_no_spawn");
            case EXPLODE -> {
                destroy(head);
                world.createExplosion(head.getLocation().add(0.5, 0.5, 0.5), 7f, true, true);
            }
            default -> {
                return;
            }
        }
        event.setCancelled(true);
    }

    private void build(PlayerInteractEvent event, Player player, Block base, ItemStack held) {
        GameMode mode = player.getGameMode();
        if (mode != GameMode.SURVIVAL && mode != GameMode.CREATIVE) {
            return;
        }
        event.setCancelled(true);
        Block playerBlock = player.getLocation().getBlock();
        Direction facing = facing(player.getLocation().getYaw());
        Direction towards = ThatchBedRules.buildBed(true, true, playerBlock.equals(base), facing,
            d -> thatch.test(base.getRelative(face(d))), d -> playerBlock.equals(base.getRelative(face(d))));
        if (towards == null) {
            return;
        }
        BlockFace dir = face(towards);
        Block head = base.getRelative(dir);
        ItemStack top = held.clone();
        top.setAmount(1);
        BedStore.Bed record = new BedStore.Bed(thatchId(head), thatchId(base), codec.encode(top).bytes());
        place(head, base, dir, record);
        consumeOne(player, event.getHand(), held);
    }

    /**
     * The thatch bed item, placed like vanilla's {@code BedItem}: the foot in the clicked spot (or against the clicked
     * face), the head one further in the player's direction. After the other listeners, so a click that a device or a
     * protection plugin took places nothing; a block with a use of its own takes the click unless the player sneaks.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    @SuppressWarnings("deprecation") // Material.isInteractable: the closest Bukkit answer to "the block has a use"
    public void onPlaceItem(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        ItemStack held = event.getItem();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || clicked == null || event.getHand() == null
                || StackCodec.isEmpty(held) || !items.idOf(held).map(BED_ITEM::equals).orElse(false)
                || event.useInteractedBlock() == Event.Result.DENY || event.useItemInHand() == Event.Result.DENY) {
            return;
        }
        Player player = event.getPlayer();
        GameMode mode = player.getGameMode();
        if (mode != GameMode.SURVIVAL && mode != GameMode.CREATIVE
                || !player.isSneaking() && blocks.stateAt(clicked).isEmpty() && clicked.getType().isInteractable()) {
            return;
        }
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        Block foot = free(clicked) ? clicked : clicked.getRelative(event.getBlockFace());
        BlockFace dir = face(facing(player.getLocation().getYaw()));
        Block head = foot.getRelative(dir);
        if (!free(foot) || !free(head) || obstructed(foot) || obstructed(head)) {
            return;
        }
        byte[] top = items.create(DEFAULT_HIDE, 1).map(hideStack -> codec.encode(hideStack).bytes()).orElse(new byte[0]);
        place(head, foot, dir, new BedStore.Bed(DEFAULT_THATCH, DEFAULT_THATCH, top));
        head.getWorld().playSound(head.getLocation().add(0.5, 0.5, 0.5), Sound.BLOCK_GRASS_PLACE, 1f, 0.8f);
        consumeOne(player, event.getHand(), held);
    }

    private boolean free(Block block) {
        return block.isReplaceable() && blocks.stateAt(block).isEmpty();
    }

    /** Vanilla's placement check: no living entity inside the bed's 9/16 high box. */
    private static boolean obstructed(Block block) {
        BoundingBox box = new BoundingBox(block.getX(), block.getY(), block.getZ(),
            block.getX() + 1, block.getY() + 9 / 16.0, block.getZ() + 1);
        return !block.getWorld().getNearbyEntities(box, e -> e instanceof LivingEntity
            && !(e instanceof Player p && p.getGameMode() == GameMode.SPECTATOR) && e.getBoundingBox().overlaps(box)).isEmpty();
    }

    private void place(Block head, Block foot, BlockFace dir, BedStore.Bed record) {
        foot.setBlockData(bedData(Bed.Part.FOOT, dir), false);
        head.setBlockData(bedData(Bed.Part.HEAD, dir), false);
        store.put(head, record);
        displays.show(head, foot, dir);
    }

    private static void consumeOne(Player player, EquipmentSlot hand, ItemStack held) {
        if (player.getGameMode() != GameMode.CREATIVE) {
            held.setAmount(held.getAmount() - 1);
            player.getInventory().setItem(hand, held.getAmount() <= 0 ? null : held);
        }
        player.swingHand(hand);
    }

    private String thatchId(Block block) {
        return blocks.stateAt(block).map(BlockStateRef::id).orElse(DEFAULT_THATCH);
    }

    private static Bed bedData(Bed.Part part, BlockFace facing) {
        Bed data = (Bed) Material.WHITE_BED.createBlockData();
        data.setPart(part);
        data.setFacing(facing);
        return data;
    }

    /** The player's horizontal direction: yaw 0 looks south. */
    static Direction facing(float yaw) {
        return switch (Math.floorMod(Math.round(yaw / 90f), 4)) {
            case 1 -> Direction.WEST;
            case 2 -> Direction.NORTH;
            case 3 -> Direction.EAST;
            default -> Direction.SOUTH;
        };
    }

    static BlockFace face(Direction d) {
        return BlockFace.valueOf(d.name());
    }

    /** Removes both halves and the record, and drops the hide and the two thatch blocks ({@code destroyBed}). */
    void destroy(Block head) {
        Optional<BedStore.Bed> record = store.get(head);
        if (record.isEmpty()) {
            return;
        }
        BlockFace facing = head.getBlockData() instanceof Bed bed ? bed.getFacing() : null;
        Block foot = facing == null ? null : head.getRelative(facing.getOppositeFace());
        store.remove(head);
        displays.hide(head);
        head.setType(Material.AIR, false);
        if (foot != null) {
            displays.hide(foot);
            if (foot.getType() == Material.WHITE_BED) {
                foot.setType(Material.AIR, false);
            }
        }
        drop(head, record.get());
    }

    private void drop(Block at, BedStore.Bed record) {
        List<ItemStack> drops = new ArrayList<>(3);
        if (record.hide().length > 0) {
            drops.add(codec.decode(dev.tfp.core.device.ItemBlob.of(record.hide())));
        }
        items.create(record.headThatch(), 1).ifPresent(drops::add);
        items.create(record.footThatch(), 1).ifPresent(drops::add);
        Location l = at.getLocation().add(0.5, 0.5, 0.5);
        drops.forEach(stack -> at.getWorld().dropItemNaturally(l, stack));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        headOf(event.getBlock()).ifPresent(head -> {
            event.setDropItems(false);
            destroy(head);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        headOf(event.getBlock()).ifPresent(head -> {
            event.setCancelled(true);
            destroy(head);
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (event.getExplosionResult() == ExplosionResult.DESTROY
                || event.getExplosionResult() == ExplosionResult.DESTROY_WITH_DECAY) {
            explode(event.blockList());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        explode(event.blockList());
    }

    private void explode(List<Block> list) {
        List<Block> heads = new ArrayList<>();
        list.removeIf(block -> {
            Optional<Block> head = headOf(block);
            head.ifPresent(h -> {
                if (!heads.contains(h)) {
                    heads.add(h);
                }
            });
            return head.isPresent();
        });
        heads.forEach(this::destroy);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(b -> headOf(b).isPresent())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(b -> headOf(b).isPresent())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawnSet(PlayerSetSpawnEvent event) {
        Location l = event.getLocation();
        if (!config.enableSpawnSetting() && event.getCause() == PlayerSetSpawnEvent.Cause.BED && l != null
                && headOf(l.getBlock()).isPresent()) {
            event.setCancelled(true); // TFC restores the previous respawn point after sleeping
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnter(PlayerBedEnterEvent event) {
        if (event.getBedEnterResult() == PlayerBedEnterEvent.BedEnterResult.OK && headOf(event.getBed()).isPresent()) {
            message.accept(event.getPlayer(),
                config.enableSpawnSetting() ? "thatch_bed.use_sleep_spawn" : "thatch_bed.use_sleep_no_spawn");
        }
    }
}
