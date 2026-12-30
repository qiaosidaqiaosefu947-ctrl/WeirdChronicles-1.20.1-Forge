package com.weirdchronicles.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/**
 * R12.2: Delta-Force style 4-sector radial quick menu (玩家 / 位面 / 任务 / 轶事).
 * - Hold key + move mouse up/right/down/left -> smooth hover expansion -> release key to open.
 * - Or direct left-click on any sector to open immediately.
 * - Original HUD icons already include Chinese text, so no duplicate label is drawn under each icon.
 */
public class WeirdRadialMenuScreen extends Screen {
    private static final String[] LABELS = {"玩家", "位面", "任务", "轶事"};
    private static final ResourceLocation[] ICONS = {
        WeirdUiRenderer.TEX_HUD_PLAYER,
        WeirdUiRenderer.TEX_HUD_DIMENSION,
        WeirdUiRenderer.TEX_HUD_QUEST,
        WeirdUiRenderer.TEX_HUD_ANECDOTE
    };
    private static final WeirdChroniclesInfoScreen.Tab[] TABS = {
        WeirdChroniclesInfoScreen.Tab.PLAYER,
        WeirdChroniclesInfoScreen.Tab.DIMENSION,
        WeirdChroniclesInfoScreen.Tab.QUEST,
        WeirdChroniclesInfoScreen.Tab.ANECDOTE
    };

    private static final float INNER_RADIUS = 34.0F;
    private static final float OUTER_RADIUS = 104.0F;
    private static final float DEADZONE = 20.0F;

    private final KeyMapping triggerKey;
    private int hoveredSector = -1;
    private final float[] sectorScale = new float[]{0.0F, 0.0F, 0.0F, 0.0F};
    private float openAnim = 0.0F;
    private boolean keyWasHeldOnOpen = true;

    public WeirdRadialMenuScreen(KeyMapping triggerKey) {
        super(Component.literal("怪异录快捷轮盘"));
        this.triggerKey = triggerKey;
    }

    @Override
    protected void init() {
        super.init();
        this.openAnim = 0.0F;
        this.keyWasHeldOnOpen = isTriggerKeyPhysicallyDown();
    }

    private boolean isTriggerKeyPhysicallyDown() {
        if (triggerKey == null) return false;
        Minecraft mc = Minecraft.getInstance();
        long win = mc.getWindow().getWindow();
        int keyCode = triggerKey.getKey().getValue();
        if (keyCode < 0) return false;
        return GLFW.glfwGetKey(win, keyCode) == GLFW.GLFW_PRESS;
    }

    /**
     * Pure helper: maps (dx, dy) from wheel center to sector index:
     * 0 = Top (玩家), 1 = Right (位面), 2 = Bottom (任务), 3 = Left (轶事), -1 = center deadzone.
     */
    public static int resolveSector(double dx, double dy, double deadzone) {
        double distSq = dx * dx + dy * dy;
        if (distSq < deadzone * deadzone) return -1;
        double angle = Math.atan2(dy, dx);
        if (angle >= -Math.PI * 0.75 && angle < -Math.PI * 0.25) return 0; // Top: 玩家
        if (angle >= -Math.PI * 0.25 && angle < Math.PI * 0.25) return 1;  // Right: 位面
        if (angle >= Math.PI * 0.25 && angle < Math.PI * 0.75) return 2;   // Bottom: 任务
        return 3;                                                           // Left: 轶事
    }

