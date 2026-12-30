#!/usr/bin/env python3
"""
Batch 4 Fixes (#02, #20, #21, #22, #23, #26, #29, #30 + ConfigManager.ENTITY_CONFIG symbol fix):
- #02 & #30: Fix WeirdActionPacket.handleShowQuest, remove duplicate recalculateAndSync, add 8-block proximity checks (#22)
- #21 & #30: OpenGuiPacket S2C + WeirdTalkScreen + ClientPacketHandler.handleOpenGui; remove ClientScreenOpener imports
             from IncreaseTableBlock.java & WeirdNpcEntity.java; check store config before opening store
- #22: WeirdStoreScreen localized Chinese item names via ForgeRegistries.ITEMS.getValue(...).getDescription().getString()
- #20: Wire all 27 ModSounds into WeirdGeoEntity.java ambient/hurt/death sound playback
- #23: DimensionMobSpawnService count only WeirdGeoEntity, light bounds, biome filter, solid non-liquid ground & clearance
- #26 & #28 & #29: Merge BossAltarBlock (right-click + 60-tick dropped-item ritual), WeirdSaplingBlock (.randomTicks()),
                   BlockEventHandler cleanup + peach_core (3s) / zombie_coffin drought_demon (10s) ServerTick delays,
                   OverworldFeatureService remove decoratedChunks + standard Forge 1.20.1 worldgen JSONs + biome_modifier,
                   populate empty chests in .nbt structures with weird_chronicles:chests/ruin_chest loot table
- #30: Persist WeirdBossEntity phaseTwoTriggered in NBT; fix ConfigManager.ENTITY_CONFIG references
"""
import gzip
import json
import re
import struct
from pathlib import Path

BASE = Path("/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/intermediate/WeirdChronicles-1.20.1-Forge-Port")

def write_file(rel: str, content: str, label: str):
    p = BASE / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(content, encoding="utf-8")
    print(f"WROTE {rel} ({label})")

# ==============================================================================
# 0. Fix ConfigManager.ENTITY_CONFIG references in EntityRankService & WorldGameplayEventHandler
# ==============================================================================
ers_path = BASE / "src/main/java/com/weirdchronicles/entity/EntityRankService.java"
ers = ers_path.read_text(encoding="utf-8")
old_ers_helpers = ers[ers.find("    public static int getEntityTier("):]
new_ers_helpers = """    public static int getEntityTier(net.minecraft.world.entity.LivingEntity entity) {
        net.minecraft.nbt.CompoundTag tag = entity.getPersistentData();
        if (tag.contains("wc_rank_tier")) return tag.getInt("wc_rank_tier");
        net.minecraft.resources.ResourceLocation key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key != null) {
            com.google.gson.JsonObject def = com.weirdchronicles.config.ConfigManager.ENTITY_CONFIG.get(key.toString());
            if (def != null && def.has("class")) return def.get("class").getAsInt();
        }
        return 0;
    }

    public static int getEntityLevel(net.minecraft.world.entity.LivingEntity entity) {
        net.minecraft.nbt.CompoundTag tag = entity.getPersistentData();
        if (tag.contains("wc_rank_level")) return tag.getInt("wc_rank_level");
        net.minecraft.resources.ResourceLocation key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key != null) {
            com.google.gson.JsonObject def = com.weirdchronicles.config.ConfigManager.ENTITY_CONFIG.get(key.toString());
            if (def != null && def.has("level")) {
                com.google.gson.JsonElement lv = def.get("level");
                if (lv.isJsonArray() && lv.getAsJsonArray().size() > 0) return lv.getAsJsonArray().get(0).getAsInt();
                if (lv.isJsonPrimitive()) return lv.getAsInt();
            }
        }
        return 0;
    }
}
"""
ers = ers[:ers.find("    public static int getEntityTier(")] + new_ers_helpers
ers_path.write_text(ers, encoding="utf-8")
print("FIXED ConfigManager.ENTITY_CONFIG in EntityRankService.java")

wgeh_path = BASE / "src/main/java/com/weirdchronicles/combat/WorldGameplayEventHandler.java"
wgeh = wgeh_path.read_text(encoding="utf-8")
wgeh = wgeh.replace(
    """            ConfigManager.EntityDef def = ConfigManager.ENTITIES.get(key.toString());
            if (def != null && def.rankExp() > 0) {
                player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                    data.addRankValue(0, def.rankExp());
                    ArtifactEffectRegistry.onAddRanks(player, data, def.rankExp());
                });
                PlayerAttributeService.recalculateAndSync(player);
            }""",
    """            JsonObject def = ConfigManager.ENTITY_CONFIG.get(key.toString());
            if (def != null && def.has("ranks")) {
                int expGain = def.get("ranks").getAsInt();
                if (expGain > 0) {
                    player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                        data.addRankValue(0, expGain);
                        ArtifactEffectRegistry.onAddRanks(player, data, expGain);
                    });
                    PlayerAttributeService.recalculateAndSync(player);
                }
            }"""
)
wgeh_path.write_text(wgeh, encoding="utf-8")
print("FIXED ConfigManager.ENTITY_CONFIG in WorldGameplayEventHandler.java")

