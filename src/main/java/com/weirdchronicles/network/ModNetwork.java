package com.weirdchronicles.network;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(WeirdChroniclesMod.MOD_ID, "main"),
        () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals
    );

    private static int packetId = 0;

    public static void register() {
        CHANNEL.messageBuilder(SyncPlayerDataPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
            .decoder(SyncPlayerDataPacket::new)
            .encoder(SyncPlayerDataPacket::encode)
            .consumerMainThread(SyncPlayerDataPacket::handle)
            .add();

        CHANNEL.messageBuilder(WeirdActionPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
            .decoder(WeirdActionPacket::new)
            .encoder(WeirdActionPacket::encode)
            .consumerMainThread(WeirdActionPacket::handle)
            .add();

        CHANNEL.messageBuilder(OpenGuiPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
            .decoder(OpenGuiPacket::new)
            .encoder(OpenGuiPacket::encode)
            .consumerMainThread(OpenGuiPacket::handle)
            .add();
    }

    public static void sendToPlayer(Object msg, ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    public static void sendToServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }
}
