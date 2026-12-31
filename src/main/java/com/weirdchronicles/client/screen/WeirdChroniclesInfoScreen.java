package com.weirdchronicles.client.screen;

import com.weirdchronicles.client.ClientHudState;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.WeirdActionPacket;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * R12.2: Authentic 5-tab WeirdChronicles main UI faithfully recreating the original
 * NetEase layout with true 9-slice textures:
 * 1) 玩家: Stable 3D player model, currency bar with real coin icons, 8 stats, 4 artifact/pet slots,
 *    4x10 scrollable artifact grid with top-layer red barrier overlays, plus right-side switches (轻功/疾行/状态栏).
 * 2) 位面: Left dimension preview card (dark description box) + right 3-column realm layout using
 *    authentic dim0/dim1/dim2 frames and full-width lock talisman overlays.
 * 3) 任务: Active main quest panel & submit/refresh action.
 * 4) 轶事: Clean minimal slate (all old/custom changelogs removed per user request).
 * 5) 指南: Authentic original scrollable guide.png graphic + concise movement/hotkey add-on footer.
 */
public class WeirdChroniclesInfoScreen extends Screen {
    public enum Tab {
        PLAYER("玩家"),
        DIMENSION("位面"),
        QUEST("任务"),
        ANECDOTE("轶事"),
        GUIDE("指南");

        public final String label;
        Tab(String label) { this.label = label; }
    }

    /**
     * Realm entry with column (0=dim0, 1=dim1, 2=dim2) and row slot matching original NetEase layout.
     */
    private record RealmEntry(String dimKey, String name, String chapter, String texFile, String desc,
                              int tierCol, int rowSlot) {}

    private static final List<RealmEntry> REALMS = List.of(
        // Column 0 (dim0: 55x23)
        new RealmEntry("overworld", "源界", "源界", "dimension/0.png",
            "神弃之地，因为上古时期的绝地天通事件，灵炁逐渐减少至无。月圆和黑月之时源界似乎都有一些不一样。", 0, 0),
        new RealmEntry("boar_forest", "野猪林", "野猪林", "dimension/1238166703.png",
            "一阶位面：林深兽悍，野猪王盘踞于此。击败首领可获取进阶素材与下一篇章线索。", 0, 1),
        new RealmEntry("jingyang_ridge", "景阳冈", "景阳冈", "dimension/168704030.png",
            "一阶位面：山岗险峻，猛虎与悍匪出没，适合磨砺身法与战力。", 0, 2),
        new RealmEntry("ghostfire_forest", "鬼火之森", "鬼火之森", "dimension/174387273.png",
            "二阶位面：阴风森森、瘴气弥漫，入内前务必携带抗瘴装备或解锁阴曹地府篇章。", 0, 3),
        new RealmEntry("silent_plain", "寂静平原", "寂静平原", "dimension/303327100.png",
            "二阶位面：万籁俱寂的古战场遗迹，高阶妖邪潜伏于迷雾之中。", 0, 4),

        // Column 1 (dim1: 61x29)
        new RealmEntry("peach_island", "桃花岛", "桃花岛", "dimension/154185337.png",
            "一阶位面：落英缤纷却暗藏妖气，桃花仙与岛主守候于桃林深处。", 1, 0),
        new RealmEntry("sword_tomb", "剑冢", "剑冢", "dimension/169126609.png",
            "一阶位面：古剑林立，剑魂与剑修遗灵盘桓不散，盛产稀有兵刃素材。", 1, 1),
        new RealmEntry("fengdu_ruins", "酆都废墟", "酆都废墟", "dimension/182807940.png",
            "二阶位面：残垣断壁间阴兵游荡，蕴藏高阶魂符与地府秘宝。", 1, 2),
        new RealmEntry("naihe_bridge", "奈何桥畔", "奈何桥畔", "dimension/382184126.png",
            "二阶位面：忘川河畔孟婆守候，可交付轮回之物换取珍稀机缘。", 1, 3),

        // Column 2 (dim2: 61x34, skull-topped challenge/boss realms)
        new RealmEntry("demon_seal", "封魔", "封魔", "dimension/1551336042.png",
            "贯穿天地的高塔，联通数个世界，关押着超出位面力量的生物。做好准备再来吧！", 2, 0),
        new RealmEntry("underworld", "阴曹地府", "阴曹地府", "dimension/696058471.png",
            "二阶终极位面：幽冥深处强敌云集，解锁此篇章后将永久免疫二阶位面瘴气。", 2, 1)
    );

    // Clean minimal slate for 轶事 tab (all old 2021 & custom changelogs removed per user request)
    private static final List<String> ANECDOTE_LINES = List.of(
        "§6=== 怪异录 · 轶事 ===",
        "",
        "§7（暂无记录，待后续补充）"
    );

    private Tab currentTab;
    private int selectedRealmIdx = 0;
    private int invScrollRow = 0;
    private int guideScrollPx = 0;