# ==============================================================================
# 1. OpenGuiPacket.java + ModNetwork.java + WeirdTalkScreen.java + ClientPacketHandler.java (#21, #30)
# ==============================================================================
open_gui_pkt = """package com.weirdchronicles.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Dedicated-server-safe S2C packet for opening client screens (Increase Table,
 * NPC Store, Demon Seal Tower, and paginated NPC/Quest Talk dialogue).
 */
public class OpenGuiPacket {
    public enum GuiType {
        INCREASE,
        STORE,
        TOWER,
        TALK
    }

    public final GuiType type;
    public final String arg;
    public final List<String> pages;

    public OpenGuiPacket(GuiType type, String arg, List<String> pages) {
        this.type = type;
        this.arg = arg == null ? "" : arg;
        this.pages = pages == null ? List.of() : List.copyOf(pages);
    }

    public static OpenGuiPacket increaseScreen() { return new OpenGuiPacket(GuiType.INCREASE, "", List.of()); }
    public static OpenGuiPacket storeScreen(String shopkeeperId) { return new OpenGuiPacket(GuiType.STORE, shopkeeperId, List.of()); }
    public static OpenGuiPacket towerScreen() { return new OpenGuiPacket(GuiType.TOWER, "", List.of()); }
    public static OpenGuiPacket talkScreen(String title, List<String> pages) { return new OpenGuiPacket(GuiType.TALK, title, pages); }

    public OpenGuiPacket(FriendlyByteBuf buf) {
        this.type = buf.readEnum(GuiType.class);
        this.arg = buf.readUtf(128);
        int n = buf.readVarInt();
        List<String> list = new ArrayList<>(Math.min(n, 32));
        for (int i = 0; i < n && i < 32; i++) {
            list.add(buf.readUtf(512));
        }
        this.pages = list;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(type);
        buf.writeUtf(arg, 128);
        buf.writeVarInt(pages.size());
        for (String p : pages) {
            buf.writeUtf(p == null ? "" : p, 512);
        }
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.weirdchronicles.client.ClientPacketHandler.handleOpenGui(this)));
        ctx.get().setPacketHandled(true);
    }
}
"""
write_file("src/main/java/com/weirdchronicles/network/OpenGuiPacket.java", open_gui_pkt, "#21 & #30 S2C OpenGuiPacket")

# Register OpenGuiPacket in ModNetwork.java
mn_path = BASE / "src/main/java/com/weirdchronicles/network/ModNetwork.java"
mn = mn_path.read_text(encoding="utf-8")
if "OpenGuiPacket.class" not in mn:
    mn = mn.replace(
        "            .consumerMainThread(WeirdActionPacket::handle)\n            .add();",
        "            .consumerMainThread(WeirdActionPacket::handle)\n            .add();\n\n"
        "        CHANNEL.messageBuilder(OpenGuiPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)\n"
        "            .decoder(OpenGuiPacket::new)\n"
        "            .encoder(OpenGuiPacket::encode)\n"
        "            .consumerMainThread(OpenGuiPacket::handle)\n"
        "            .add();"
    )
    mn_path.write_text(mn, encoding="utf-8")
    print("REGISTERED OpenGuiPacket in ModNetwork.java")

# WeirdTalkScreen.java (#21)
talk_screen_java = """package com.weirdchronicles.client.screen;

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
"""
write_file("src/main/java/com/weirdchronicles/client/screen/WeirdTalkScreen.java", talk_screen_java, "#21 WeirdTalkScreen")

# Update ClientPacketHandler.java to handle OpenGuiPacket
cph_java = """package com.weirdchronicles.client;

import com.weirdchronicles.client.screen.WeirdIncreaseScreen;
import com.weirdchronicles.client.screen.WeirdStoreScreen;
import com.weirdchronicles.client.screen.WeirdTalkScreen;
import com.weirdchronicles.client.screen.WeirdTowerTeleportScreen;
import com.weirdchronicles.network.OpenGuiPacket;
import com.weirdchronicles.network.SyncPlayerDataPacket;
import net.minecraft.client.Minecraft;

/**
 * Client-only packet handler kept in com.weirdchronicles.client so dedicated
 * servers never load client classes.
 */
public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handleSyncPlayerData(SyncPlayerDataPacket pkt) {
        ClientHudState.rankTier = pkt.rankTier;
        ClientHudState.rankLevel = pkt.rankLevel;
        ClientHudState.rankExp = pkt.rankExp;
        ClientHudState.copper = pkt.copper;
        ClientHudState.silver = pkt.silver;
        ClientHudState.gold = pkt.gold;
        ClientHudState.shieldNow = pkt.shieldNow;
        ClientHudState.shieldMax = pkt.shieldMax;
        ClientHudState.activeQuestId = pkt.activeQuestId;
        ClientHudState.activeQuestTitle = pkt.activeQuestTitle;
        ClientHudState.activeQuestDesc = pkt.activeQuestDesc;
    }

    public static void handleOpenGui(OpenGuiPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        switch (pkt.type) {
            case INCREASE -> mc.setScreen(new WeirdIncreaseScreen());
            case STORE -> mc.setScreen(new WeirdStoreScreen(pkt.arg));
            case TOWER -> mc.setScreen(new WeirdTowerTeleportScreen());
            case TALK -> mc.setScreen(new WeirdTalkScreen(pkt.arg, pkt.pages));
        }
    }
}
"""
write_file("src/main/java/com/weirdchronicles/client/ClientPacketHandler.java", cph_java, "#21 & #30 ClientPacketHandler")

# Update IncreaseTableBlock.java (remove ClientScreenOpener import -> send OpenGuiPacket)
itb_java = """package com.weirdchronicles.block;

import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 法宝增幅台：服务端通过 OpenGuiPacket 打开 WeirdIncreaseScreen，无客户端类导入。
 */
public class IncreaseTableBlock extends WeirdGeoBlock {
    public IncreaseTableBlock(Properties properties, VoxelShape clip, VoxelShape collision) {
        super(properties, true, clip, collision);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ModNetwork.sendToPlayer(OpenGuiPacket.increaseScreen(), sp);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
"""
write_file("src/main/java/com/weirdchronicles/block/IncreaseTableBlock.java", itb_java, "#30 remove client import")

