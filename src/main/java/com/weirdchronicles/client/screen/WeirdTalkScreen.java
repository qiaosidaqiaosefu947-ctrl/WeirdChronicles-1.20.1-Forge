package com.weirdchronicles.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Paginated story/NPC dialogue screen (port of WeirdChroniclesTalk.py).
 */
public class WeirdTalkScreen extends Screen {
    private final String speakerTitle;
    private final List<String> pages;
    private int pageIndex = 0;

    public WeirdTalkScreen(String speakerTitle, List<String> pages) {
        super(Component.literal(speakerTitle == null || speakerTitle.isEmpty() ? "对话" : speakerTitle));
        this.speakerTitle = speakerTitle == null || speakerTitle.isEmpty() ? "对话" : speakerTitle;
        this.pages = (pages == null || pages.isEmpty()) ? List.of("……") : pages;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int y = this.height / 2 + 52;
        addRenderableWidget(Button.builder(Component.literal("上一页"), b -> {
            if (pageIndex > 0) pageIndex--;
        }).bounds(cx - 120, y, 70, 20).build());

        addRenderableWidget(Button.builder(Component.literal("下一页"), b -> {
            if (pageIndex + 1 < pages.size()) pageIndex++;
            else this.onClose();
        }).bounds(cx - 35, y, 70, 20).build());

        addRenderableWidget(Button.builder(Component.literal("关闭"), b -> this.onClose())
                .bounds(cx + 50, y, 70, 20).build());
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx);
        int cx = this.width / 2;
        int boxW = 280;
        int boxH = 120;
        int left = cx - boxW / 2;
        int top = this.height / 2 - boxH / 2 - 10;
        gfx.fill(left, top, left + boxW, top + boxH, 0xCC1A1A24);
        gfx.drawCenteredString(this.font, "§6§l" + speakerTitle + " §7(" + (pageIndex + 1) + "/" + pages.size() + ")", cx, top + 10, 0xFFFFFF);

        String text = pages.get(Math.min(pageIndex, pages.size() - 1));
        List<FormattedCharSequence> lines = this.font.split(Component.literal(text), boxW - 24);
        int ly = top + 30;
        for (FormattedCharSequence line : lines) {
            gfx.drawString(this.font, line, left + 12, ly, 0xF0F0F0);
            ly += 12;
        }
        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