    // Cached layout coordinates for mouse clicks
    private int uiX, uiY, uiW, uiH, topBarH;
    private int tabW, tabGap, tabStartX, tabY;
    private int closeX, closeY, closeSize;

    // Player tab regions
    private int eqX, eqY, eqW, eqH, eqGap;
    private int gridX, gridY, slotSize, slotGap, gridVisibleRows;
    private int switchX, switchY, switchW, switchH, switchGap;
    private int btnAppraiseX, btnAppraiseY, btnDismantleX, btnDismantleY, smallBtnW, smallBtnH;

    // Dimension tab regions
    private int goBtnX, goBtnY, goBtnW, goBtnH;
    private int realmAreaX, realmAreaY, realmColW, realmColGap;

    // Quest tab button
    private int questBtnX, questBtnY, questBtnW, questBtnH;

    public WeirdChroniclesInfoScreen() {
        this(Tab.PLAYER);
    }

    public WeirdChroniclesInfoScreen(Tab initialTab) {
        super(Component.literal("怪异录"));
        this.currentTab = initialTab != null ? initialTab : Tab.PLAYER;
    }

    @Override
    protected void init() {
        super.init();
        computeLayout();
    }

    private void computeLayout() {
        this.uiW = Math.min(this.width - 16, 428);
        this.uiH = Math.min(this.height - 16, 238);
        this.uiX = (this.width - uiW) / 2;
        this.uiY = (this.height - uiH) / 2;
        this.topBarH = 26;

        this.tabStartX = uiX + 8;
        this.tabY = uiY + 4;
        this.tabGap = 4;
        this.tabW = Math.min(66, (uiW - 46 - tabGap * 4) / 5);

        this.closeSize = 18;
        this.closeX = uiX + uiW - closeSize - 6;
        this.closeY = uiY + 4;

        int contentY = uiY + topBarH + 4;
        int contentH = uiH - topBarH - 8;

        // Player tab sub-regions
        int leftW = 108;
        this.eqX = uiX + leftW + 6;
        this.eqY = contentY + 4;
        this.eqW = 54;
        this.eqH = 34;
        this.eqGap = 4;

        this.smallBtnW = 54;
        this.smallBtnH = 16;
        this.btnAppraiseX = eqX;
        this.btnAppraiseY = eqY + 4 * (eqH + eqGap) + 2;
        this.btnDismantleX = eqX;
        this.btnDismantleY = btnAppraiseY + smallBtnH + 3;

        this.gridX = eqX + eqW + 8;
        this.gridY = contentY + 6;
        this.slotSize = 24;
        this.slotGap = 3;
        this.gridVisibleRows = Math.max(4, Math.min(7, (contentH - 12) / (slotSize + slotGap)));

        int gridTotalW = 4 * slotSize + 3 * slotGap;
        this.switchX = gridX + gridTotalW + 10;
        this.switchY = contentY + 12;
        this.switchW = Math.max(76, (uiX + uiW - 8) - switchX);
        this.switchH = 32;
        this.switchGap = 8;

        // Dimension tab regions
        this.goBtnX = uiX + 12;
        this.goBtnY = uiY + uiH - 28;
        this.goBtnW = 114;
        this.goBtnH = 22;

        this.realmAreaX = uiX + 142;
        this.realmAreaY = contentY + 6;
        this.realmColGap = 10;
        this.realmColW = Math.max(76, (uiX + uiW - 12 - realmAreaX - realmColGap * 2) / 3);

        // Quest tab button
        this.questBtnW = 110;
        this.questBtnH = 22;
        this.questBtnX = uiX + uiW - questBtnW - 16;
        this.questBtnY = uiY + uiH - 34;
    }

    private int[] realmButtonRect(RealmEntry r) {
        int col = r.tierCol();
        int bx = realmAreaX + col * (realmColW + realmColGap);
        if (col == 0) {
            // dim0: 55x23 -> compact 5 rows
            int bh = 30;
            int gap = 5;
            return new int[]{bx, realmAreaY + r.rowSlot() * (bh + gap), realmColW, bh};
        } else if (col == 1) {
            // dim1: 61x29 -> ornate 4 rows
            int bh = 36;
            int gap = 8;
            return new int[]{bx, realmAreaY + 2 + r.rowSlot() * (bh + gap), realmColW, bh};
        } else {
            // dim2: 61x34 -> skull-topped boss frames, vertically balanced
            int bh = 42;
            int by = realmAreaY + (r.rowSlot() == 0 ? 22 : 96);
            return new int[]{bx, by, realmColW, bh};
        }
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        computeLayout();
        this.renderBackground(gfx);

        // Main outer backdrop + crisp 9-sliced top bar
        gfx.fill(uiX, uiY, uiX + uiW, uiY + uiH, 0xCC1E1916);
        WeirdUiRenderer.drawTopBar(gfx, uiX, uiY, uiW, topBarH);
        gfx.renderOutline(uiX, uiY, uiW, uiH, 0xFF5A4634);

        // Top 5 tabs (玩家 / 位面 / 任务 / 轶事 / 指南) with true 9-slice buttons
        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            int tx = tabStartX + i * (tabW + tabGap);
            boolean active = (tabs[i] == currentTab);
            boolean hovered = inRect(mouseX, mouseY, tx, tabY, tabW, 18);
            WeirdUiRenderer.drawStyledButton(gfx, tx, tabY, tabW, 18, active, false, hovered);
            gfx.drawCenteredString(this.font, tabs[i].label, tx + tabW / 2, tabY + 5, active ? 0xFFFFFFFF : 0xFFEADBC4);
        }