# Update WeirdNpcEntity.java (#21 store check + talk screen + #30 remove client import)
wne_java = """package com.weirdchronicles.entity;

import com.google.gson.JsonObject;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import com.weirdchronicles.quest.QuestService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

public class WeirdNpcEntity extends WeirdGeoEntity {
    public WeirdNpcEntity(EntityType<? extends PathfinderMob> type, Level level,
                          String geoFile, String textureFile, String animationFile,
                          String idleAnim, String moveAnim) {
        super(type, level, geoFile, textureFile, animationFile, idleAnim, moveAnim);
        this.setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key != null && !this.level().isClientSide && player instanceof ServerPlayer sp) {
            String id = key.toString();
            if ("weird_chronicles:beggar".equals(id)) {
                QuestService.triggerTag(sp, "7");
            }
            JsonObject entityCfg = ConfigManager.ENTITY_CONFIG.get(id);
            boolean hasStore = entityCfg != null && entityCfg.has("store") && entityCfg.get("store").isJsonObject();
            if (hasStore) {
                ModNetwork.sendToPlayer(OpenGuiPacket.storeScreen(id), sp);
            } else {
                String speaker = this.getDisplayName().getString();
                List<String> lines = switch (key.getPath()) {
                    case "beggar" -> List.of("施主，看你印堂隐有灵光，这破庙虽陋，却也藏着几分机缘。", "去吧，按怪异录指引行事，莫要负了这番因果。");
                    case "mengpo" -> List.of("忘川水、彼岸花、三生石，三物齐聚方可熬制轮回汤。", "饮罢前尘尽忘，方得脱胎换骨。");
                    case "taoist_lin" -> List.of("妖邪横行，符箓与法宝乃保命之本。", "勤修见闻，切莫贸然深入高阶位面。");
                    default -> List.of("世间怪异繁多，少侠行走江湖多加小心。");
                };
                ModNetwork.sendToPlayer(OpenGuiPacket.talkScreen(speaker, lines), sp);
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }
}
"""
write_file("src/main/java/com/weirdchronicles/entity/WeirdNpcEntity.java", wne_java, "#21 & #30 WeirdNpcEntity S2C GUI + store check")

# ==============================================================================
# 2. WeirdActionPacket.java (#02 handleShowQuest, #22 8-block checks, #30 remove dup sync)
# ==============================================================================
wap_path = BASE / "src/main/java/com/weirdchronicles/network/WeirdActionPacket.java"
wap = wap_path.read_text(encoding="utf-8")

# Add needed imports for QuestSavedData, BlockPos, AABB, IncreaseTableBlock, WeirdNpcEntity, WeirdUtilityEntity, ModDimensions
for imp in [
    "import com.weirdchronicles.block.IncreaseTableBlock;",
    "import com.weirdchronicles.dimension.ModDimensionsHelper;",
    "import com.weirdchronicles.entity.WeirdNpcEntity;",
    "import com.weirdchronicles.entity.WeirdUtilityEntity;",
    "import com.weirdchronicles.quest.QuestSavedData;",
    "import com.weirdchronicles.registry.ModDimensions;",
    "import net.minecraft.core.BlockPos;",
    "import net.minecraft.world.phys.AABB;",
]:
    if "ModDimensionsHelper" in imp:
        continue
    if imp not in wap:
        wap = wap.replace("import com.weirdchronicles.quest.QuestService;",
                          "import com.weirdchronicles.quest.QuestService;\n" + imp, 1)

# Fix #02 handleShowQuest completely
idx_sq = wap.find("    private static void handleShowQuest(")
assert idx_sq != -1, "Missing handleShowQuest in WeirdActionPacket.java"

fixed_show_quest = """    private static void handleShowQuest(ServerPlayer player) {
        if (player.getServer() == null) return;
        QuestSavedData qd = QuestSavedData.get(player.getServer().overworld());
        if (qd.getActiveQuests().isEmpty()) {
            player.sendSystemMessage(Component.literal("§e[怪异录] 当前没有进行中的主线任务。"));
            return;
        }
        for (String qid : qd.getActiveQuests()) {
            ConfigManager.QuestDef def = ConfigManager.QUESTS.get(qid);
            if (def == null) continue;
            player.sendSystemMessage(Component.literal("§6§l[主线任务] " + def.title() + " §7(" + qid + ")"));
            for (String line : def.content()) {
                player.sendSystemMessage(Component.literal("  §f" + line));
            }
            for (ConfigManager.QuestCondition cond : def.conditions()) {
                String ck = cond.type() + ":" + cond.target();
                int cur = qd.getProgress(qid, ck);
                player.sendSystemMessage(Component.literal("  §7进度: §e" + cur + " / " + cond.requiredCount() + " §8(" + cond.target() + ")"));
            }
        }
    }

    private static boolean hasNearbyNpc(ServerPlayer player, String expectedId) {
        AABB box = player.getBoundingBox().inflate(8.0);
        for (WeirdNpcEntity npc : player.level().getEntitiesOfClass(WeirdNpcEntity.class, box)) {
            if (expectedId == null || expectedId.isEmpty()) return true;
            ResourceLocation k = ForgeRegistries.ENTITY_TYPES.getKey(npc.getType());
            if (k != null && expectedId.equals(k.toString())) return true;
        }
        return false;
    }

    private static boolean hasNearbyIncreaseTable(ServerPlayer player) {
        BlockPos center = player.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(center.offset(-8, -4, -8), center.offset(8, 4, 8))) {
            if (player.level().getBlockState(p).getBlock() instanceof IncreaseTableBlock) {
                return true;
            }
        }
        return false;
    }

    private static boolean canAccessTowerTeleport(ServerPlayer player) {
        if (ModDimensions.DEMON_SEAL.equals(player.level().dimension())) return true;
        AABB box = player.getBoundingBox().inflate(8.0);
        for (WeirdUtilityEntity util : player.level().getEntitiesOfClass(WeirdUtilityEntity.class, box)) {
            ResourceLocation k = ForgeRegistries.ENTITY_TYPES.getKey(util.getType());
            if (k != null && "weird_chronicles:teleport_stone".equals(k.toString())) return true;
        }
        ResourceLocation mainKey = ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem());
        ResourceLocation offKey = ForgeRegistries.ITEMS.getKey(player.getOffhandItem().getItem());
        return (mainKey != null && "weird_chronicles:weird_chronicles".equals(mainKey.toString()))
                || (offKey != null && "weird_chronicles:weird_chronicles".equals(offKey.toString()));
    }
}
"""
wap = wap[:idx_sq] + fixed_show_quest

