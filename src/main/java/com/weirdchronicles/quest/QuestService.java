package com.weirdchronicles.quest;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.combat.ArtifactEffectRegistry;
import com.weirdchronicles.combat.WorldGameplayEventHandler;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;

/**
 * Full port of QuestManager.py with clean Forge event bus hooks and
 * graceful end-of-version handling for main29 (original Bedrock placeholder).
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class QuestService {
    private QuestService() {}

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            reissueRewards(player);
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player) {
            ResourceLocation key = ForgeRegistries.BLOCKS.getKey(event.getState().getBlock());
            if (key != null) addProgress(player, "break", key.toString(), 1);
        }
    }

    @SubscribeEvent
    public static void onEntityKill(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) return;
        ServerPlayer player = WorldGameplayEventHandler.resolveKillerPlayer(event.getSource().getEntity(), event.getEntity().getServer());
        if (player != null) {
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
            if (key != null) addProgress(player, "kill", key.toString(), 1);
        }
    }

    @SubscribeEvent
    public static void onItemPickup(PlayerEvent.ItemPickupEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(event.getStack().getItem());
            if (key != null) addProgress(player, "pickup", key.toString(), event.getStack().getCount());
        }
    }

    @SubscribeEvent
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(event.getCrafting().getItem());
            if (key != null) addProgress(player, "crafted", key.toString(), event.getCrafting().getCount());
        }
    }

    public static void triggerTag(ServerPlayer player, String tag) {
        addProgress(player, "tag", tag, 1);
    }

    public static void addProgress(ServerPlayer player, String type, String target, int delta) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        QuestSavedData saved = QuestSavedData.get(server.overworld());
        boolean updated = false;

        for (String qid : new ArrayList<>(saved.getActiveQuests())) {
            ConfigManager.QuestDef def = ConfigManager.QUESTS.get(qid);
            if (def == null) continue;
            for (ConfigManager.QuestCondition cond : def.conditions()) {
                if (!cond.type().equals(type) || !cond.target().equals(target)) continue;
                String ck = condKey(cond);
                int cur = saved.getProgress(qid, ck);
                if (cur >= cond.requiredCount()) continue;
                saved.setProgress(qid, ck, Math.min(cond.requiredCount(), cur + delta));
                updated = true;
            }
        }
        if (updated) {
            server.getPlayerList().broadcastSystemMessage(Component.literal("§7任务进度更新."), false);
            checkCompletions(player);
        }
    }

    public static void checkCompletions(ServerPlayer triggerPlayer) {
        MinecraftServer server = triggerPlayer.getServer();
        if (server == null) return;
        QuestSavedData saved = QuestSavedData.get(server.overworld());

        for (String qid : new ArrayList<>(saved.getActiveQuests())) {
            ConfigManager.QuestDef def = ConfigManager.QUESTS.get(qid);
            if (def == null) continue;
            boolean allDone = true;
            for (ConfigManager.QuestCondition cond : def.conditions()) {
                if (saved.getProgress(qid, condKey(cond)) < cond.requiredCount()) {
                    allDone = false;
                    break;
                }
            }
            if (!allDone) continue;

            saved.completeQuest(qid, def.nextQuests());
            server.getPlayerList().broadcastSystemMessage(
                Component.literal("§a完成任务[§r" + def.title() + "§a]."), false
            );
            if (def.message() != null && !def.message().isEmpty()) {
                for (String msg : def.message()) {
                    triggerPlayer.sendSystemMessage(Component.literal("§e[怪异录] §r" + msg));
                }
                ModNetwork.sendToPlayer(OpenGuiPacket.talkScreen(def.title(), def.message()), triggerPlayer);
            }
            boolean reachedVersionEnd = def.nextQuests() == null || def.nextQuests().isEmpty()
                    || def.nextQuests().contains("main29");
            if (reachedVersionEnd) {
                server.getPlayerList().broadcastSystemMessage(
                    Component.literal("§6[怪异录] §e当前版本主线剧情（至 " + def.title() + "）已全部完成！原版后续篇章 main29 尚未开放，敬请期待。"), false
                );
            }
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                grantReward(p, def);
            }
            break;
        }
    }

    private static void grantReward(ServerPlayer player, ConfigManager.QuestDef def) {
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            if (data.hasClaimedReward(def.id())) return;
            for (ConfigManager.QuestReward r : def.rewards()) {
                if ("item".equals(r.type())) {
                    Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(r.itemId()));
                    if (item != null) {
                        player.getInventory().placeItemBackInInventory(new ItemStack(item, Math.max(1, r.count())));
                    }
                } else if ("ranks".equals(r.type())) {
                    data.addRankValue(r.rankIndex(), r.rankAmount());
                    ArtifactEffectRegistry.onAddRanks(player, data, r.rankAmount());
                    player.sendSystemMessage(Component.literal("§a获得 §f" + r.rankAmount() + "§a 点见闻值!"));
                }
            }
            data.markRewardClaimed(def.id());
        });
    }

    public static void reissueRewards(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        QuestSavedData saved = QuestSavedData.get(server.overworld());
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            if (!data.hasClaimedReward("init_book")) {
                Item book = ForgeRegistries.ITEMS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "weird_chronicles"));
                if (book != null) {
                    player.getInventory().placeItemBackInInventory(new ItemStack(book, 1));
                }
                data.markRewardClaimed("init_book");
            }
            for (String finishedId : saved.getFinishedQuests()) {
                if (finishedId.startsWith("main") && !data.hasClaimedReward(finishedId)) {
                    ConfigManager.QuestDef def = ConfigManager.QUESTS.get(finishedId);
                    if (def != null) grantReward(player, def);
                }
            }
        });
    }

    public static String condKey(ConfigManager.QuestCondition c) {
        return c.type() + "|" + c.target();
    }
}
