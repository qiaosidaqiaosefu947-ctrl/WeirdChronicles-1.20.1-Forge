package com.weirdchronicles.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.WeirdActionPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * NPC 商店买卖界面 (Full port of WeirdChroniclesStore.py: Buy/Sell + batch quantity x1/x8/x16/x64 + pagination).
 */
public class WeirdStoreScreen extends Screen {
    private static final int PAGE_SIZE = 6;
    private static final int[] BATCH_OPTIONS = {1, 8, 16, 64};

    private final String shopkeeperId;
    private boolean sellMode = false;
    private int page = 0;
    private int batchIdx = 0;

    public WeirdStoreScreen(String shopkeeperId) {
        super(Component.literal("商铺"));
        this.shopkeeperId = shopkeeperId;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int qty = BATCH_OPTIONS[batchIdx];

        addRenderableWidget(Button.builder(Component.literal(sellMode ? "购买" : "§a[购买]"), b -> {
            this.sellMode = false;
            this.page = 0;
            this.rebuildWidgets();
        }).bounds(cx - 120, 28, 76, 18).build());

        addRenderableWidget(Button.builder(Component.literal(sellMode ? "§e[出售]" : "出售"), b -> {
            this.sellMode = true;
            this.page = 0;
            this.rebuildWidgets();
        }).bounds(cx - 40, 28, 76, 18).build());

        addRenderableWidget(Button.builder(Component.literal("§b批量: x" + qty), b -> {
            this.batchIdx = (this.batchIdx + 1) % BATCH_OPTIONS.length;
            this.rebuildWidgets();
        }).bounds(cx + 42, 28, 78, 18).build());

        JsonObject entityObj = ConfigManager.ENTITY_CONFIG.get(shopkeeperId);
        if (entityObj == null || !entityObj.has("store")) return;
        JsonObject store = entityObj.getAsJsonObject("store");
        String modeKey = sellMode ? "sell" : "buy";
        if (!store.has(modeKey)) return;
        JsonArray list = store.getAsJsonArray(modeKey);

        int start = page * PAGE_SIZE;
        int end = Math.min(list.size(), start + PAGE_SIZE);
        int startY = 52;
        for (int i = start; i < end; i++) {
            final int idx = i;
            JsonObject entry = list.get(i).getAsJsonObject();
            JsonObject itemObj = entry.getAsJsonObject("item");
            String rawItemId = itemObj.get("itemName").getAsString();
            ResourceLocation itemLoc = ResourceLocation.tryParse(rawItemId);
            Item regItem = itemLoc == null ? null : ForgeRegistries.ITEMS.getValue(itemLoc);
            String itemName = regItem != null ? regItem.getDescription().getString() : rawItemId.replace("weird_chronicles:", "");
            int cnt = (itemObj.has("count") ? itemObj.get("count").getAsInt() : 1) * qty;
            JsonArray m = entry.getAsJsonArray("money");
            int totalCopper = (m.get(0).getAsInt() + m.get(1).getAsInt() * 100 + m.get(2).getAsInt() * 10000) * qty;
            int g = totalCopper / 10000;
            int s = (totalCopper % 10000) / 100;
            int c = totalCopper % 100;
            String price = g + "金" + s + "银" + c + "铜";
            String label = (sellMode ? "出售 " : "购买 ") + itemName + " x" + cnt + " (" + price + ")";
            WeirdActionPacket.Action act = sellMode ? WeirdActionPacket.Action.SHOP_SELL : WeirdActionPacket.Action.SHOP_BUY;
            int packedArg = (qty << 16) | (idx & 0xFFFF);
            addRenderableWidget(Button.builder(Component.literal(label), b ->
                ModNetwork.sendToServer(new WeirdActionPacket(act, shopkeeperId, packedArg, false))
            ).bounds(cx - 120, startY + (i - start) * 22, 240, 20).build());
        }

        if (list.size() > PAGE_SIZE) {
            int navY = startY + PAGE_SIZE * 22 + 4;
            if (page > 0) {
                addRenderableWidget(Button.builder(Component.literal("上一页"), b -> {
                    this.page--;
                    this.rebuildWidgets();
                }).bounds(cx - 110, navY, 90, 18).build());
            }
            if (end < list.size()) {
                addRenderableWidget(Button.builder(Component.literal("下一页"), b -> {
                    this.page++;
                    this.rebuildWidgets();
                }).bounds(cx + 20, navY, 90, 18).build());
            }
        }
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gfx);
        gfx.drawCenteredString(this.font, "§6§l商铺交易 (" + shopkeeperId.replace("weird_chronicles:", "") + ")", this.width / 2, 12, 0xFFFFFF);
        super.render(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