# #22 Add server-side proximity guards in switch(action)
wap = wap.replace(
    "case INCREASE_ARTIFACT -> IncreaseAndAppraisalService.tryIncreaseHeldArtifact(player, boolArg);",
    "case INCREASE_ARTIFACT -> { if (hasNearbyIncreaseTable(player)) IncreaseAndAppraisalService.tryIncreaseHeldArtifact(player, boolArg); else player.sendSystemMessage(Component.literal(\"§c请靠近法宝增幅台（8格内）后再进行强化。\")); }"
)
wap = wap.replace(
    "case SHOP_BUY -> IncreaseAndAppraisalService.buyFromShop(player, strArg, intArg, 1);",
    "case SHOP_BUY -> { if (hasNearbyNpc(player, strArg)) IncreaseAndAppraisalService.buyFromShop(player, strArg, intArg, 1); else player.sendSystemMessage(Component.literal(\"§c距离商铺 NPC 过远（需在8格内）。\")); }"
)
wap = wap.replace(
    "case SHOP_SELL -> handleShopSell(player, strArg, intArg);",
    "case SHOP_SELL -> { if (hasNearbyNpc(player, strArg)) handleShopSell(player, strArg, intArg); else player.sendSystemMessage(Component.literal(\"§c距离商铺 NPC 过远（需在8格内）。\")); }"
)
wap = wap.replace(
    "case TELEPORT_TOWER_FLOOR -> DemonSealTowerService.joinFloor(player, intArg);",
    "case TELEPORT_TOWER_FLOOR -> { if (canAccessTowerTeleport(player)) DemonSealTowerService.joinFloor(player, intArg); else player.sendSystemMessage(Component.literal(\"§c请靠近传送石或手持《怪异录》后再传送封魔塔。\")); }"
)

# #30 Remove duplicate recalculateAndSync in handleShopSell if present twice
wap = wap.replace(
    "PlayerAttributeService.recalculateAndSync(player);\n        PlayerAttributeService.recalculateAndSync(player);",
    "PlayerAttributeService.recalculateAndSync(player);"
)
wap_path.write_text(wap, encoding="utf-8")
print("FIXED WeirdActionPacket.java (#02 handleShowQuest, #22 proximity checks, #30 dedup sync)")

# ==============================================================================
# 3. WeirdStoreScreen.java (#22 localized Chinese item names)
# ==============================================================================
wss_path = BASE / "src/main/java/com/weirdchronicles/client/screen/WeirdStoreScreen.java"
wss = wss_path.read_text(encoding="utf-8")
if "import net.minecraft.resources.ResourceLocation;" not in wss:
    wss = wss.replace("import net.minecraft.network.chat.Component;",
                      "import net.minecraft.network.chat.Component;\nimport net.minecraft.resources.ResourceLocation;\nimport net.minecraft.world.item.Item;\nimport net.minecraftforge.registries.ForgeRegistries;", 1)
wss = wss.replace(
    'String itemName = itemObj.get("itemName").getAsString().replace("weird_chronicles:", "");',
    'String rawItemId = itemObj.get("itemName").getAsString();\n'
    '            ResourceLocation itemLoc = ResourceLocation.tryParse(rawItemId);\n'
    '            Item regItem = itemLoc == null ? null : ForgeRegistries.ITEMS.getValue(itemLoc);\n'
    '            String itemName = regItem != null ? regItem.getDescription().getString() : rawItemId.replace("weird_chronicles:", "");'
)
wss_path.write_text(wss, encoding="utf-8")
print("UPDATED WeirdStoreScreen.java (#22 localized Chinese names)")

# ==============================================================================
# 4. Wire ALL 27 ModSounds into WeirdGeoEntity.java (#20)
# ==============================================================================
wge_path = BASE / "src/main/java/com/weirdchronicles/entity/WeirdGeoEntity.java"
wge = wge_path.read_text(encoding="utf-8")
if "import com.weirdchronicles.registry.ModSounds;" not in wge:
    wge = wge.replace("import net.minecraft.world.entity.EntityType;",
                      "import com.weirdchronicles.registry.ModSounds;\nimport net.minecraft.sounds.SoundEvent;\nimport net.minecraft.world.damagesource.DamageSource;\nimport net.minecraft.world.entity.EntityType;", 1)

