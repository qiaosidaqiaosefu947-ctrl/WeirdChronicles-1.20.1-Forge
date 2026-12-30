package com.weirdchronicles.client.screen;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.WeirdActionPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 封魔塔 1-12 层传送石选层界面 (Port of WeirdChroniclesTeleport.py):
 * 未解锁层显示灰锁禁用状态，仅开放 1 层至 (已通关层 + 1)。
 */
public class WeirdTowerTeleportScreen extends Screen {
    private static final ResourceLocation TEX_BG = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/ui/weird_chronicles/background.png");
    private static final String[] FLOOR_TITLES = {
        "1层 入口", "2层 心魔", "3层 封豕",
        "4层 赤虎", "5层 桃灵妖", "6层 剑魔",
        "7层 阿松", "8层 岛主", "9层 邪剑仙",
        "10层 八卦心魔", "11层 守门人", "12层 链铁兽"
    };

    private final int clearedFloor;

    public WeirdTowerTeleportScreen() {
        this(1);
    }

    public WeirdTowerTeleportScreen(int clearedFloor) {
        super(Component.literal("封魔塔传送"));
        this.clearedFloor = Math.max(1, Math.min(12, clearedFloor));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int startY = this.height / 2 - 52;
        int maxUnlocked = Math.min(12, clearedFloor + 1);
        for (int floor = 1; floor <= 12; floor++) {
            final int f = floor;
            int col = (floor - 1) % 3;
            int row = (floor - 1) / 3;
            int x = cx - 148 + col * 100;
            int y = startY + row * 28;
            boolean unlocked = floor <= maxUnlocked;
            String title = unlocked ? FLOOR_TITLES[floor - 1] : ("§8[锁] " + floor + "层");
            Button btn = Button.builder(Component.literal(title), b -> {
                ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.TELEPORT_TOWER_FLOOR, "", f, false));
                this.onClose();
            }).bounds(x, y, 94, 22).build();
            btn.active = unlocked;
            addRenderableWidget(btn);
        }
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx);
        int cx = this.width / 2;
        int cy = this.height / 2;
        int panelW = 324;
        int panelH = 166;
        int left = cx - panelW / 2;
        int top = cy - panelH / 2 - 6;

        gfx.blit(TEX_BG, left, top, 0, 0, panelW, panelH, panelW, panelH);
        gfx.renderOutline(left, top, panelW, panelH, 0xCC9C7A3C);
        gfx.drawCenteredString(this.font, "§c§l封魔塔选层传送 §7(已通第" + clearedFloor + "层)", cx, top + 12, 0xFFFFFF);
        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
