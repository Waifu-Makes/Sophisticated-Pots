package com.sophisticatedpots;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Sends the open pot's storage to the screen, and screen clicks back to the server. */
final class Net {
    private static final String VERSION = "7";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SophisticatedPots.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Last state received on the client. */
    static int stateMenu = -1;
    static CompoundTag state = new CompoundTag();

    /** Last settings received for an open settings page, until the page takes them. */
    static int settingsMenu = -1;
    static CompoundTag settings = new CompoundTag();

    /** Client only: how every upgraded pot the server has mentioned looks. */
    static final Map<BlockPos, Seen> pots = new HashMap<>();

    /** What the server knows about a pot and the client has to draw; empty means nothing extra. */
    record Look(BlockPos pos, CompoundTag data) {}

    /** A Look, unpacked. Sides is empty unless the pot's sides can be set. */
    record Seen(int tier, byte[] sides, List<Plant> plants, long time) {}

    /** An extra soil and seed pair, with its growth in ticks when the message was sent. */
    record Plant(ItemStack soil, ItemStack seed, int growth, int needed) {}

    record State(int menu, CompoundTag data) {}

    /** How far each pair in the open window has grown, 0 to 100; -1 for a pair that is not growing. */
    record Progress(int menu, byte[] percent) {}

    /** Last progress received on the client. */
    static int progressMenu = -1;
    static byte[] progress = new byte[0];

    record Settings(int menu, CompoundTag data) {}

    record Click(int menu, int area, int index, boolean shift) {}

    static void register() {
        CHANNEL.registerMessage(0, State.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.menu());
                    buf.writeNbt(msg.data());
                },
                buf -> new State(buf.readVarInt(), buf.readNbt()),
                Net::onState, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(1, Click.class,
                (Click msg, FriendlyByteBuf buf) -> {
                    buf.writeVarInt(msg.menu());
                    buf.writeByte(msg.area());
                    buf.writeByte(msg.index());
                    buf.writeBoolean(msg.shift());
                },
                buf -> new Click(buf.readVarInt(), buf.readByte(), buf.readByte(), buf.readBoolean()),
                Net::onClick, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2, Settings.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.menu());
                    buf.writeNbt(msg.data());
                },
                buf -> new Settings(buf.readVarInt(), buf.readAnySizeNbt()),
                Net::onSettings, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3, Look.class,
                (msg, buf) -> {
                    buf.writeBlockPos(msg.pos());
                    buf.writeNbt(msg.data());
                },
                buf -> new Look(buf.readBlockPos(), buf.readNbt()),
                Net::onLook, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4, Progress.class,
                (msg, buf) -> {
                    buf.writeVarInt(msg.menu());
                    buf.writeByteArray(msg.percent());
                },
                buf -> new Progress(buf.readVarInt(), buf.readByteArray(1 + PotTier.MAX_EXTRA_PAIRS)),
                (msg, context) -> {
                    context.get().enqueueWork(() -> {
                        progressMenu = msg.menu();
                        progress = msg.percent();
                    });
                    context.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void send(ServerPlayer player, Progress progress) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), progress);
    }

    static void send(ServerPlayer player, Look look) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), look);
    }

    /** To everyone who can see the pot. */
    static void send(LevelChunk chunk, Look look) {
        CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), look);
    }

    private static void onLook(Look msg, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            CompoundTag data = msg.data();
            if (data == null || data.isEmpty()) {
                pots.remove(msg.pos());
                return;
            }
            int tier = data.getInt("tier");
            List<Plant> plants = new ArrayList<>();
            for (Tag entry : data.getList("plants", Tag.TAG_COMPOUND)) {
                CompoundTag plant = (CompoundTag) entry;
                plants.add(new Plant(ItemStack.of(plant.getCompound("soil")),
                        ItemStack.of(plant.getCompound("seed")), plant.getInt("growth"), plant.getInt("needed")));
            }
            pots.put(msg.pos(), new Seen(tier >= 0 && tier <= PotTier.MAX ? tier : 0,
                    data.getByteArray("sides"), plants, data.getLong("time")));
        });
        context.get().setPacketHandled(true);
    }

    static void send(ServerPlayer player, Settings settings) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), settings);
    }

    static void send(ServerPlayer player, State state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), state);
    }

    static void send(Click click) {
        CHANNEL.sendToServer(click);
    }

    private static void onState(State msg, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            stateMenu = msg.menu();
            state = msg.data();
        });
        context.get().setPacketHandled(true);
    }

    private static void onSettings(Settings msg, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            settingsMenu = msg.menu();
            settings = msg.data();
        });
        context.get().setPacketHandled(true);
    }

    private static void onClick(Click msg, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) ScreenActions.click(player, msg);
        });
        context.get().setPacketHandled(true);
    }
}