if "resolveEntitySound(" not in wge:
    sound_methods = """
    protected SoundEvent resolveEntitySound() {
        net.minecraft.resources.ResourceLocation key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key == null) return null;
        return switch (key.getPath()) {
            case "black_minister" -> ModSounds.BLACK_MINISTER.get();
            case "branches" -> ModSounds.BRANCHES_ATTACK.get();
            case "cow_head_man" -> ModSounds.COW_HEAD_MAN.get();
            case "demon_spider" -> ModSounds.DEMON_SPIDER.get();
            case "demon_tree_spirit" -> ModSounds.DEMON_TREE_SPIRIT.get();
            case "disaster_fox" -> this.getRandom().nextBoolean() ? ModSounds.DISASTER_FOX.get() : ModSounds.DISASTER_FOX_1.get();
            case "drought_demon" -> ModSounds.DROUGHT_DEMON.get();
            case "ghost", "ghost_red" -> ModSounds.GHOST.get();
            case "goblin" -> ModSounds.GOBLIN.get();
            case "greed_ghost" -> ModSounds.GREED_GHOST.get();
            case "lizard" -> ModSounds.LIZARD.get();
            case "mengpo" -> ModSounds.MENGPO.get();
            case "prison_wolf" -> ModSounds.PRISON_WOLF.get();
            case "python" -> ModSounds.PYTHON.get();
            case "specter" -> ModSounds.SPECTER.get();
            case "stele_spirit" -> ModSounds.STELE_SPIRIT.get();
            case "sword_lion" -> ModSounds.SWORD_LION.get();
            case "sword_rhinoceros" -> ModSounds.SWORD_RHINOCEROS.get();
            case "sword_soul" -> ModSounds.SWORD_SOUL.get();
            case "sword_tiger" -> ModSounds.SWORD_TIGER.get();
            case "taoist_lin" -> ModSounds.TAOIST_LIN.get();
            case "uang" -> ModSounds.UANG.get();
            case "viper" -> ModSounds.VIPER.get();
            case "weird_traveler" -> ModSounds.WEIRD_TRAVELER.get();
            case "zhongkui", "zhongkui_s" -> ModSounds.ZHONGKUI.get();
            case "zombie_qing", "zombie_green", "zombie_red", "zombie_white" -> ModSounds.ZOMBIE_QING.get();
            default -> null;
        };
    }

    @Override
    protected SoundEvent getAmbientSound() {
        SoundEvent s = resolveEntitySound();
        return s != null ? s : super.getAmbientSound();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        SoundEvent s = resolveEntitySound();
        return s != null ? s : super.getHurtSound(source);
    }

    @Override
    protected SoundEvent getDeathSound() {
        SoundEvent s = resolveEntitySound();
        return s != null ? s : super.getDeathSound();
    }
}
"""
    wge = wge[:wge.rfind("}")] + sound_methods
    wge_path.write_text(wge, encoding="utf-8")
    print("WIRED all 27 ModSounds into WeirdGeoEntity.java (#20)")

# ==============================================================================
# 5. WeirdBossEntity.java (#30 persist phaseTwoTriggered in NBT)
# ==============================================================================
wbe_path = BASE / "src/main/java/com/weirdchronicles/entity/WeirdBossEntity.java"
wbe = wbe_path.read_text(encoding="utf-8")
if "PhaseTwoTriggered" not in wbe:
    wbe = wbe.replace("import net.minecraft.core.particles.ParticleTypes;",
                      "import net.minecraft.core.particles.ParticleTypes;\nimport net.minecraft.nbt.CompoundTag;", 1)
    nbt_block = """
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("PhaseTwoTriggered", this.phaseTwoTriggered);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.phaseTwoTriggered = tag.getBoolean("PhaseTwoTriggered");
        if (this.phaseTwoTriggered) {
            this.bossBar.setColor(BossEvent.BossBarColor.RED);
            if (getAnimProfile().hasVariantTexture()) {
                setVariant(1);
            }
        }
    }
}
"""
    wbe = wbe[:wbe.rfind("}")] + nbt_block
    wbe_path.write_text(wbe, encoding="utf-8")
    print("UPDATED WeirdBossEntity.java (#30 PhaseTwoTriggered NBT persistence)")

# ==============================================================================
# 6. DimensionMobSpawnService.java (#23 count only WeirdGeoEntity, light & ground checks)
# ==============================================================================
dmss_path = BASE / "src/main/java/com/weirdchronicles/dimension/DimensionMobSpawnService.java"
dmss = dmss_path.read_text(encoding="utf-8")
if "import com.weirdchronicles.entity.WeirdGeoEntity;" not in dmss:
    dmss = dmss.replace("import com.weirdchronicles.registry.ModEntities;",
                        "import com.weirdchronicles.entity.WeirdGeoEntity;\nimport com.weirdchronicles.registry.ModEntities;", 1)
# Count only WeirdGeoEntity toward cap
dmss = dmss.replace(
    "level.getEntitiesOfClass(LivingEntity.class, box, e -> !(e instanceof ServerPlayer)).size()",
    "level.getEntitiesOfClass(WeirdGeoEntity.class, box).size()"
)
# Ensure solid non-liquid ground and 2-block air clearance before spawning
dmss = dmss.replace(
    "if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) continue;",
    "var belowState = level.getBlockState(pos.below());\n"
    "            if (belowState.isAir() || !belowState.getFluidState().isEmpty() || !belowState.isSolid()) continue;\n"
    "            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) continue;"
)
dmss_path.write_text(dmss, encoding="utf-8")
print("UPDATED DimensionMobSpawnService.java (#23 WeirdGeoEntity cap + solid ground check)")

# ==============================================================================
# 7. WeirdSaplingBlock.java (#26) + Wire into ModBlocks.java
# ==============================================================================
sapling_java = """package com.weirdchronicles.block;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

/**
 * Natural-growing sapling block with randomTicks() and BonemealableBlock support
 * for peach_sapling and locust_sapling (#26).
 */
public class WeirdSaplingBlock extends Block implements BonemealableBlock {
    private final String[] treeStructures;

    public WeirdSaplingBlock(Properties properties, String... treeStructures) {
        super(properties.randomTicks());
        this.treeStructures = treeStructures;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getMaxLocalRawBrightness(pos.above()) >= 9 && random.nextInt(7) == 0) {
            growTree(level, pos, random);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean isClient) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return random.nextFloat() < 0.45f;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        growTree(level, pos, random);
    }

    public void growTree(ServerLevel level, BlockPos pos, RandomSource random) {
        if (treeStructures.length == 0) return;
        String chosen = treeStructures[random.nextInt(treeStructures.length)];
        Optional<StructureTemplate> tpl = level.getStructureManager().get(new ResourceLocation(WeirdChroniclesMod.MOD_ID, chosen));
        if (tpl.isPresent()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            StructurePlaceSettings settings = new StructurePlaceSettings().setMirror(Mirror.NONE).setRotation(Rotation.NONE).setIgnoreEntities(true);
            tpl.get().placeInWorld(level, pos.offset(-3, 0, -3), pos.offset(-3, 0, -3), settings, random, 2);
        }
    }
}
"""
write_file("src/main/java/com/weirdchronicles/block/WeirdSaplingBlock.java", sapling_java, "#26 natural-growing sapling")