        // Top-right close button X
        boolean closeHover = inRect(mouseX, mouseY, closeX, closeY, closeSize, closeSize);
        gfx.fill(closeX, closeY, closeX + closeSize, closeY + closeSize, closeHover ? 0x88AA3333 : 0x44000000);
        gfx.drawCenteredString(this.font, "×", closeX + closeSize / 2, closeY + 5, 0xFFFFFFFF);

        // Render active tab content
        switch (currentTab) {
            case PLAYER -> renderPlayerTab(gfx, mouseX, mouseY);
            case DIMENSION -> renderDimensionTab(gfx, mouseX, mouseY);
            case QUEST -> renderQuestTab(gfx, mouseX, mouseY);
            case ANECDOTE -> renderAnecdoteTab(gfx);
            case GUIDE -> renderGuideTab(gfx);
        }
    }

    private void renderPlayerTab(GuiGraphics gfx, int mouseX, int mouseY) {
        int contentY = uiY + topBarH + 2;
        int contentH = uiH - topBarH - 4;
        int leftW = 108;

        // Left parchment column using 9-sliced left_bar.png (border right=4 only)
        WeirdUiRenderer.drawLeftBar(gfx, uiX + 2, contentY, leftW, contentH);

        // Rank badge at top of left column
        int rankNeed = getCurrentRankNeed();
        String rankText = ClientHudState.getRankTitle() + ClientHudState.rankLevel + "级 (" + ClientHudState.rankExp + "/" + rankNeed + ")";
        WeirdUiRenderer.drawBarFrame(gfx, uiX + 6, contentY + 5, leftW - 10, 15);
        gfx.drawCenteredString(this.font, rankText, uiX + 1 + leftW / 2, contentY + 9, 0xFFF4E6C8);

        // Live 3D player model — use renderEntityInInventoryFollowsMouse (properly converts pixels via atan!)
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            int modelX = uiX + 2 + leftW / 2;
            int modelY = contentY + 92;
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                gfx, modelX, modelY, 30,
                (float) (modelX - mouseX),
                (float) (modelY - 40 - mouseY),
                mc.player
            );
        }

        // Currency bar (original money_bar.png + fixed singular item/ coin textures)
        int mbX = uiX + 5;
        int mbY = contentY + 100;
        int mbW = leftW - 10;
        WeirdUiRenderer.drawFullTex(gfx, WeirdUiRenderer.TEX_MONEY_BAR, mbX, mbY, mbW, 15);
        int coinY = mbY + 2;
        WeirdUiRenderer.drawFullTex(gfx, WeirdUiRenderer.TEX_COPPER_COIN, mbX + 4, coinY, 10, 10);
        gfx.drawString(this.font, String.valueOf(ClientHudState.copper), mbX + 15, coinY + 1, 0xFFE6A56E);
        WeirdUiRenderer.drawFullTex(gfx, WeirdUiRenderer.TEX_SILVER_COIN, mbX + 35, coinY, 10, 10);
        gfx.drawString(this.font, String.valueOf(ClientHudState.silver), mbX + 46, coinY + 1, 0xFFDADADA);
        WeirdUiRenderer.drawFullTex(gfx, WeirdUiRenderer.TEX_GOLD_COIN, mbX + 66, coinY, 10, 10);
        gfx.drawString(this.font, String.valueOf(ClientHudState.gold), mbX + 77, coinY + 1, 0xFFFFD84D);

        // 2x4 Stats box
        int stX = uiX + 6;
        int stY = contentY + 121;
        int stW = leftW - 12;
        int stH = Math.max(66, contentH - 127);
        gfx.fill(stX, stY, stX + stW, stY + stH, 0xCC70655E);
        gfx.renderOutline(stX, stY, stW, stH, 0xFF4A403A);

        int hp = mc.player != null ? (int) Math.round(mc.player.getMaxHealth()) : 20;
        int atk = mc.player != null
            ? (int) Math.round(mc.player.getAttributeValue(Attributes.ATTACK_DAMAGE) + ClientHudState.cachedBonusDamage)
            : (int) Math.round(ClientHudState.cachedBonusDamage);
        int col1 = stX + 4;
        int col2 = stX + stW / 2 + 2;
        int lh = 15;
        gfx.drawString(this.font, "生命:" + hp, col1, stY + 5, 0xFFF5F0E6);
        gfx.drawString(this.font, "护体:" + ClientHudState.shieldMax, col2, stY + 5, 0xFFF5F0E6);
        gfx.drawString(this.font, "攻击:" + atk, col1, stY + 5 + lh, 0xFFF5F0E6);
        gfx.drawString(this.font, "幸运:" + Math.round(ClientHudState.cachedLuck), col2, stY + 5 + lh, 0xFFF5F0E6);
        gfx.drawString(this.font, "恢复:0/s", col1, stY + 5 + lh * 2, 0xFFF5F0E6);
        gfx.drawString(this.font, "闪避:" + Math.round(ClientHudState.cachedDodge) + "%", col2, stY + 5 + lh * 2, 0xFFF5F0E6);
        gfx.drawString(this.font, "会心:" + Math.round(ClientHudState.cachedCrit) + "%", col1, stY + 5 + lh * 3, 0xFFF5F0E6);
        gfx.drawString(this.font, "吸血:" + Math.round(ClientHudState.cachedBloodsuck) + "%", col2, stY + 5 + lh * 3, 0xFFF5F0E6);

        // Middle column: 4 equipment slot buttons (3x 装备法宝 + 1x 装备魂符)
        String[] slotTitles = {"装备法宝", "装备法宝", "装备法宝", "装备魂符"};
        for (int i = 0; i < 4; i++) {
            int sy = eqY + i * (eqH + eqGap);
            boolean hovered = inRect(mouseX, mouseY, eqX, sy, eqW, eqH);
            String summary = i < ClientHudState.slotSummaries.size() ? ClientHudState.slotSummaries.get(i) : "";
            boolean equipped = !summary.isEmpty() && !summary.contains("空");
            WeirdUiRenderer.drawStyledButton(gfx, eqX, sy, eqW, eqH, equipped, false, hovered);
            gfx.drawCenteredString(this.font, slotTitles[i], eqX + eqW / 2, sy + 6, 0xFFF5EAD4);
            String sub = equipped ? "§a已佩戴" : "§7点击佩戴";
            gfx.drawCenteredString(this.font, sub, eqX + eqW / 2, sy + 19, 0xFFFFFF);
        }

        // Compact Appraise & Dismantle buttons below equipment slots
        if (btnDismantleY + smallBtnH <= uiY + uiH - 4) {
            boolean hApp = inRect(mouseX, mouseY, btnAppraiseX, btnAppraiseY, smallBtnW, smallBtnH);
            WeirdUiRenderer.drawStyledButton(gfx, btnAppraiseX, btnAppraiseY, smallBtnW, smallBtnH, false, false, hApp);
            gfx.drawCenteredString(this.font, "鉴定手持", btnAppraiseX + smallBtnW / 2, btnAppraiseY + 4, 0xFFEADBC4);

            boolean hDis = inRect(mouseX, mouseY, btnDismantleX, btnDismantleY, smallBtnW, smallBtnH);
            WeirdUiRenderer.drawStyledButton(gfx, btnDismantleX, btnDismantleY, smallBtnW, smallBtnH, false, false, hDis);
            gfx.drawCenteredString(this.font, "分解手持", btnDismantleX + smallBtnW / 2, btnDismantleY + 4, 0xFFEADBC4);
        }

        // Center-Right: 4 x 10 scrollable inventory artifact grid using 9-sliced slot.png + top-layer barrier.png
        Player player = mc.player;
        ItemStack hoveredStack = ItemStack.EMPTY;
        int totalRows = 10;
        int maxScroll = Math.max(0, totalRows - gridVisibleRows);
        invScrollRow = Math.max(0, Math.min(maxScroll, invScrollRow));

        for (int r = 0; r < gridVisibleRows; r++) {
            int dataRow = r + invScrollRow;
            for (int c = 0; c < 4; c++) {
                int idx = dataRow * 4 + c;
                int sx = gridX + c * (slotSize + slotGap);
                int sy = gridY + r * (slotSize + slotGap);
                WeirdUiRenderer.drawSlotFrame(gfx, sx, sy, slotSize, slotSize);

                if (player != null && idx < player.getInventory().getContainerSize()) {
                    ItemStack stack = player.getInventory().getItem(idx);
                    if (!stack.isEmpty()) {
                        gfx.renderItem(stack, sx + 4, sy + 4);
                        gfx.renderItemDecorations(this.font, stack, sx + 4, sy + 4);
                        String itemId = PlayerAttributeService.itemId(stack);
                        boolean equippable = itemId != null && ConfigManager.ARTIFACTS.containsKey(itemId);
                        if (!equippable) {
                            // Draw red prohibition barrier ABOVE item icon (z > 150) just like NetEase!
                            gfx.pose().pushPose();
                            gfx.pose().translate(0.0F, 0.0F, 220.0F);
                            WeirdUiRenderer.drawFullTex(gfx, WeirdUiRenderer.TEX_BARRIER, sx + 3, sy + 3, slotSize - 6, slotSize - 6);
                            gfx.pose().popPose();
                        } else if (inRect(mouseX, mouseY, sx, sy, slotSize, slotSize)) {
                            gfx.renderOutline(sx, sy, slotSize, slotSize, 0xFF55FF88);
                        }
                        if (inRect(mouseX, mouseY, sx, sy, slotSize, slotSize)) {
                            hoveredStack = stack;
                        }
                    }
                }
            }
        }

        // Scrollbar indicator next to 4x10 grid
        int sbX = gridX + 4 * slotSize + 3 * slotGap + 2;
        int sbH = gridVisibleRows * (slotSize + slotGap) - slotGap;
        gfx.fill(sbX, gridY, sbX + 3, gridY + sbH, 0x66333333);
        if (maxScroll > 0) {
            int thumbH = Math.max(16, sbH * gridVisibleRows / totalRows);
            int thumbY = gridY + (sbH - thumbH) * invScrollRow / maxScroll;
            gfx.fill(sbX, thumbY, sbX + 3, thumbY + thumbH, 0xFFD4C29A);
        }

        // Far-Right panel: Matching wuxia style switches (轻功 / 疾行 / 状态栏)
        gfx.drawCenteredString(this.font, "§6身法与设置", switchX + switchW / 2, switchY - 11, 0xFFE8D4A0);

        renderSwitchButton(gfx, mouseX, mouseY, switchX, switchY, switchW, switchH,
            WeirdUiRenderer.TEX_HUD_QINGGONG, "轻功", ClientHudState.qinggongEnabled);
        renderSwitchButton(gfx, mouseX, mouseY, switchX, switchY + (switchH + switchGap), switchW, switchH,
            WeirdUiRenderer.TEX_HUD_JIXING, "疾行", ClientHudState.jixingEnabled);
        renderSwitchButton(gfx, mouseX, mouseY, switchX, switchY + 2 * (switchH + switchGap), switchW, switchH,
            null, "状态栏", ClientHudState.hudVisible);

        if (!hoveredStack.isEmpty()) {
            gfx.renderTooltip(this.font, hoveredStack, mouseX, mouseY);
        }
    }

    private void renderSwitchButton(GuiGraphics gfx, int mouseX, int mouseY, int x, int y, int w, int h,
                                    ResourceLocation icon, String title, boolean enabled) {
        boolean hovered = inRect(mouseX, mouseY, x, y, w, h);
        WeirdUiRenderer.drawStyledButton(gfx, x, y, w, h, enabled, false, hovered);
        int textX = x + 6;
        if (icon != null) {
            int iconSize = 20;
            WeirdUiRenderer.drawFullTex(gfx, icon, x + 5, y + (h - iconSize) / 2, iconSize, iconSize);
            textX = x + 28;
        }
        gfx.drawString(this.font, title, textX, y + 6, 0xFFFFFFFF);
        gfx.drawString(this.font, enabled ? "§a已开启" : "§7已关闭", textX, y + 18, 0xFFFFFF);
    }

    private void renderDimensionTab(GuiGraphics gfx, int mouseX, int mouseY) {
        int contentY = uiY + topBarH + 2;
        int contentH = uiH - topBarH - 4;
        RealmEntry sel = REALMS.get(Math.max(0, Math.min(selectedRealmIdx, REALMS.size() - 1)));
        boolean selUnlocked = ClientHudState.hasChapter(sel.chapter());

        // Left preview card using authentic 9-sliced left_bar.png
        int cardX = uiX + 2;
        int cardW = 132;
        WeirdUiRenderer.drawLeftBar(gfx, cardX, contentY, cardW, contentH);

        // Large high-contrast title matching original NetEase screenshot
        gfx.pose().pushPose();
        gfx.pose().translate(cardX + (cardW - 4) / 2.0F, contentY + 8.0F, 0.0F);
        gfx.pose().scale(1.25F, 1.25F, 1.0F);
        gfx.drawCenteredString(this.font, sel.name(), 0, 0, 0xFFFFFFFF);
        gfx.pose().popPose();

        // Original dimension artwork banner
        int imgX = cardX + 14;
        int imgY = contentY + 26;
        int imgW = cardW - 32;
        int imgH = 52;
        WeirdUiRenderer.drawFullTex(gfx, WeirdUiRenderer.tex(sel.texFile()), imgX, imgY, imgW, imgH);
        gfx.renderOutline(imgX, imgY, imgW, imgH, 0xFF3E4A52);

        // Dark grey-brown lore description box matching original NetEase UI
        int descX = cardX + 8;
        int descY = contentY + 84;
        int descW = cardW - 20;
        int descH = Math.max(50, goBtnY - descY - 6);
        gfx.fill(descX, descY, descX + descW, descY + descH, 0xCC7B6F68);
        gfx.renderOutline(descX, descY, descW, descH, 0xFF524741);
        gfx.drawWordWrap(this.font, Component.literal(sel.desc()), descX + 5, descY + 5, descW - 10, 0xFFF8F4EC);

        // Bottom teleport button (9-sliced redwood / jade / locked)
        boolean goHover = inRect(mouseX, mouseY, goBtnX, goBtnY, goBtnW, goBtnH);
        String goLabel = "demon_seal".equals(sel.dimKey()) ? "进入封魔塔" : (selUnlocked ? "前往该位面" : "未解锁篇章");
        WeirdUiRenderer.drawStyledButton(gfx, goBtnX, goBtnY, goBtnW, goBtnH, selUnlocked, !selUnlocked, goHover);
        gfx.drawCenteredString(this.font, goLabel, goBtnX + goBtnW / 2, goBtnY + 7, selUnlocked ? 0xFFFFFFFF : 0xFFBBBBBB);

        // Right 3-column realm layout with dedicated dim0 / dim1 / dim2 frames & full-width lock.png
        for (int i = 0; i < REALMS.size(); i++) {
            RealmEntry r = REALMS.get(i);
            int[] rect = realmButtonRect(r);
            int bx = rect[0], by = rect[1], bw = rect[2], bh = rect[3];

            boolean unlocked = ClientHudState.hasChapter(r.chapter());
            boolean active = (i == selectedRealmIdx);
            boolean hovered = inRect(mouseX, mouseY, bx, by, bw, bh);

            ResourceLocation frameTex = switch (r.tierCol()) {
                case 0 -> unlocked ? WeirdUiRenderer.TEX_DIM0_ALLOW : WeirdUiRenderer.TEX_DIM0;
                case 1 -> unlocked ? WeirdUiRenderer.TEX_DIM1_ALLOW : WeirdUiRenderer.TEX_DIM1;
                default -> unlocked ? WeirdUiRenderer.TEX_DIM2_ALLOW : WeirdUiRenderer.TEX_DIM2;
            };
            WeirdUiRenderer.drawFullTex(gfx, frameTex, bx, by, bw, bh);

            if (active) {
                gfx.renderOutline(bx - 1, by - 1, bw + 2, bh + 2, 0xFFE8C86E);
            } else if (hovered) {
                gfx.fill(bx + 3, by + 3, bx + bw - 3, by + bh - 3, 0x22FFFFFF);
            }

            // Center label inside frame (boss dim2 has skull crest at top, shift text slightly down)
            int textY = by + (r.tierCol() == 2 ? (bh / 2 - 1) : (bh - 8) / 2);
            gfx.drawCenteredString(this.font, r.name(), bx + bw / 2, textY, unlocked ? 0xFFFFFFFF : 0xFFCFCFCF);

            // Locked realms: draw full-width talisman + padlock overlay centered across button just like NetEase!
            if (!unlocked) {
                int lockW = Math.min(bw - 8, 64);
                int lockH = Math.max(18, Math.round(lockW * 19.0F / 51.0F));
                int lx = bx + (bw - lockW) / 2;
                int ly = by + (r.tierCol() == 2 ? (bh - lockH) / 2 + 3 : (bh - lockH) / 2);
                WeirdUiRenderer.drawFullTex(gfx, WeirdUiRenderer.TEX_LOCK, lx, ly, lockW, lockH);
            }
        }
    }

    private void renderQuestTab(GuiGraphics gfx, int mouseX, int mouseY) {
        int contentY = uiY + topBarH + 10;
        int boxX = uiX + 14;
        int boxW = uiW - 28;

        WeirdUiRenderer.drawBarFrame(gfx, boxX, contentY, boxW, 24);
        String title = (ClientHudState.activeQuestTitle == null || ClientHudState.activeQuestTitle.isEmpty())
            ? "暂无进行中的主线任务" : ClientHudState.activeQuestTitle;
        gfx.drawCenteredString(this.font, "§e§l" + title, boxX + boxW / 2, contentY + 8, 0xFFFFFFFF);

        gfx.fill(boxX, contentY + 30, boxX + boxW, uiY + uiH - 42, 0x88141210);
        gfx.renderOutline(boxX, contentY + 30, boxW, uiY + uiH - 42 - (contentY + 30), 0xFF5A4634);
        String desc = (ClientHudState.activeQuestDesc == null || ClientHudState.activeQuestDesc.isEmpty())
            ? "打开《怪异录》探索源界与各位面，推进主线见闻。" : ClientHudState.activeQuestDesc;
        gfx.drawWordWrap(this.font, Component.literal(desc), boxX + 10, contentY + 40, boxW - 20, 0xFFEFE4D2);

        boolean qHover = inRect(mouseX, mouseY, questBtnX, questBtnY, questBtnW, questBtnH);
        WeirdUiRenderer.drawStyledButton(gfx, questBtnX, questBtnY, questBtnW, questBtnH, true, false, qHover);
        gfx.drawCenteredString(this.font, "提交 / 刷新任务", questBtnX + questBtnW / 2, questBtnY + 7, 0xFFFFFFFF);
    }

    private void renderAnecdoteTab(GuiGraphics gfx) {
        int boxX = uiX + 12;
        int boxY = uiY + topBarH + 8;
        int boxW = uiW - 24;
        int boxH = uiH - topBarH - 16;

        gfx.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xAA161311);
        gfx.renderOutline(boxX, boxY, boxW, boxH, 0xFF5A4634);

        for (int i = 0; i < ANECDOTE_LINES.size(); i++) {
            gfx.drawString(this.font, ANECDOTE_LINES.get(i), boxX + 12, boxY + 10 + i * 13, 0xFFEFE4D2);
        }
    }

    /**
     * Renders the authentic original scrollable guide.png (512x1676) inside a clipped viewport,
     * followed by a compact Forge-port add-on box explaining G wheel, H HUD toggle, 轻功 & 疾行.
     */
    private void renderGuideTab(GuiGraphics gfx) {
        int boxX = uiX + 10;
        int boxY = uiY + topBarH + 6;
        int boxW = uiW - 20;
        int boxH = uiH - topBarH - 12;

        gfx.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xCC161311);
        gfx.renderOutline(boxX, boxY, boxW, boxH, 0xFF5A4634);

        int viewW = boxW - 12;
        int imgDrawW = viewW;
        int imgDrawH = Math.round(imgDrawW * (1676.0F / 512.0F));
        int extraFooterH = 56;
        int totalContentH = imgDrawH + extraFooterH;
        int maxScroll = Math.max(0, totalContentH - (boxH - 8));
        guideScrollPx = Math.max(0, Math.min(maxScroll, guideScrollPx));

        gfx.enableScissor(boxX + 2, boxY + 2, boxX + boxW - 8, boxY + boxH - 2);
        int drawY = boxY + 4 - guideScrollPx;
        WeirdUiRenderer.drawFullTex(gfx, WeirdUiRenderer.TEX_GUIDE, boxX + 4, drawY, imgDrawW, imgDrawH);

        // Concise add-on section for our new features right below original guide graphic
        int fy = drawY + imgDrawH + 6;
        gfx.fill(boxX + 6, fy, boxX + boxW - 12, fy + extraFooterH - 8, 0xAA241D18);
        gfx.renderOutline(boxX + 6, fy, boxX + boxW - 12, extraFooterH - 8, 0xFF7A613E);
        gfx.drawString(this.font, "§6【新增操作与身法说明】", boxX + 12, fy + 5, 0xFFFFD86E);
        gfx.drawString(this.font, "§f· §eG 键§f：快捷轮盘（滑动选择 / 点击直达）；§eH 键§f：开关左上角状态栏", boxX + 12, fy + 18, 0xFFEFE4D2);
        gfx.drawString(this.font, "§f· §a轻功§f / §a疾行§f：在「玩家」页最右侧开关（二段跳 / 持续疾跑加速）", boxX + 12, fy + 31, 0xFFEFE4D2);
        gfx.disableScissor();

        // Scrollbar on right edge of guide viewport
        int sbX = boxX + boxW - 6;
        int sbH = boxH - 8;
        gfx.fill(sbX, boxY + 4, sbX + 3, boxY + 4 + sbH, 0x66333333);
        if (maxScroll > 0) {
            int thumbH = Math.max(18, sbH * (boxH - 8) / totalContentH);
            int thumbY = boxY + 4 + (sbH - thumbH) * guideScrollPx / maxScroll;
            gfx.fill(sbX, thumbY, sbX + 3, thumbY + thumbH, 0xFFD4C29A);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        computeLayout();

        if (inRect(mouseX, mouseY, closeX, closeY, closeSize, closeSize)) {
            this.onClose();
            return true;
        }

        Tab[] tabs = Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            int tx = tabStartX + i * (tabW + tabGap);
            if (inRect(mouseX, mouseY, tx, tabY, tabW, 18)) {
                this.currentTab = tabs[i];
                this.guideScrollPx = 0;
                return true;
            }
        }

        switch (currentTab) {
            case PLAYER -> { return handlePlayerClicks(mouseX, mouseY); }
            case DIMENSION -> { return handleDimensionClicks(mouseX, mouseY); }
            case QUEST -> {
                if (inRect(mouseX, mouseY, questBtnX, questBtnY, questBtnW, questBtnH)) {
                    ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.SHOW_QUEST, "", 0, false));
                    return true;
                }
            }
            default -> {}
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean handlePlayerClicks(double mouseX, double mouseY) {
        for (int i = 0; i < 4; i++) {
            int sy = eqY + i * (eqH + eqGap);
            if (inRect(mouseX, mouseY, eqX, sy, eqW, eqH)) {
                String summary = i < ClientHudState.slotSummaries.size() ? ClientHudState.slotSummaries.get(i) : "";
                boolean equipped = !summary.isEmpty() && !summary.contains("空");
                if (equipped) {
                    if (i < 3) {
                        ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.UNEQUIP_SLOT, "", i, false));
                    } else {
                        ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.UNEQUIP_SLOT, "", 0, true));
                    }
                } else {
                    ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.EQUIP_HELD_SPECIAL, "", 0, false));
                }
                return true;
            }
        }

        if (inRect(mouseX, mouseY, btnAppraiseX, btnAppraiseY, smallBtnW, smallBtnH)) {
            ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.APPRAISE_ARTIFACT, "", 0, false));
            return true;
        }
        if (inRect(mouseX, mouseY, btnDismantleX, btnDismantleY, smallBtnW, smallBtnH)) {
            ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.DISMANTLE_ARTIFACT, "", 0, false));
            return true;
        }

        Player player = Minecraft.getInstance().player;
        if (player != null) {
            for (int r = 0; r < gridVisibleRows; r++) {
                int dataRow = r + invScrollRow;
                for (int c = 0; c < 4; c++) {
                    int idx = dataRow * 4 + c;
                    int sx = gridX + c * (slotSize + slotGap);
                    int sy = gridY + r * (slotSize + slotGap);
                    if (inRect(mouseX, mouseY, sx, sy, slotSize, slotSize) && idx < player.getInventory().getContainerSize()) {
                        ItemStack stack = player.getInventory().getItem(idx);
                        String itemId = PlayerAttributeService.itemId(stack);
                        if (!stack.isEmpty() && itemId != null && ConfigManager.ARTIFACTS.containsKey(itemId)) {
                            ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.EQUIP_INVENTORY_SLOT, "", idx, false));
                            return true;
                        }
                    }
                }
            }
        }

        if (inRect(mouseX, mouseY, switchX, switchY, switchW, switchH)) {
            ClientHudState.qinggongEnabled = !ClientHudState.qinggongEnabled;
            ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.TOGGLE_QINGGONG, "", 0, false));
            return true;
        }
        if (inRect(mouseX, mouseY, switchX, switchY + (switchH + switchGap), switchW, switchH)) {
            ClientHudState.jixingEnabled = !ClientHudState.jixingEnabled;
            ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.TOGGLE_JIXING, "", 0, false));
            return true;
        }
        if (inRect(mouseX, mouseY, switchX, switchY + 2 * (switchH + switchGap), switchW, switchH)) {
            ClientHudState.hudVisible = !ClientHudState.hudVisible;
            return true;
        }
        return false;
    }

    private boolean handleDimensionClicks(double mouseX, double mouseY) {
        for (int i = 0; i < REALMS.size(); i++) {
            int[] rect = realmButtonRect(REALMS.get(i));
            if (inRect(mouseX, mouseY, rect[0], rect[1], rect[2], rect[3])) {
                this.selectedRealmIdx = i;
                return true;
            }
        }

        if (inRect(mouseX, mouseY, goBtnX, goBtnY, goBtnW, goBtnH)) {
            RealmEntry sel = REALMS.get(Math.max(0, Math.min(selectedRealmIdx, REALMS.size() - 1)));
            boolean creative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
            boolean unlocked = "overworld".equals(sel.dimKey()) || creative || ClientHudState.hasChapter(sel.chapter());
            if (!unlocked) return true;
            if ("demon_seal".equals(sel.dimKey())) {
                Minecraft.getInstance().setScreen(new WeirdTowerTeleportScreen(ClientHudState.towerClearedFloor));
            } else {
                ModNetwork.sendToServer(new WeirdActionPacket(WeirdActionPacket.Action.TELEPORT_DIMENSION, sel.dimKey(), 0, false));
                this.onClose();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int dir = delta > 0 ? -1 : 1;
        if (currentTab == Tab.PLAYER) {
            invScrollRow = Math.max(0, Math.min(Math.max(0, 10 - gridVisibleRows), invScrollRow + dir));
            return true;
        }
        if (currentTab == Tab.GUIDE) {
            guideScrollPx = Math.max(0, guideScrollPx + dir * 28);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private static int getCurrentRankNeed() {
        if (ConfigManager.RANKS.isEmpty()) return 100;
        int idx = Math.max(0, Math.min(ClientHudState.rankTier, ConfigManager.RANKS.size() - 1));
        ConfigManager.RankTier def = ConfigManager.RANKS.get(idx);
        return Math.max(100, def.required());
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
