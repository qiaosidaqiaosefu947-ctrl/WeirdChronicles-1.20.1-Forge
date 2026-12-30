package com.weirdchronicles.client.screen;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.client.ClientHudState;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.WeirdActionPacket;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 法宝增幅台界面 (Port of WeirdChroniclesIncrease.py):
 * - 实时读取同步的 ClientHudState.cachedLuck 计算真实幸运加成成功率；
 * - 锁定打开界面时的快捷栏槽位与物品引用，滚轮切换或碎裂时自动关窗。
 */
public class WeirdIncreaseScreen extends Screen {
    private static final ResourceLocation TEX_BG = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/ui/weird_chronicles/increase/background.png");
    private static final ResourceLocation TEX_PROGRESS = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "textures/ui/weird_chronicles/increase/progress.png");

    private boolean useProtection = false;
    private int lockedSlot = -1;
    private String lockedItemId = "";

    public WeirdIncreaseScreen() {
        super(Component.literal("法宝增幅台"));
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            this.lockedSlot = mc.player.getInventory().selected;
            String id = PlayerAttributeService.itemId(mc.player.getMainHandItem());
            this.lockedItemId = id == null ? "" : id;
        }

        int cx = this.width / 2;
        int cy = this.height / 2;

        addRenderableWidget(Button.builder(Component.literal("保护卷轴: 关"), btn -> {
            useProtection = !useProtection;
            btn.setMessage(Component.literal("保护卷轴: " + (useProtection ? "§a开" : "关")));
        }).bounds(cx - 72, cy + 16, 144, 20).build());

        addRenderableWidget(Button.builder(Component.literal("§e开始增幅强化"), btn ->
            ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.INCREASE_ARTIFACT, "", 0, useProtection))
        ).bounds(cx - 72, cy + 40, 144, 20).build());
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            this.onClose();
            return;
        }
        ItemStack held = mc.player.getMainHandItem();
        String id = PlayerAttributeService.itemId(held);
        if (held.isEmpty() || id == null || !ConfigManager.ARTIFACTS.containsKey(id)
                || mc.player.getInventory().selected != lockedSlot
                || !lockedItemId.equals(id)) {
            this.onClose();
        }
    }

    private static int countPlayerItem(Minecraft mc, String path) {
        if (mc.player == null) return 0;
        Item target = ForgeRegistries.ITEMS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, path));
        if (target == null) return 0;
        int sum = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack st = mc.player.getInventory().getItem(i);
            if (st.is(target)) sum += st.getCount();
        }
        return sum;
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx);
        int cx = this.width / 2;
        int cy = this.height / 2;
        int panelW = 236;
        int panelH = 168;
        int left = cx - panelW / 2;
        int top = cy - panelH / 2;

        gfx.blit(TEX_BG, left, top, 0, 0, panelW, panelH, panelW, panelH);
        gfx.renderOutline(left, top, panelW, panelH, 0xCC9C7A3C);
        gfx.drawCenteredString(this.font, "§d§l法宝增幅台", cx, top + 10, 0xFFFFFF);

        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            ItemStack held = mc.player.getMainHandItem();
            CompoundTag tag = held.getTag();
            int inc = tag != null ? tag.getInt("wc_increase") : 0;
            int need = (int) Math.floor(1 + inc * 0.5 + 0.5);
            double luck = ClientHudState.cachedLuck;
            double chance = Math.min(100.0, Math.max(1.0, 100.0 - inc * 5.0 + luck * 0.1));
            int stones = countPlayerItem(mc, "increase_stone");
            int scrolls = countPlayerItem(mc, "protection_scroll");

            gfx.drawCenteredString(this.font, "当前手持: §f" + held.getHoverName().getString() + " §e(+" + inc + ")", cx, top + 26, 0xFFFFFF);
            gfx.drawCenteredString(this.font, String.format("消耗增幅石: §b%d §7| 成功率: §a%.1f%%", need, chance), cx, top + 40, 0xFFFFFF);
            gfx.drawCenteredString(this.font, "背包库存: §b增幅石 x" + stones + " §7| §6保护卷轴 x" + scrolls, cx, top + 54, 0xFFFFFF);

            int barW = 160;
            int barH = 8;
            int barX = cx - barW / 2;
            int barY = top + 68;
            gfx.fill(barX, barY, barX + barW, barY + barH, 0xCC1B1E26);
            int fillW = Math.round(barW * (float) (chance / 100.0));
            if (fillW > 0) {
                gfx.blit(TEX_PROGRESS, barX, barY, 0, 0, fillW, barH, barW, barH);
            }
        }
        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