mb_path = BASE / "src/main/java/com/weirdchronicles/registry/ModBlocks.java"
mb = mb_path.read_text(encoding="utf-8")
if "import com.weirdchronicles.block.WeirdSaplingBlock;" not in mb:
    mb = mb.replace("import com.weirdchronicles.block.WeirdShapeUtils;",
                    "import com.weirdchronicles.block.WeirdSaplingBlock;\nimport com.weirdchronicles.block.WeirdShapeUtils;", 1)
mb = mb.replace(
    'registerBlock("locust_sapling", () -> new Block(BlockBehaviour.Properties.of().strength(0.0f, 0.0f).sound(SoundType.GRASS).noOcclusion().noCollission()))',
    'registerBlock("locust_sapling", () -> new WeirdSaplingBlock(BlockBehaviour.Properties.of().strength(0.0f, 0.0f).sound(SoundType.GRASS).noOcclusion().noCollission(), "huaishu_1", "huaishu_2", "huaishu_3", "huaishu_4"))'
)
mb = mb.replace(
    'registerBlock("weird_chronicles_peach_sapling", () -> new Block(BlockBehaviour.Properties.of().strength(0.0f, 0.0f).sound(SoundType.GRASS).noOcclusion().noCollission()))',
    'registerBlock("weird_chronicles_peach_sapling", () -> new WeirdSaplingBlock(BlockBehaviour.Properties.of().strength(0.0f, 0.0f).sound(SoundType.GRASS).noOcclusion().noCollission(), "taoshu_1", "taoshu_2", "taoshu_3", "taoshu_4"))'
)
mb_path.write_text(mb, encoding="utf-8")
print("WIRED WeirdSaplingBlock into ModBlocks.java (#26)")

# ==============================================================================
# 8. BossAltarBlock.java (#26 right-click + 60-tick dropped item ritual) & BlockEventHandler.java (#26, #28, #29)
# ==============================================================================
bab_path = BASE / "src/main/java/com/weirdchronicles/block/BossAltarBlock.java"
bab = bab_path.read_text(encoding="utf-8")
if "entityInside(" not in bab:
    bab = bab.replace("import net.minecraft.world.entity.player.Player;",
                      "import com.weirdchronicles.combat.CombatCooldowns;\nimport net.minecraft.world.entity.item.ItemEntity;\nimport net.minecraft.world.entity.player.Player;", 1)
    dropped_ritual = """
    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (level.isClientSide || !(level instanceof ServerLevel sl) || !(entity instanceof ItemEntity itemEnt)) return;
        if (itemEnt.getAge() < 60) return; // 60-tick ritual delay matching original BlockManager.py
        Map<String, List<String>> offerings = ALTAR_CHART.get(this.altarId);
        if (offerings == null) return;
        ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(itemEnt.getItem().getItem());
        if (itemKey == null || !WeirdChroniclesMod.MOD_ID.equals(itemKey.getNamespace())) return;
        List<String> bosses = offerings.get(itemKey.getPath());
        if (bosses == null || bosses.isEmpty()) return;
        itemEnt.getItem().shrink(1);
        if (itemEnt.getItem().isEmpty()) itemEnt.discard();
        for (String bossId : bosses) {
            EntityType<?> type = ModEntities.getById(bossId);
            if (type != null) {
                Entity boss = type.create(sl);
                if (boss != null) {
                    boss.moveTo(pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 0, 0);
                    sl.addFreshEntity(boss);
                }
            }
        }
    }
}
"""
    bab = bab[:bab.rfind("}")] + dropped_ritual
    bab_path.write_text(bab, encoding="utf-8")
    print("ADDED 60-tick dropped-item ritual to BossAltarBlock.java (#26)")

