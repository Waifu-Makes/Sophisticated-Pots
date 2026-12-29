package com.sophisticatedpots;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.UUID;
import java.util.Map;
import java.util.Random;

public class PotEvents {
    private static final int FIRST_OUTPUT = 2;
    private static final int OUTPUT_END = 14;
    private static final int SMELT_TICKS = 200;
    private final Random random = new Random();
    private final Map<UUID, Net.State> shown = new HashMap<>();

    // Runs after block entities, so a freshly grown crop is collected before the pot's own harvest.
    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isClientSide) return;
        Level level = event.world;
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
                    spill(level, pos, data);
                }
                continue;
            }
            Pot pot = Pot.of(be);
            if (pot == null) continue;
            if (!data.upgrades.isEmpty() && data.hasRoom() && pot.ready()) {
                harvest(level, pot, data);
            }
            if (!data.upgrades.isEmpty()) {
                // The upgraded storage replaces the pot's own output slots, so empty those into it.
                collectOutputs(pot.container(), data);
                if (pot.isHopper() && level.getGameTime() % 20 == 0) {
                    exportBelow(level, be.getBlockPos(), data);
                }
            } else if (pot.isHopper() && !data.stored.isEmpty()) {
                // Last upgrade removed: hand the items back to the pot's own slots.
                feedOutputs(pot.container(), data);
            }
        }
    }

    /** Hopper pots push up to twelve stacks a second into the inventory below. */
    private void exportBelow(Level level, BlockPos pos, PotData data) {
        BlockEntity below = level.getBlockEntity(pos.below());
        if (below == null) return;
        IItemHandler target = below.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, Direction.UP)
                .orElse(null);
        if (target == null) return;
        boolean moved = false;
        int index = 0;
        for (int stacks = 0; stacks < PotData.SLOTS && index < data.stored.size(); stacks++) {
            PotData.Entry entry = data.stored.get(index);
            ItemStack stack = entry.type.copy();
            stack.setCount(Math.min(entry.count, stack.getMaxStackSize()));
            int inserted = stack.getCount()
                    - ItemHandlerHelper.insertItemStacked(target, stack.copy(), false).getCount();
            if (inserted == 0) {
                index++;
                continue;
            }
            entry.count -= inserted;
            if (entry.count <= 0) data.stored.remove(index);
            moved = true;
        }
        if (moved) data.changed();
    }

    private void spill(Level level, BlockPos pos, PotData data) {
        for (ItemStack upgrade : data.upgrades) Block.popResource(level, pos, upgrade);
        if (!data.fuel.isEmpty()) Block.popResource(level, pos, data.fuel);
        for (PotData.Entry entry : data.stored) {
            int left = entry.count;
            while (left > 0) {
                ItemStack stack = entry.type.copy();
                stack.setCount(Math.min(left, stack.getMaxStackSize()));
                left -= stack.getCount();
                Block.popResource(level, pos, stack);
            }
        }
    }

    private void harvest(Level level, Pot pot, PotData data) {
        for (ItemStack drop : pot.drops(random)) {
            if (drop.isEmpty() || !Upgrades.passesFilters(data.upgrades, drop)) continue;
            Upgrades.Voiding voiding = Upgrades.voiding(data.upgrades, drop);
            if (voiding == Upgrades.Voiding.ALL) continue;
            int maxSlots = voiding == Upgrades.Voiding.OVERFLOW ? 1 : PotData.SLOTS;
            ItemStack raw = drop.copy();
            if (Upgrades.smelts(data.upgrades)) {
                smelt(level, data, raw, maxSlots);
            }
            if (!raw.isEmpty()) {
                data.insert(raw, Upgrades.limit(data.upgrades, raw), maxSlots);
            }
        }
        pot.resetGrowth();
        data.changed();
    }

    /** Smelts as much of the stack as the fuel pays for; the rest stays raw. */
    private void smelt(Level level, PotData data, ItemStack raw, int maxSlots) {
        ItemStack result = level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(raw.copy()), level)
                .map(recipe -> recipe.getResultItem().copy())
                .orElse(ItemStack.EMPTY);
        if (result.isEmpty()) return;
        int smelted = 0;
        while (smelted < raw.getCount()) {
            if (data.burnLeft < SMELT_TICKS) {
                int burn = data.fuel.isEmpty() ? 0 : ForgeHooks.getBurnTime(data.fuel, RecipeType.SMELTING);
                if (burn <= 0) break;
                data.burnLeft += burn;
                ItemStack remainder = data.fuel.getContainerItem();
                data.fuel.shrink(1);
                if (data.fuel.isEmpty()) data.fuel = remainder;
                continue;
            }
            data.burnLeft -= SMELT_TICKS;
            smelted++;
        }
        if (smelted == 0) return;
        raw.shrink(smelted);
        result.setCount(result.getCount() * smelted);
        data.insert(result, Upgrades.limit(data.upgrades, result), maxSlots);
    }

    /** Moves stored items into the pot's own output slots, where hoppers and the GUI see them. */
    private void feedOutputs(Container container, PotData data) {
        boolean moved = false;
        for (int slot = FIRST_OUTPUT; slot < OUTPUT_END && !data.stored.isEmpty(); slot++) {
            ItemStack current = container.getItem(slot);
            for (int i = 0; i < data.stored.size(); i++) {
                PotData.Entry entry = data.stored.get(i);
                if (!current.isEmpty() && !ItemStack.isSameItemSameTags(current, entry.type)) continue;
                int space = entry.type.getMaxStackSize() - current.getCount();
                int amount = Math.min(space, entry.count);
                if (amount <= 0) continue;
                ItemStack next = entry.type.copy();
                next.setCount(current.getCount() + amount);
                container.setItem(slot, next);
                entry.count -= amount;
                if (entry.count <= 0) data.stored.remove(i);
                moved = true;
                break;
            }
        }
        if (moved) {
            container.setChanged();
            data.changed();
        }
    }

    /** Moves anything in the pot's own output slots into the upgraded storage. */
    private void collectOutputs(Container container, PotData data) {
        boolean moved = false;
        for (int slot = FIRST_OUTPUT; slot < OUTPUT_END; slot++) {
            ItemStack current = container.getItem(slot);
            if (current.isEmpty()) continue;
            int left = data.insert(current, Upgrades.limit(data.upgrades, current), PotData.SLOTS);
            if (left == current.getCount()) continue;
            ItemStack rest = current.copy();
            rest.setCount(left);
            container.setItem(slot, rest);
            moved = true;
        }
        if (moved) {
            container.setChanged();
            data.changed();
        }
    }

    // Keeps the screen's panel up to date while a pot is open.
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (!Menus.isPotMenu(player.containerMenu)) {
            shown.remove(player.getUUID());
            return;
        }
        BlockEntity be = Menus.pot(player.containerMenu);
        Pot pot = be == null ? null : Pot.of(be);
        if (pot == null) return;
        PotData data = be.getCapability(SophisticatedPots.DATA).orElse(null);
        if (data == null) return;
        Net.State state = new Net.State(player.containerMenu.containerId, ScreenActions.snapshot(pot, data));
        if (!state.equals(shown.put(player.getUUID(), state))) {
            Net.send(player, state);
        }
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

        if (Upgrades.accepts(held)) {
            if (data.upgrades.size() >= pot.upgradeSlots()) {
                message(player, "No free upgrade slot (" + pot.upgradeSlots() + ")");
            } else {
                ItemStack one = held.copy();
                one.setCount(1);
                data.upgrades.add(one);
                if (!player.getAbilities().instabuild) held.shrink(1);
                data.changed();
                message(player, "Upgrade installed (" + data.upgrades.size() + "/" + pot.upgradeSlots() + ")");
            }
        } else if (isFuel(held) && Upgrades.smelts(data.upgrades)
                && (data.fuel.isEmpty() || ItemStack.isSameItemSameTags(data.fuel, held))) {
            int amount = Math.min(held.getCount(), held.getMaxStackSize() - data.fuel.getCount());
            if (amount > 0) {
                ItemStack next = held.copy();
                next.setCount(data.fuel.getCount() + amount);
                data.fuel = next;
                held.shrink(amount);
                data.changed();
            }
            message(player, "Fuel in pot: " + data.fuel.getCount());
        } else if (event.getHand() == InteractionHand.MAIN_HAND && held.isEmpty() && player.isShiftKeyDown()
                && !(data.upgrades.isEmpty() && data.stored.isEmpty() && data.fuel.isEmpty())) {
            takeOut(player, data);
        } else {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Sneak-click order: stored items, then fuel, then the last upgrade. */
    private void takeOut(Player player, PotData data) {
        if (!data.stored.isEmpty()) {
            for (int i = 0; i < 9 && !data.stored.isEmpty(); i++) {
                PotData.Entry entry = data.stored.get(0);
                ItemStack stack = entry.type.copy();
                stack.setCount(Math.min(entry.count, stack.getMaxStackSize()));
                entry.count -= stack.getCount();
                if (entry.count <= 0) data.stored.remove(0);
                ItemHandlerHelper.giveItemToPlayer(player, stack);
            }
        } else if (!data.fuel.isEmpty()) {
            ItemHandlerHelper.giveItemToPlayer(player, data.fuel);
            data.fuel = ItemStack.EMPTY;
        } else {
            ItemHandlerHelper.giveItemToPlayer(player, data.upgrades.remove(data.upgrades.size() - 1));
        }
        data.changed();
    }

    static boolean isFuel(ItemStack stack) {
        return stack.is(ItemTags.COALS) || stack.is(Items.COAL_BLOCK) || stack.is(Items.BLAZE_ROD)
                || stack.is(Items.LAVA_BUCKET) || stack.is(Items.DRIED_KELP_BLOCK);
    }

    private static void message(Player player, String text) {
        player.displayClientMessage(new TextComponent(text), true);
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        PotData.ACTIVE.clear();
        shown.clear();
    }
}
