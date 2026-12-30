package com.weirdchronicles.client.screen;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * R12.2: Shared texture constants and authentic 9-slice drawing helpers using the original
 * WeirdChronicles UI texture pack (assets/weird_chronicles/textures/ui/weird_chronicles/).
 */
public final class WeirdUiRenderer {
    public static final ResourceLocation TEX_TOP_BAR = tex("top_bar.png");
    public static final ResourceLocation TEX_LEFT_BAR = tex("left_bar.png");
    public static final ResourceLocation TEX_BACKGROUND = tex("background.png");
    public static final ResourceLocation TEX_BAR = tex("bar.png");
    public static final ResourceLocation TEX_SLOT = tex("slot.png");
    public static final ResourceLocation TEX_BUTTON = tex("button.png");
    public static final ResourceLocation TEX_BUTTON_LIGHT = tex("button_light.png");
    public static final ResourceLocation TEX_BUTTON_LOCK = tex("button_lock.png");
    public static final ResourceLocation TEX_GUIDE = tex("guide.png");

    public static final ResourceLocation TEX_MONEY_BAR = tex("info/money_bar.png");
    public static final ResourceLocation TEX_BARRIER = tex("info/barrier.png");
    public static final ResourceLocation TEX_LOCK = tex("info/lock.png");
    public static final ResourceLocation TEX_DIM0 = tex("info/dim0.png");
    public static final ResourceLocation TEX_DIM0_ALLOW = tex("info/dim0_allow.png");
    public static final ResourceLocation TEX_DIM1 = tex("info/dim1.png");
    public static final ResourceLocation TEX_DIM1_ALLOW = tex("info/dim1_allow.png");
    public static final ResourceLocation TEX_DIM2 = tex("info/dim2.png");
    public static final ResourceLocation TEX_DIM2_ALLOW = tex("info/dim2_allow.png");

    public static final ResourceLocation TEX_HUD_PLAYER = tex("hud/player.png");
    public static final ResourceLocation TEX_HUD_DIMENSION = tex("hud/dimension.png");
    public static final ResourceLocation TEX_HUD_QUEST = tex("hud/quest.png");
    public static final ResourceLocation TEX_HUD_ANECDOTE = tex("hud/anecdote.png");
    public static final ResourceLocation TEX_HUD_QINGGONG = tex("hud/qinggong.png");
    public static final ResourceLocation TEX_HUD_JIXING = tex("hud/jixing.png");

    // Singular "textures/item/" matches Minecraft 1.20.1 asset paths!
    public static final ResourceLocation TEX_COPPER_COIN = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/item/copper_coin.png");
    public static final ResourceLocation TEX_SILVER_COIN = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/item/silver_coin.png");
    public static final ResourceLocation TEX_GOLD_COIN = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/item/gold_coin.png");

    private WeirdUiRenderer() {}

    public static ResourceLocation tex(String subPath) {
        return new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/ui/weird_chronicles/" + subPath);
    }

    /**
     * Draws an original UI texture scaled cleanly to fit [x, y, w, h].
     */
    public static void drawFullTex(GuiGraphics gfx, ResourceLocation texture, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        gfx.blit(texture, x, y, 0.0F, 0.0F, w, h, w, h);
    }

    /**
     * Draws a true 9-slice texture preserving exact unstretched corners and borders
     * matching the original Bedrock nineslice_size specifications.
     */
    public static void drawNineSlice(GuiGraphics gfx, ResourceLocation tex,
                                     int x, int y, int w, int h,
                                     int texW, int texH,
                                     int left, int top, int right, int bottom) {
        if (w <= 0 || h <= 0) return;
        int l = Math.min(left, w / 2);
        int r = Math.min(right, w - l);
        int t = Math.min(top, h / 2);
        int b = Math.min(bottom, h - t);

        int midW = Math.max(0, w - l - r);
        int midH = Math.max(0, h - t - b);
        int srcMidW = Math.max(1, texW - left - right);
        int srcMidH = Math.max(1, texH - top - bottom);

        // Top row
        if (t > 0) {
            if (l > 0) gfx.blit(tex, x, y, l, t, 0.0F, 0.0F, left, top, texW, texH);
            if (midW > 0) gfx.blit(tex, x + l, y, midW, t, (float) left, 0.0F, srcMidW, top, texW, texH);
            if (r > 0) gfx.blit(tex, x + l + midW, y, r, t, (float) (texW - right), 0.0F, right, top, texW, texH);
        }
        // Middle row
        if (midH > 0) {
            if (l > 0) gfx.blit(tex, x, y + t, l, midH, 0.0F, (float) top, left, srcMidH, texW, texH);
            if (midW > 0) gfx.blit(tex, x + l, y + t, midW, midH, (float) left, (float) top, srcMidW, srcMidH, texW, texH);
            if (r > 0) gfx.blit(tex, x + l + midW, y + t, r, midH, (float) (texW - right), (float) top, right, srcMidH, texW, texH);
        }
        // Bottom row
        if (b > 0) {
            if (l > 0) gfx.blit(tex, x, y + t + midH, l, b, 0.0F, (float) (texH - bottom), left, bottom, texW, texH);
            if (midW > 0) gfx.blit(tex, x + l, y + t + midH, midW, b, (float) left, (float) (texH - bottom), srcMidW, bottom, texW, texH);
            if (r > 0) gfx.blit(tex, x + l + midW, y + t + midH, r, b, (float) (texW - right), (float) (texH - bottom), right, bottom, texW, texH);
        }
    }

    public static void drawTopBar(GuiGraphics gfx, int x, int y, int w, int h) {
        drawNineSlice(gfx, TEX_TOP_BAR, x, y, w, h, 16, 16, 2, 2, 2, 2);
    }

    public static void drawLeftBar(GuiGraphics gfx, int x, int y, int w, int h) {
        // Original left_bar.json: nineslice_size = [0, 0, 4, 0]
        drawNineSlice(gfx, TEX_LEFT_BAR, x, y, w, h, 16, 16, 0, 0, 4, 0);
    }

    public static void drawBarFrame(GuiGraphics gfx, int x, int y, int w, int h) {
        // Original bar.json: 3x3, nineslice_size = 1
        drawNineSlice(gfx, TEX_BAR, x, y, w, h, 3, 3, 1, 1, 1, 1);
    }

    public static void drawSlotFrame(GuiGraphics gfx, int x, int y, int w, int h) {
        // Original slot.json: 3x3, nineslice_size = 1
        drawNineSlice(gfx, TEX_SLOT, x, y, w, h, 3, 3, 1, 1, 1, 1);
    }

    /**
     * Draws a styled original 9-sliced button (16x16 with 7px corner ornaments on all 4 sides).
     */
    public static void drawStyledButton(GuiGraphics gfx, int x, int y, int w, int h, boolean active, boolean locked, boolean hovered) {
        ResourceLocation bg = locked ? TEX_BUTTON_LOCK : (active ? TEX_BUTTON_LIGHT : TEX_BUTTON);
        drawNineSlice(gfx, bg, x, y, w, h, 16, 16, 7, 7, 7, 7);
        if (hovered && !locked) {
            gfx.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0x24FFF5D6);
        }
    }
}