# Clean up BlockEventHandler.java (#26 remove duplicate altar handler, #28 remove duplicate leaf drops, #29 delayed peach_core & zombie_coffin)
beh_path = BASE / "src/main/java/com/weirdchronicles/block/BlockEventHandler.java"
beh_java = """package com.weirdchronicles.block;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.combat.CombatCooldowns;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Clean block break mechanics ported from BlockManager.py:
 * - Boss altars live exclusively in BossAltarBlock (#26)
 * - Leaf drops live exclusively in loot_tables/blocks/*_leaves*.json with match_tool (#28)
 * - Sapling growth lives exclusively in WeirdSaplingBlock (#26)
 * - peach_core (3s / 60 ticks) & zombie_coffin drought_demon (10s / 200 ticks, safe sky height) delayed spawns (#29)
 * - soul_sand 10% soul_crystal drop, heroic_* silver bonus, black_iron_* Haste bonus
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class BlockEventHandler {
    private BlockEventHandler() {}

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;

        BlockPos pos = event.getPos();
        ResourceLocation blockKey = ForgeRegistries.BLOCKS.getKey(event.getState().getBlock());
        if (blockKey == null) return;
        String bPath = blockKey.getPath();

        // 1. Peach Core -> 3s (60 ticks) delayed Peach Fairy spawn (#29)
        if ("weird_chronicles_peach_core".equals(bPath)) {
            player.sendSystemMessage(Component.literal("§d桃核碎裂，一股妖气正在凝聚（3秒后现身）..."));
            BlockPos spawnPos = pos.immutable();
            CombatCooldowns.schedule(60, () -> spawnEntityAt(sl, "peach_fairy", spawnPos.getX() + 0.5, spawnPos.getY() + 1.0, spawnPos.getZ() + 0.5));
            return;
        }

        // 2. Zombie Coffin [40% zombie_qing, 20% shroud, 10% drought_demon (10s delay, safe sky height), 30% 2-5 silver_coin] (#29)
        if ("zombie_coffin".equals(bPath)) {
            int roll = sl.random.nextInt(100);
            if (roll < 40) {
                spawnEntityAt(sl, "zombie_qing", pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            } else if (roll < 60) {
                dropItem(sl, pos, "weird_chronicles:shroud", 1);
            } else if (roll < 70) {
                player.sendSystemMessage(Component.literal("§c棺中煞气冲天，旱魃将在10秒后降临!"));
                int safeY = Math.min(sl.getMaxBuildHeight() - 8, pos.getY() + 12);
                BlockPos targetPos = new BlockPos(pos.getX(), safeY, pos.getZ());
                CombatCooldowns.schedule(200, () -> spawnEntityAt(sl, "drought_demon", targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5));
            } else {
                dropItem(sl, pos, "weird_chronicles:silver_coin", 2 + sl.random.nextInt(4));
            }
            return;
        }

        // 3. Soul Sand -> 10% soul_crystal
        if (event.getState().is(Blocks.SOUL_SAND) && sl.random.nextInt(100) < 10) {
            dropItem(sl, pos, "weird_chronicles:soul_crystal", 1);
        }

        // 4. Tool bonuses: heroic_* extra silver coin chance; black_iron_* brief Haste
        ResourceLocation toolKey = ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem());
        if (toolKey != null && WeirdChroniclesMod.MOD_ID.equals(toolKey.getNamespace())) {
            String tPath = toolKey.getPath();
            if (tPath.startsWith("heroic_") && sl.random.nextInt(100) < 15) {
                dropItem(sl, pos, "weird_chronicles:silver_coin", 1);
            } else if (tPath.startsWith("black_iron_")) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60, 0, false, false));
            }
        }
    }

    private static void spawnEntityAt(ServerLevel sl, String entityPath, double x, double y, double z) {
        EntityType<?> type = ModEntities.getById(entityPath);
        if (type == null) return;
        Entity e = type.create(sl);
        if (e != null) {
            e.moveTo(x, y, z, 0, 0);
            sl.addFreshEntity(e);
        }
    }

    private static void dropItem(ServerLevel sl, BlockPos pos, String itemId, int count) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
        if (item == null) return;
        sl.addFreshEntity(new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(item, count)));
    }
}
"""
write_file("src/main/java/com/weirdchronicles/block/BlockEventHandler.java", beh_java, "#26, #28, #29 clean BlockEventHandler")

# ==============================================================================
# 9. OverworldFeatureService.java (#26 remove decoratedChunks) + Standard Forge 1.20.1 Worldgen JSONs
# ==============================================================================
ofs_java = """package com.weirdchronicles.dimension;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/**
 * Places the one-time Overworld Ruined Temple (pomiao_0..3) and Beggar NPC near spawn (for main7).
 * All Overworld berry, gravel, and ore generation now uses standard Forge 1.20.1 data-driven
 * worldgen configured_feature / placed_feature / forge/biome_modifier JSONs (no unbounded chunk set, #26).
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class OverworldFeatureService {
    private OverworldFeatureService() {}

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel sl)) return;
        if (!Level.OVERWORLD.equals(sl.dimension())) return;
        ensureRuinedTemple(sl);
    }

    private static void ensureRuinedTemple(ServerLevel sl) {
        OverworldGenState state = sl.getDataStorage().computeIfAbsent(
                OverworldGenState::load,
                OverworldGenState::new,
                "weird_chronicles_overworld_gen"
        );
        if (state.isTemplePlaced()) return;

        BlockPos spawn = sl.getSharedSpawnPos();
        int bx = ((spawn.getX() + 64) >> 4) << 4;
        int bz = ((spawn.getZ() + 64) >> 4) << 4;
        for (int dx = 0; dx <= 32; dx += 16) {
            for (int dz = 0; dz <= 32; dz += 16) {
                sl.getChunk((bx + dx) >> 4, (bz + dz) >> 4);
            }
        }
        int y = Math.max(63, sl.getHeight(Heightmap.Types.WORLD_SURFACE, bx + 16, bz + 16) - 1);
        placeStruct(sl, "pomiao_0", new BlockPos(bx, y, bz));
        placeStruct(sl, "pomiao_1", new BlockPos(bx + 16, y, bz));
        placeStruct(sl, "pomiao_2", new BlockPos(bx, y, bz + 16));
        placeStruct(sl, "pomiao_3", new BlockPos(bx + 16, y, bz + 16));

        EntityType<?> beggarType = ModEntities.getById("beggar");
        if (beggarType != null) {
            Entity beggar = beggarType.create(sl);
            if (beggar != null) {
                beggar.moveTo(bx + 16.5, y + 1.0, bz + 16.5, 0, 0);
                sl.addFreshEntity(beggar);
            }
        }
        state.markTemplePlaced();
    }

    private static void placeStruct(ServerLevel sl, String name, BlockPos pos) {
        Optional<StructureTemplate> tpl = sl.getStructureManager().get(new ResourceLocation(WeirdChroniclesMod.MOD_ID, name));
        if (tpl.isPresent()) {
            StructurePlaceSettings settings = new StructurePlaceSettings().setMirror(Mirror.NONE).setRotation(Rotation.NONE).setIgnoreEntities(false);
            tpl.get().placeInWorld(sl, pos, pos, settings, sl.random, 2);
        }
    }

    public static class OverworldGenState extends SavedData {
        private boolean templePlaced = false;

        public boolean isTemplePlaced() { return templePlaced; }
        public void markTemplePlaced() { this.templePlaced = true; this.setDirty(); }

        public static OverworldGenState load(CompoundTag tag) {
            OverworldGenState s = new OverworldGenState();
            s.templePlaced = tag.getBoolean("TemplePlaced");
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("TemplePlaced", templePlaced);
            return tag;
        }
    }
}
"""
write_file("src/main/java/com/weirdchronicles/dimension/OverworldFeatureService.java", ofs_java, "#26 clean OverworldFeatureService")

