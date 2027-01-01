package com.sophisticatedpots;

import net.minecraft.tags.TagKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.world.ChunkWatchEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.ITickableUpgrade;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.CookingLogic;
import net.p3pp3rf1y.sophisticatedcore.upgrades.cooking.ICookingUpgrade;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class PotEvents {
    /** The pot wrench and other mods' wrenches. */
    static final TagKey<Item> WRENCHES =
            ItemTags.create(new ResourceLocation(SophisticatedPots.ID, "wrenches"));
    private static final int FIRST_OUTPUT = 2;
    private static final int OUTPUT_END = 14;
    private final Random random = new Random();
    private final Map<UUID, Net.State> shown = new HashMap<>();
    /** The last look sent for each pot. */
    private final Map<BlockEntity, CompoundTag> looks = new HashMap<>();

    // Runs after block entities, so a freshly grown crop is collected before the pot's own harvest.
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isClientSide) return;
        Level level = event.world;
        if (level.getGameTime() % 5 == 0) sendLooks(level);
        for (Map.Entry<BlockEntity, PotData> active : new ArrayList<>(PotData.ACTIVE.entrySet())) {
            BlockEntity be = active.getKey();
            if (be.getLevel() != level) {
                // Client copies of a pot also load this data; the server never needs them.
                if (be.getLevel() != null && be.getLevel().isClientSide) PotData.ACTIVE.remove(be);
                continue;
            }
            // Held directly: a removed pot no longer hands out its capabilities.
            PotData data = active.getValue();
            if (be.isRemoved()) {
                PotData.ACTIVE.remove(be);
                BlockPos pos = be.getBlockPos();
                // Removed but the block is still a pot means the chunk unloaded.
                if (level.isLoaded(pos) && !level.getBlockState(pos).is(be.getBlockState().getBlock())) {
                    Pot removed = Pot.of(be);
                    if (removed != null) {
                        spill(level, pos, PotStorage.of(data, removed.upgradeSlots()));
                        data.overflow.forEach(stack -> pop(level, pos, stack));
                        data.overflow.clear();
                        spillTier(level, pos, data);
                    }
                }
                continue;
            }
            Pot pot = Pot.of(be);
            if (pot == null) continue;
            PotStorage storage = PotStorage.of(data, pot.upgradeSlots());
            if (!data.overflow.isEmpty()) {
                for (ItemStack stack : data.overflow) pop(level, be.getBlockPos(), stack);
                data.overflow.clear();
                data.changed();
            }
            if (data.hasUpgrades()) {
                if (storage.hasRoom() && pot.ready()) {
                    harvest(pot, data, storage);
                } else if (!pot.ready()) {
                    data.waiting = null;
                }
                BlockPos pos = be.getBlockPos();
                storage.getUpgradeHandler().getWrappersThatImplement(ITickableUpgrade.class)
                        .forEach(upgrade -> upgrade.tick(null, level, pos));
                if (level.getGameTime() % 10 == 0) {
                    takeFuelFromHoppers(level, pos, pot, storage);
                    growExtraPlants(pot, data, storage, 10);
                }
                // The upgraded storage replaces the pot's own output slots, so empty those into it.
                collectOutputs(pot.container(), storage);
                if (pot.isHopper() && level.getGameTime() % PotConfig.TRANSFER_INTERVAL.get() == 0) {
                    PotSides.transfer(level, pos, be, data);
                }
            } else if (data.viewers <= 0) {
                // Last upgrade removed: hand the items back to the pot's own slots.
                feedOutputs(pot.container(), data, storage);
            }
        }
    }

    /** The tier pots' extra pairs grow here, each on its own clock. */
    private void growExtraPlants(Pot pot, PotData data, PotStorage storage, int ticks) {
        for (int pair = 0; pair < PotTier.extraPairs(data.tier); pair++) {
            ItemStack soil = data.plants.getItem(pair * 2);
            ItemStack seed = data.plants.getItem(pair * 2 + 1);
            int needed = soil.isEmpty() || seed.isEmpty() ? -1 : pot.growthTicks(soil, seed);
            String planted = needed < 0 ? "" : soil.getItem().getRegistryName() + "+" + seed.getItem().getRegistryName();
            if (!planted.equals(data.growing[pair])) {
                data.growing[pair] = planted;
                data.growth[pair] = 0;
            }
            if (needed < 0) continue;
            data.growth[pair] = Math.min(needed, data.growth[pair] + ticks);
            if (data.growth[pair] >= needed && storage.hasRoom()) {
                boolean any = false;
                boolean stored = false;
                for (ItemStack drop : pot.drops(random, seed)) {
                    if (drop.isEmpty()) continue;
                    any = true;
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(
                            storage.getInventoryForInputOutput(), drop.copy(), false);
                    stored |= rest.getCount() < drop.getCount();
                }
                if (stored || !any) data.growth[pair] = 0;
            }
            data.changed();
        }
    }

    private void spillTier(Level level, BlockPos pos, PotData data) {
        for (int slot = 0; slot < data.plants.getContainerSize(); slot++) {
            Block.popResource(level, pos, data.plants.getItem(slot).copy());
        }
        for (int tier = 1; tier <= data.tier; tier++) {
            Block.popResource(level, pos, new ItemStack(tierItem(tier)));
        }
    }

    private static Item tierItem(int tier) {
        return ForgeRegistries.ITEMS.getValue(
                new ResourceLocation(SophisticatedPots.ID, PotTier.NAMES[tier] + "_pot_upgrade"));
    }

    private void applyTier(Player player, Pot pot, PotData data, ItemStack held, int tier) {
        if (data.tier >= tier) {
            message(player, "This pot already has that tier");
        } else if (data.tier < tier - 1) {
            message(player, "Needs the " + PotTier.NAMES[tier - 1] + " upgrade first");
        } else {
            data.tier = tier;
            data.storage = null; // rebuilt with the new size
            data.waiting = null;
            if (!player.getAbilities().instabuild) held.shrink(1);
            data.changed();
            message(player, "Pot upgraded to " + PotTier.NAMES[tier]);
        }
    }

    /** A vanilla hopper pointing into the pot fills the furnace upgrades' fuel slots. */
    private void takeFuelFromHoppers(Level level, BlockPos pos, Pot pot, PotStorage storage) {
        // Hopper pots answer a hopper themselves, side by side; see PotSides.
        if (pot.isHopper()) return;
        UpgradeHandler upgrades = storage.getUpgradeHandler();
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) continue;
            if (!(level.getBlockEntity(pos.relative(side)) instanceof HopperBlockEntity hopper)) continue;
            BlockState state = hopper.getBlockState();
            if (state.getValue(HopperBlock.FACING) != side.getOpposite() || !state.getValue(HopperBlock.ENABLED)) {
                continue;
            }
            upgrades.getWrappersThatImplement(MultiCookingWrapper.class)
                    .forEach(upgrade -> drain(hopper, upgrade.fuel(), 0));
            upgrades.getWrappersThatImplement(ICookingUpgrade.class).forEach(upgrade ->
                    drain(hopper, upgrade.getCookingLogic().getCookingInventory(), CookingLogic.FUEL_SLOT));
        }
    }

    /** Moves what the fuel slot will take; it refuses anything that does not burn. */
    private static void drain(HopperBlockEntity hopper, IItemHandler target, int targetSlot) {
        for (int slot = 0; slot < hopper.getContainerSize(); slot++) {
            ItemStack offered = hopper.getItem(slot);
            if (offered.isEmpty()) continue;
            int moved = offered.getCount() - target.insertItem(targetSlot, offered.copy(), false).getCount();
            if (moved > 0) {
                hopper.removeItem(slot, moved);
                hopper.setChanged();
            }
        }
    }

    private void spill(Level level, BlockPos pos, PotStorage storage) {
        for (IItemHandler handler : List.of(storage.getUpgradeHandler(), storage.getInventoryHandler())) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                pop(level, pos, handler.getStackInSlot(slot));
            }
        }
    }

    /** Drops a stack that may be larger than usual, in normal sized pieces. */
    private static void pop(Level level, BlockPos pos, ItemStack held) {
        int left = held.getCount();
        while (left > 0) {
            ItemStack stack = held.copy();
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            left -= stack.getCount();
            Block.popResource(level, pos, stack);
        }
    }

    private void harvest(Pot pot, PotData data, PotStorage storage) {
        List<ItemStack> drops = data.waiting != null ? data.waiting : pot.drops(random);
        boolean any = false;
        boolean stored = false;
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            any = true;
            // Filter, void, stack and compacting upgrades act inside the insertion.
            ItemStack rest = ItemHandlerHelper.insertItemStacked(
                    storage.getInventoryForInputOutput(), drop.copy(), false);
            stored |= rest.getCount() < drop.getCount();
        }
        // Memorised slots can refuse the whole harvest: leave the crop grown until something fits.
        if (any && !stored) {
            data.waiting = drops;
            return;
        }
        data.waiting = null;
        pot.resetGrowth();
    }

    /** Moves stored items into the pot's own output slots, where hoppers and the GUI see them. */
    private void feedOutputs(Container container, PotData data, PotStorage storage) {
        InventoryHandler stored = storage.getInventoryHandler();
        boolean moved = false;
        for (int from = 0; from < stored.getSlots(); from++) {
            for (int slot = FIRST_OUTPUT; slot < OUTPUT_END; slot++) {
                ItemStack entry = stored.getStackInSlot(from);
                if (entry.isEmpty()) break;
                ItemStack current = container.getItem(slot);
                if (!current.isEmpty() && !ItemStack.isSameItemSameTags(current, entry)) continue;
                int amount = Math.min(entry.getMaxStackSize() - current.getCount(), entry.getCount());
                if (amount <= 0) continue;
                ItemStack next = entry.copy();
                next.setCount(current.getCount() + amount);
                container.setItem(slot, next);
                ItemStack rest = entry.copy();
                rest.setCount(entry.getCount() - amount);
                stored.setStackInSlot(from, rest);
                moved = true;
            }
        }
        if (moved) container.setChanged();
        data.changed();
    }

    /** Moves anything in the pot's own output slots into the upgraded storage. */
    private void collectOutputs(Container container, PotStorage storage) {
        boolean moved = false;
        for (int slot = FIRST_OUTPUT; slot < OUTPUT_END; slot++) {
            ItemStack current = container.getItem(slot);
            if (current.isEmpty()) continue;
            ItemStack rest = ItemHandlerHelper.insertItemStacked(
                    storage.getInventoryForInputOutput(), current.copy(), false);
            if (rest.getCount() == current.getCount()) continue;
            container.setItem(slot, rest);
            moved = true;
        }
        if (moved) container.setChanged();
    }

    // Keeps the screen's panel up to date while a pot is open.
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (player.level.getGameTime() % 5 == 0) sendProgress(player);
        if (!Menus.isPotMenu(player.containerMenu)) {
            shown.remove(player.getUUID());
            return;
        }
        BlockEntity be = Menus.pot(player.containerMenu);
        Pot pot = be == null ? null : Pot.of(be);
        if (pot == null) return;
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        if (data == null) return;
        if (data.hasUpgrades()) {
            PotMenu.open(player, be, pot, data);
            return;
        }
        Net.State state = new Net.State(player.containerMenu.containerId, ScreenActions.snapshot(pot));
        if (!state.equals(shown.put(player.getUUID(), state))) {
            Net.send(player, state);
        }
    }

    /** The growth figures under the planting slots of the pot the player has open. */
    private void sendProgress(ServerPlayer player) {
        BlockEntity be = null;
        if (player.containerMenu instanceof PotMenu menu) {
            be = menu.getBlockPosition().map(player.level::getBlockEntity).orElse(null);
        } else if (Menus.isPotMenu(player.containerMenu)) {
            be = Menus.pot(player.containerMenu);
        }
        Pot pot = be == null ? null : Pot.of(be);
        if (pot == null) return;
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        if (data == null) return;
        byte[] percent = new byte[1 + PotTier.extraPairs(data.tier)];
        percent[0] = (byte) pot.progress();
        for (int pair = 0; pair < percent.length - 1; pair++) {
            ItemStack soil = data.plants.getItem(pair * 2);
            ItemStack seed = data.plants.getItem(pair * 2 + 1);
            int needed = soil.isEmpty() || seed.isEmpty() ? -1 : pot.growthTicks(soil, seed);
            percent[pair + 1] = (byte) (needed <= 0 ? -1 : Math.min(100, data.growth[pair] * 100L / needed));
        }
        Net.send(player, new Net.Progress(player.containerMenu.containerId, percent));
    }

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getWorld().isClientSide) return;
        BlockEntity be = event.getWorld().getBlockEntity(event.getPos());
        Pot pot = be == null ? null : Pot.of(be);
        if (pot == null) return;
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        if (data == null) return;
        Player player = event.getPlayer();
        ItemStack held = event.getItemStack();

        if (held.getItem() instanceof PotTierItem tierItem) {
            applyTier(player, pot, data, held, tierItem.tier);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        if (held.is(WRENCHES)) {
            if (!pot.isHopper()) {
                message(player, "Only hopper pots have sides to set");
            } else if (!data.hasUpgrades()) {
                message(player, "Give the pot an upgrade first");
            } else if (event.getFace() != null) {
                data.cycleSide(event.getFace(), player.isShiftKeyDown());
                String side = event.getFace().getName();
                message(player, Character.toUpperCase(side.charAt(0)) + side.substring(1) + " side: "
                        + data.side(event.getFace()).label);
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        PotStorage storage = PotStorage.of(data, pot.upgradeSlots());
        if (Upgrades.accepts(held)) {
            if (storage.install(held)) {
                if (!player.getAbilities().instabuild) held.shrink(1);
                message(player, "Upgrade installed");
            } else {
                message(player, "That upgrade doesn't fit in this pot");
            }
        } else if (event.getHand() == InteractionHand.MAIN_HAND && held.isEmpty() && player.isShiftKeyDown()
                && !data.isEmpty()) {
            takeOut(player, data, storage);
        } else {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Sneak-click takes stored items first, then the last upgrade. */
    private void takeOut(Player player, PotData data, PotStorage storage) {
        InventoryHandler stored = storage.getInventoryHandler();
        int taken = 0;
        for (int slot = 0; slot < stored.getSlots() && taken < 9; slot++) {
            ItemStack held = stored.getStackInSlot(slot);
            if (held.isEmpty()) continue;
            ItemStack stack = held.copy();
            stack.setCount(Math.min(held.getCount(), held.getMaxStackSize()));
            ItemStack rest = held.copy();
            rest.setCount(held.getCount() - stack.getCount());
            stored.setStackInSlot(slot, rest);
            ItemHandlerHelper.giveItemToPlayer(player, stack);
            taken++;
        }
        if (taken == 0) {
            UpgradeHandler upgrades = storage.getUpgradeHandler();
            for (int slot = upgrades.getSlots() - 1; slot >= 0; slot--) {
                ItemStack upgrade = upgrades.getStackInSlot(slot);
                if (upgrade.isEmpty()) continue;
                upgrades.setStackInSlot(slot, ItemStack.EMPTY);
                ItemHandlerHelper.giveItemToPlayer(player, upgrade);
                break;
            }
        }
        data.changed();
    }

    private static void message(Player player, String text) {
        player.displayClientMessage(new TextComponent(text), true);
    }

    /** Tells clients about every pot whose drawing has changed. */
    private void sendLooks(Level level) {
        // Pots that are gone, or have lost everything that was drawn, are cleared first.
        for (BlockEntity be : new ArrayList<>(looks.keySet())) {
            if (be.getLevel() != level) continue;
            BlockPos pos = be.getBlockPos();
            if (!be.isRemoved() && PotData.ACTIVE.containsKey(be)) continue;
            looks.remove(be);
            if (level.isLoaded(pos)) Net.send(level.getChunkAt(pos), new Net.Look(pos, new CompoundTag()));
        }
        PotData.ACTIVE.forEach((be, data) -> {
            if (be.getLevel() != level || be.isRemoved()) return;
            CompoundTag look = look(be, data);
            CompoundTag before = looks.get(be);
            if (look.isEmpty() ? before == null : look.equals(before)) return;
            if (look.isEmpty()) {
                looks.remove(be);
            } else {
                looks.put(be, look);
            }
            Net.send(level.getChunkAt(be.getBlockPos()), new Net.Look(be.getBlockPos(), stamped(look, level)));
        });
    }

    /** With the time of sending, which is left out of the comparison with what was sent before. */
    private static CompoundTag stamped(CompoundTag look, Level level) {
        if (look.isEmpty()) return look;
        CompoundTag sent = look.copy();
        sent.putLong("time", level.getGameTime());
        return sent;
    }

    /** What a client needs to draw beyond Botany Pots' own picture. Empty for most pots. */
    private static CompoundTag look(BlockEntity be, PotData data) {
        CompoundTag look = new CompoundTag();
        Pot pot = Pot.of(be);
        if (pot == null) return look;
        boolean sided = pot.isHopper() && data.hasUpgrades();
        if (data.tier == 0 && !sided) return look;
        look.putInt("tier", data.tier);
        if (sided) look.putByteArray("sides", data.sides.clone());
        ListTag plants = new ListTag();
        for (int pair = 0; pair < PotTier.extraPairs(data.tier); pair++) {
            ItemStack soil = data.plants.getItem(pair * 2);
            ItemStack seed = data.plants.getItem(pair * 2 + 1);
            int needed = soil.isEmpty() || seed.isEmpty() ? -1 : pot.growthTicks(soil, seed);
            CompoundTag plant = new CompoundTag();
            plant.put("soil", soil.save(new CompoundTag()));
            plant.put("seed", seed.save(new CompoundTag()));
            plant.putInt("growth", needed <= 0 ? 0 : data.growth[pair]);
            plant.putInt("needed", needed);
            plants.add(plant);
        }
        look.put("plants", plants);
        return look;
    }

    /** A player coming into view of a chunk is told how its pots look. */
    @SubscribeEvent
    public void onChunkWatch(ChunkWatchEvent.Watch event) {
        PotData.ACTIVE.forEach((be, data) -> {
            if (be.getLevel() == event.getWorld() && !be.isRemoved()
                    && new ChunkPos(be.getBlockPos()).equals(event.getPos())) {
                CompoundTag look = look(be, data);
                if (!look.isEmpty()) {
                    Net.send(event.getPlayer(), new Net.Look(be.getBlockPos(), stamped(look, be.getLevel())));
                }
            }
        });
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        PotData.ACTIVE.clear();
        shown.clear();
        looks.clear();
    }
}
