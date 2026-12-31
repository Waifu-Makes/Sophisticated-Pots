package com.sophisticatedpots;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Sends the open pot's storage to the screen, and screen clicks back to the server. */
final class Net {
    private static final String VERSION = "4";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SophisticatedPots.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Last state received on the client. */
    static int stateMenu = -1;
    static CompoundTag state = new CompoundTag();

    /** Last settings received for an open settings page, until the page takes them. */
    static int settingsMenu = -1;
    static CompoundTag settings = new CompoundTag();

    /** Client only: the tier of every upgraded pot the server has mentioned. */
    static final Map<BlockPos, Integer> potTiers = new HashMap<>();

    record Tier(BlockPos pos, int tier) {}

    record State(int menu, CompoundTag data) {}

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
        CHANNEL.registerMessage(3, Tier.class,
                (msg, buf) -> {
                    buf.writeBlockPos(msg.pos());
                    buf.writeByte(msg.tier());
                },
                buf -> new Tier(buf.readBlockPos(), buf.readByte()),
                Net::onTier, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void send(ServerPlayer player, Tier tier) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), tier);
    }

    /** To everyone who can see the pot. */
    static void send(LevelChunk chunk, Tier tier) {
        CHANNEL.send(PacketDistributor.TRACKING_CHUNK.with(() -> chunk), tier);
    }

    private static void onTier(Tier msg, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            if (msg.tier() > 0 && msg.tier() <= PotTier.MAX) {
                potTiers.put(msg.pos(), msg.tier());
            } else {
                potTiers.remove(msg.pos());
            }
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
