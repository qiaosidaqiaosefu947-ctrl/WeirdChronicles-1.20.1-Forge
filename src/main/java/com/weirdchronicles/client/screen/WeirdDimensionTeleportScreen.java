package com.weirdchronicles.client.screen;

import com.weirdchronicles.client.ClientHudState;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.WeirdActionPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * 10 大位面 + 源界传送界面 (Port of WeirdChroniclesInfo dimension tab).
 * Enforces chapter unlock display matching WeirdChroniclesInfo.py.
 */
public class WeirdDimensionTeleportScreen extends Screen {
    // {dimKey, displayLabel, requiredChapterName}
    private static final List<String[]> DIMS = List.of(
        new String[]{"overworld", "源界 (主世界)", "源界"},
        new String[]{"boar_forest", "一阶·野猪林", "野猪林"},
        new String[]{"jingyang_ridge", "一阶·景阳冈", "景阳冈"},
        new String[]{"peach_island", "一阶·桃花岛", "桃花岛"},
        new String[]{"sword_tomb", "一阶·剑冢", "剑冢"},
        new String[]{"demon_seal", "一阶·封魔", "封魔"},
        new String[]{"ghostfire_forest", "二阶·鬼火之森", "鬼火之森"},
        new String[]{"silent_plain", "二阶·寂静平原", "寂静平原"},
        new String[]{"fengdu_ruins", "二阶·酆都废墟", "酆都废墟"},
        new String[]{"naihe_bridge", "二阶·奈何桥畔", "奈何桥畔"},
        new String[]{"underworld", "二阶·阴曹地府", "阴曹地府"}
    );

    public WeirdDimensionTeleportScreen() {
        super(Component.literal("位面传送"));
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int startY = 36;
        for (int i = 0; i < DIMS.size(); i++) {
            String[] d = DIMS.get(i);
            int col = i % 2;
            int row = i / 2;
            int x = col == 0 ? cx - 144 : cx + 4;
            int y = startY + row * 24;
            boolean unlocked = ClientHudState.hasChapter(d[2]);
            String label = unlocked ? "§a" + d[1] : "§8[未解锁] " + d[1];
            Button btn = Button.builder(Component.literal(label), b -> {
                ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.TELEPORT_DIMENSION, d[0], 0, false));
                this.onClose();
            }).bounds(x, y, 140, 20).build();
            btn.active = unlocked;
            addRenderableWidget(btn);
        }
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx);
        gfx.drawCenteredString(this.font, "§b§l选择要前往的位面 (使用对应篇章解锁)", this.width / 2, 16, 0xFFFFFF);
        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