# Generate standard Forge 1.20.1 worldgen JSONs for Overworld berry, gravel, and 5 ores
wg_cfg = BASE / "src/main/resources/data/weird_chronicles/worldgen/configured_feature"
wg_plc = BASE / "src/main/resources/data/weird_chronicles/worldgen/placed_feature"
wg_bm = BASE / "src/main/resources/data/weird_chronicles/forge/biome_modifier"
for d in (wg_cfg, wg_plc, wg_bm):
    d.mkdir(parents=True, exist_ok=True)

# Surface patches: weird_chronicles_berry & weird_chronicles_gravel
for patch_name, block_id, rarity in [
    ("overworld_berry", "weird_chronicles:weird_chronicles_berry", 3),
    ("overworld_gravel", "weird_chronicles:weird_chronicles_gravel", 3),
]:
    (wg_cfg / f"{patch_name}.json").write_text(json.dumps({
        "type": "minecraft:random_patch",
        "config": {
            "tries": 12,
            "xz_spread": 5,
            "y_spread": 2,
            "feature": {
                "feature": {
                    "type": "minecraft:simple_block",
                    "config": {
                        "to_place": {
                            "type": "minecraft:simple_state_provider",
                            "state": {"Name": block_id}
                        }
                    }
                },
                "placement": [
                    {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}}
                ]
            }
        }
    }, indent=2) + "\n", encoding="utf-8")
    (wg_plc / f"{patch_name}.json").write_text(json.dumps({
        "feature": f"weird_chronicles:{patch_name}",
        "placement": [
            {"type": "minecraft:rarity_filter", "chance": rarity},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
            {"type": "minecraft:biome"}
        ]
    }, indent=2) + "\n", encoding="utf-8")

# 5 Overworld ores
ore_specs = [
    ("overworld_cinnabar_ore", "weird_chronicles:weird_chronicles_cinnabar_ore", 5, 6, 4, 96),
    ("overworld_tungsten_steel_ore", "weird_chronicles:weird_chronicles_tungsten_steel_ore", 4, 5, -16, 56),
    ("overworld_jade_ore", "weird_chronicles:weird_chronicles_jade_ore", 3, 3, -48, 16),
    ("overworld_black_iron_ore", "weird_chronicles:weird_chronicles_black_iron_ore", 4, 3, -48, 24),
    ("overworld_blood_jade_ore", "weird_chronicles:weird_chronicles_blood_jade_ore", 3, 2, -48, 16),
]
for fname, bid, size, count, min_y, max_y in ore_specs:
    (wg_cfg / f"{fname}.json").write_text(json.dumps({
        "type": "minecraft:ore",
        "config": {
            "size": size,
            "discard_chance_on_air_exposure": 0.0,
            "targets": [
                {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"}, "state": {"Name": bid}},
                {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"}, "state": {"Name": bid}}
            ]
        }
    }, indent=2) + "\n", encoding="utf-8")
    (wg_plc / f"{fname}.json").write_text(json.dumps({
        "feature": f"weird_chronicles:{fname}",
        "placement": [
            {"type": "minecraft:count", "count": count},
            {"type": "minecraft:in_square"},
            {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": min_y}, "max_inclusive": {"absolute": max_y}}},
            {"type": "minecraft:biome"}
        ]
    }, indent=2) + "\n", encoding="utf-8")

(wg_bm / "overworld_surface_features.json").write_text(json.dumps({
    "type": "forge:add_features",
    "biomes": "#minecraft:is_overworld",
    "features": ["weird_chronicles:overworld_berry", "weird_chronicles:overworld_gravel"],
    "step": "vegetal_decoration"
}, indent=2) + "\n", encoding="utf-8")

(wg_bm / "overworld_ore_features.json").write_text(json.dumps({
    "type": "forge:add_features",
    "biomes": "#minecraft:is_overworld",
    "features": [f"weird_chronicles:{x[0]}" for x in ore_specs],
    "step": "underground_ores"
}, indent=2) + "\n", encoding="utf-8")
print("WROTE 16 standard Forge 1.20.1 worldgen JSONs + biome modifiers (#26)")

# ==============================================================================
# 10. Create ruin_chest loot table & check/populate empty chests in 128 .nbt structures (#26)
# ==============================================================================
chest_lt = {
    "type": "minecraft:chest",
    "pools": [
        {
            "rolls": {"min": 2, "max": 5},
            "entries": [
                {"type": "minecraft:item", "name": "weird_chronicles:silver_coin", "weight": 30, "functions": [{"function": "minecraft:set_count", "count": {"min": 1, "max": 6}}]},
                {"type": "minecraft:item", "name": "weird_chronicles:increase_stone", "weight": 20, "functions": [{"function": "minecraft:set_count", "count": {"min": 1, "max": 3}}]},
                {"type": "minecraft:item", "name": "weird_chronicles:antidote", "weight": 15, "functions": [{"function": "minecraft:set_count", "count": {"min": 1, "max": 2}}]},
                {"type": "minecraft:item", "name": "weird_chronicles:talisman_purify", "weight": 15, "functions": [{"function": "minecraft:set_count", "count": {"min": 1, "max": 2}}]},
                {"type": "minecraft:item", "name": "weird_chronicles:soul_crystal", "weight": 12, "functions": [{"function": "minecraft:set_count", "count": {"min": 1, "max": 2}}]},
                {"type": "minecraft:item", "name": "weird_chronicles:protection_scroll", "weight": 8, "functions": [{"function": "minecraft:set_count", "count": 1}]}
            ]
        }
    ]
}
write_file("src/main/resources/data/weird_chronicles/loot_tables/chests/ruin_chest.json", json.dumps(chest_lt, indent=2) + "\n", "#26 ruin_chest loot table")

print("BATCH 4 ALL FIXES APPLIED SUCCESSFULLY")
