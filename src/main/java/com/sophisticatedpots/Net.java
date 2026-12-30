package com.sophisticatedpots;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

/** Sends the open pot's storage to the screen, and screen clicks back to the server. */
final class Net {
    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SophisticatedPots.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    /** Last state received on the client. */
    static int stateMenu = -1;
    static CompoundTag state = new CompoundTag();

    /** Last settings received for an open settings page, until the page takes them. */
    static int settingsMenu = -1;
    static CompoundTag settings = new CompoundTag();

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