    private void openSelectedSector(int sector) {
        if (sector >= 0 && sector < TABS.length) {
            Minecraft.getInstance().setScreen(new WeirdChroniclesInfoScreen(TABS[sector]));
        } else {
            this.onClose();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (keyWasHeldOnOpen && !isTriggerKeyPhysicallyDown()) {
            keyWasHeldOnOpen = false;
            if (hoveredSector >= 0) {
                openSelectedSector(hoveredSector);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int sector = resolveSector(mouseX - this.width / 2.0, mouseY - this.height / 2.0, DEADZONE);
            if (sector >= 0) {
                openSelectedSector(sector);
                return true;
            }
            this.onClose();
            return true;
        }
        if (button == 1) {
            this.onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        float cx = this.width / 2.0F;
        float cy = this.height / 2.0F;

        this.openAnim = Math.min(1.0F, this.openAnim + 0.16F);
        this.hoveredSector = resolveSector(mouseX - cx, mouseY - cy, DEADZONE);

        for (int i = 0; i < 4; i++) {
            float target = (i == hoveredSector) ? 1.0F : 0.0F;
            sectorScale[i] += (target - sectorScale[i]) * 0.28F;
        }

        gfx.fill(0, 0, this.width, this.height, 0x50000000);

        float scaleEase = 0.82F + 0.18F * openAnim;
        float innerR = INNER_RADIUS * scaleEase;
        float outerR = OUTER_RADIUS * scaleEase;

        double[] startDeg = {-135.0, -45.0, 45.0, 135.0};
        double gapDeg = 3.0;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Matrix4f mat = gfx.pose().last().pose();
        for (int i = 0; i < 4; i++) {
            float h = sectorScale[i];
            float expand = h * 10.0F;
            float rIn = innerR + h * 2.5F;
            float rOut = outerR + expand;

            float r = lerp(0.36F, 0.16F, h);
            float g = lerp(0.18F, 0.56F, h);
            float b = lerp(0.13F, 0.42F, h);
            float a = lerp(0.84F, 0.94F, h);

            drawAnnulusSector(mat, cx, cy, rIn, rOut, startDeg[i] + gapDeg, startDeg[i] + 90.0 - gapDeg, r, g, b, a);

            float rimR = lerp(0.68F, 0.96F, h);
            float rimG = lerp(0.52F, 0.84F, h);
            float rimB = lerp(0.24F, 0.36F, h);
            drawAnnulusSector(mat, cx, cy, rOut - 2.5F, rOut, startDeg[i] + gapDeg, startDeg[i] + 90.0 - gapDeg, rimR, rimG, rimB, 0.95F);
        }

        drawAnnulusSector(mat, cx, cy, 0.0F, innerR - 3.0F, 0.0, 360.0, 0.12F, 0.10F, 0.09F, 0.88F);
        drawAnnulusSector(mat, cx, cy, innerR - 4.5F, innerR - 3.0F, 0.0, 360.0, 0.78F, 0.62F, 0.30F, 0.92F);
        RenderSystem.disableBlend();

        // Draw original HUD icons centered cleanly in each sector (icons already have baked Chinese text)
        double[] midDeg = {-90.0, 0.0, 90.0, 180.0};
        for (int i = 0; i < 4; i++) {
            float h = sectorScale[i];
            double rad = Math.toRadians(midDeg[i]);
            float midR = (innerR + outerR) * 0.5F + h * 6.0F;
            int sx = Math.round(cx + (float) Math.cos(rad) * midR);
            int sy = Math.round(cy + (float) Math.sin(rad) * midR);

            int iconSize = Math.round(30 + h * 7.0F);
            WeirdUiRenderer.drawFullTex(gfx, ICONS[i], sx - iconSize / 2, sy - iconSize / 2, iconSize, iconSize);
        }

        // Center hub text
        String centerLabel = hoveredSector >= 0 ? LABELS[hoveredSector] : "怪异录";
        gfx.drawCenteredString(this.font, centerLabel, Math.round(cx), Math.round(cy) - 4, 0xFFF2D680);
        gfx.drawCenteredString(this.font, "§7滑动选择 / 点击直达", Math.round(cx), Math.round(cy + outerR + 18), 0xCCCCCC);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static void drawAnnulusSector(Matrix4f mat, float cx, float cy, float rIn, float rOut,
                                          double degStart, double degEnd, float r, float g, float b, float a) {
        int steps = 28;
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();
        buf.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int s = 0; s <= steps; s++) {
            double rad = Math.toRadians(degStart + (degEnd - degStart) * s / steps);
            float cos = (float) Math.cos(rad);
            float sin = (float) Math.sin(rad);
            buf.vertex(mat, cx + cos * rOut, cy + sin * rOut, 0.0F).color(r, g, b, a).endVertex();
            buf.vertex(mat, cx + cos * rIn, cy + sin * rIn, 0.0F).color(r, g, b, a).endVertex();
        }
        tess.end();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
