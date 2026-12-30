package com.weirdchronicles.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Dedicated-server-safe S2C packet for opening/closing client screens (Increase Table,
 * NPC Store, Demon Seal Tower with cleared floor, paginated NPC/Quest Talk dialogue,
 * WeirdChronicles Info screen, and Close screen on +16 shatter).
 */
public class OpenGuiPacket {
    public enum GuiType {
        INCREASE,
        STORE,
        TOWER,
        TALK,
        INFO,
        CLOSE
    }

    public final GuiType type;
    public final String arg;
    public final List<String> pages;

    public OpenGuiPacket(GuiType type, String arg, List<String> pages) {
        this.type = type;
        this.arg = arg == null ? "" : arg;
        this.pages = pages == null ? List.of() : List.copyOf(pages);
    }

    public static OpenGuiPacket increaseScreen() { return new OpenGuiPacket(GuiType.INCREASE, "", List.of()); }
    public static OpenGuiPacket storeScreen(String shopkeeperId) { return new OpenGuiPacket(GuiType.STORE, shopkeeperId, List.of()); }
    public static OpenGuiPacket towerScreen() { return towerScreen(1); }
    public static OpenGuiPacket towerScreen(int clearedFloor) { return new OpenGuiPacket(GuiType.TOWER, String.valueOf(Math.max(1, clearedFloor)), List.of()); }
    public static OpenGuiPacket talkScreen(String title, List<String> pages) { return new OpenGuiPacket(GuiType.TALK, title, pages); }
    public static OpenGuiPacket infoScreen() { return new OpenGuiPacket(GuiType.INFO, "", List.of()); }
    public static OpenGuiPacket closeScreen() { return new OpenGuiPacket(GuiType.CLOSE, "", List.of()); }

    public OpenGuiPacket(FriendlyByteBuf buf) {
        this.type = buf.readEnum(GuiType.class);
        this.arg = buf.readUtf(128);
        int n = buf.readVarInt();
        List<String> list = new ArrayList<>(Math.min(n, 32));
        for (int i = 0; i < n && i < 32; i++) {
            list.add(buf.readUtf(512));
        }
        this.pages = list;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(type);
        buf.writeUtf(arg, 128);
        buf.writeVarInt(pages.size());
        for (String p : pages) {
            buf.writeUtf(p == null ? "" : p, 512);
        }
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.weirdchronicles.client.ClientPacketHandler.handleOpenGui(this)));
        ctx.get().setPacketHandled(true);
    }
}
