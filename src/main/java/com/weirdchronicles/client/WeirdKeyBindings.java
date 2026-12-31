package com.weirdchronicles.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.client.screen.WeirdRadialMenuScreen;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.WeirdActionPacket;
import com.weirdchronicles.service.WeirdMovementService;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * R12: Native Minecraft keybindings for:
 * - G: Delta-Force style 4-sector radial menu (玩家 / 位面 / 任务 / 轶事)
 * - H: Toggle top-left HUD visibility
 * Plus responsive client-side Qinggong mid-air double-jump input handler.
 */
public final class WeirdKeyBindings {
    public static final String CATEGORY = "key.categories.weird_chronicles";

    public static final KeyMapping KEY_RADIAL_MENU = new KeyMapping(
        "key.weird_chronicles.radial_menu",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_G,
        CATEGORY
    );

    public static final KeyMapping KEY_TOGGLE_HUD = new KeyMapping(
        "key.weird_chronicles.toggle_hud",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_H,
        CATEGORY
    );

    private static boolean wasJumpDown = false;
    private static boolean airJumpUsed = false;
    private static int airborneTicks = 0;

    private WeirdKeyBindings() {}

    @Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBusEvents {
        private ModBusEvents() {}

        @SubscribeEvent
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(KEY_RADIAL_MENU);
            event.register(KEY_TOGGLE_HUD);
        }
    }

    @Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeBusEvents {
        private ForgeBusEvents() {}

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null) return;

            while (KEY_TOGGLE_HUD.consumeClick()) {
                ClientHudState.hudVisible = !ClientHudState.hudVisible;
                player.displayClientMessage(
                    Component.literal(ClientHudState.hudVisible ? "§a[怪异录] 已显示状态栏" : "§7[怪异录] 已隐藏状态栏"),
                    true
                );
            }

            if (mc.screen == null && KEY_RADIAL_MENU.consumeClick()) {
                if (hasWeirdChroniclesBook(player)) {
                    mc.setScreen(new WeirdRadialMenuScreen(KEY_RADIAL_MENU));
                }
            }

            handleQinggongClientInput(mc, player);
        }
    }

    private static boolean hasWeirdChroniclesBook(LocalPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
                if (key != null && "weird_chronicles:weird_chronicles".equals(key.toString())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void handleQinggongClientInput(Minecraft mc, LocalPlayer player) {
        if (player.onGround() || player.isInWater() || player.onClimbable() || player.getAbilities().flying || player.isPassenger()) {
            airJumpUsed = false;
            airborneTicks = 0;
            wasJumpDown = mc.options.keyJump.isDown();
            return;
        }
        airborneTicks++;
        boolean jumpDown = mc.options.keyJump.isDown();
        boolean pressedEdge = jumpDown && !wasJumpDown;
        wasJumpDown = jumpDown;

        if (mc.screen == null && pressedEdge && !airJumpUsed && airborneTicks >= 3 && ClientHudState.qinggongEnabled) {
            airJumpUsed = true;
            Vec3 cur = player.getDeltaMovement();
            int tier = WeirdMovementService.classifyQinggongTier(
                player.isSprinting(), cur.y, cur.horizontalDistanceSqr()
            );
            double vy = WeirdMovementService.computeQinggongVerticalVelocity(tier);
            double forward = WeirdMovementService.computeQinggongForwardBoost(tier);

            Vec3 look = player.getLookAngle();
            double hLen = Math.hypot(look.x, look.z);
            double addX = hLen > 1.0E-4 ? (look.x / hLen) * forward : 0.0;
            double addZ = hLen > 1.0E-4 ? (look.z / hLen) * forward : 0.0;

            player.setDeltaMovement(cur.x + addX, vy, cur.z + addZ);
            player.fallDistance = 0.0F;
            ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.QINGGONG_JUMP, "", tier, false));
        }
    }
}
