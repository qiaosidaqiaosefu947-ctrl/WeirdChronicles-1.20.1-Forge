package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.client.screen.WeirdUiRenderer;
import com.weirdchronicles.registry.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * R12.2: Compact, scaled top-left HUD overlay styled with the original WeirdChronicles
 * 9-sliced wuxia frame (button.png / bar.png aesthetic), clear of performance overlays,
 * hiding the shield row whenever shieldMax <= 0, and toggleable via hotkey (H) or Player UI switch.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WeirdHudOverlay {
    private static final ResourceLocation TEX_SHIELD_BG = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/ui/weird_chronicles/hud/shield_background.png");
    private static final ResourceLocation TEX_SHIELD_BAR = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/ui/weird_chronicles/hud/shield_bar.png");

    public static final IGuiOverlay HUD_OVERLAY = (gui, gfx, partialTick, width, height) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        // Miasma warning edge overlay + banner (always shown when afflicted by Miasma)
        if (mc.player.hasEffect(ModEffects.MIASMA.get())) {
            int border = 14;
            int tint = 0x554B145C;
            gfx.fill(0, 0, width, border, tint);
            gfx.fill(0, height - border, width, height, tint);
            gfx.fill(0, border, border, height - border, tint);
            gfx.fill(width - border, border, width, height - border, tint);
            gfx.drawCenteredString(mc.font, "§5§l[瘴气侵蚀] §d请装备寿衣、服药或解锁阴曹地府篇章！", width / 2, 18, 0xFFDDAAFF);
        }

        if (!ClientHudState.hudVisible) return;

        String rankLine = "§e" + ClientHudState.getRankTitle() + " §fLv." + ClientHudState.rankLevel + " §7(见闻 " + ClientHudState.rankExp + ")";
        String moneyLine = "§6" + ClientHudState.gold + "金 §7" + ClientHudState.silver + "银 §c" + ClientHudState.copper + "铜";
        boolean hasShield = ClientHudState.shieldMax > 0;
        String shieldText = hasShield ? ("§b" + ClientHudState.shieldNow + "/" + ClientHudState.shieldMax) : "";

        int barW = 84;
        int shieldRowW = hasShield ? (barW + 4 + mc.font.width(shieldText)) : 0;
        int contentW = Math.max(Math.max(mc.font.width(rankLine), mc.font.width(moneyLine)), shieldRowW);
        int padX = 9;
        int padY = 6;
        int panelW = contentW + padX * 2;
        int panelH = hasShield ? (padY * 2 + 34) : (padY * 2 + 22);

        float scale = 0.85F;
        gfx.pose().pushPose();
        gfx.pose().translate(8.0F, 18.0F, 0.0F);
        gfx.pose().scale(scale, scale, 1.0F);

        // Original WeirdChronicles 9-sliced wuxia redwood frame + subtle dark interior for crisp readability
        WeirdUiRenderer.drawNineSlice(gfx, WeirdUiRenderer.TEX_BUTTON, 0, 0, panelW, panelH, 16, 16, 7, 7, 7, 7);
        gfx.fill(4, 4, panelW - 4, panelH - 4, 0xA81D1714);

        gfx.drawString(mc.font, rankLine, padX, padY, 0xFFFFFF);
        gfx.drawString(mc.font, moneyLine, padX, padY + 12, 0xFFFFFF);

        if (hasShield) {
            int barX = padX;
            int barY = padY + 24;
            int barH = 7;
            gfx.blit(TEX_SHIELD_BG, barX, barY, 0, 0, barW, barH, barW, barH);
            float ratio = Math.max(0.0F, Math.min(1.0F, (float) ClientHudState.shieldNow / (float) ClientHudState.shieldMax));
            int fillW = Math.round(barW * ratio);
            if (fillW > 0) {
                gfx.blit(TEX_SHIELD_BAR, barX, barY, 0, 0, fillW, barH, barW, barH);
            }
            gfx.drawString(mc.font, shieldText, barX + barW + 4, barY - 1, 0xFFFFFF);
        }

        gfx.pose().popPose();
    };

    private WeirdHudOverlay() {}

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("weird_chronicles_hud", HUD_OVERLAY);
    }
}
