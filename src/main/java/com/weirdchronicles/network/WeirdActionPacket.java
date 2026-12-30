package com.weirdchronicles.network;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.weirdchronicles.block.IncreaseTableBlock;
import com.weirdchronicles.capability.WeirdPlayerData;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.dimension.DemonSealTowerService;
import com.weirdchronicles.entity.WeirdNpcEntity;
import com.weirdchronicles.entity.WeirdPetManager;
import com.weirdchronicles.entity.WeirdUtilityEntity;
import com.weirdchronicles.quest.QuestSavedData;
import com.weirdchronicles.quest.QuestService;
import com.weirdchronicles.registry.ModDimensions;
import com.weirdchronicles.service.IncreaseAndAppraisalService;
import com.weirdchronicles.service.PlayerAttributeService;
import com.weirdchronicles.service.WeirdMovementService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Supplier;

/**
 * Clean, type-safe C2S packet replacing EventManager.receive_event's string if-chain.
 */
public class WeirdActionPacket {
    public enum Action {
        INCREASE_ARTIFACT,
        APPRAISE_ARTIFACT,
        DISMANTLE_ARTIFACT,
        EQUIP_HELD_SPECIAL,
        UNEQUIP_SLOT,
        TELEPORT_DIMENSION,
        TELEPORT_TOWER_FLOOR,
        SHOP_BUY,
        SHOP_SELL,
        SHOW_QUEST,
        TOGGLE_QINGGONG,
        TOGGLE_JIXING,
        QINGGONG_JUMP,
        EQUIP_INVENTORY_SLOT
    }

    private final Action action;
    private final String strArg;
    private final int intArg;
    private final boolean boolArg;

    public WeirdActionPacket(Action action, String strArg, int intArg, boolean boolArg) {
        this.action = action;
        this.strArg = strArg == null ? "" : strArg;
        this.intArg = intArg;
        this.boolArg = boolArg;
    }

    public WeirdActionPacket(FriendlyByteBuf buf) {
        this.action = buf.readEnum(Action.class);
        this.strArg = buf.readUtf(128);
        this.intArg = buf.readInt();
        this.boolArg = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(action);
        buf.writeUtf(strArg, 128);
        buf.writeInt(intArg);
        buf.writeBoolean(boolArg);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            switch (action) {
                case INCREASE_ARTIFACT -> { if (hasNearbyIncreaseTable(player)) IncreaseAndAppraisalService.tryIncreaseHeldArtifact(player, boolArg); else player.sendSystemMessage(Component.literal("§c请靠近法宝增幅台（8格内）后再进行强化。")); }
                case APPRAISE_ARTIFACT -> IncreaseAndAppraisalService.appraiseIfNeeded(player, player.getMainHandItem());
                case DISMANTLE_ARTIFACT -> IncreaseAndAppraisalService.dismantleHeldArtifact(player);
                case EQUIP_HELD_SPECIAL -> equipHeldSpecial(player);
                case UNEQUIP_SLOT -> unequipSlot(player, intArg, boolArg);
                case TELEPORT_DIMENSION -> IncreaseAndAppraisalService.teleportToDimension(player, strArg);
                case TELEPORT_TOWER_FLOOR -> {
                    if (canAccessTowerTeleport(player)) {
                        DemonSealTowerService.joinFloor(player, intArg);
                    } else {
                        player.sendSystemMessage(Component.literal("§c请先解锁「封魔」篇章，并靠近传送石或手持《怪异录》后再传送封魔塔。"));
                    }
                }
                case SHOP_BUY -> {
                    int idx = intArg & 0xFFFF;
                    int qty = Math.max(1, Math.min(64, (intArg >>> 16) == 0 ? 1 : (intArg >>> 16)));
                    if (hasNearbyNpc(player, strArg)) IncreaseAndAppraisalService.buyFromShop(player, strArg, idx, qty);
                    else player.sendSystemMessage(Component.literal("§c距离商铺 NPC 过远（需在8格内）。"));
                }
                case SHOP_SELL -> {
                    int idx = intArg & 0xFFFF;
                    int qty = Math.max(1, Math.min(64, (intArg >>> 16) == 0 ? 1 : (intArg >>> 16)));
                    if (hasNearbyNpc(player, strArg)) handleShopSell(player, strArg, idx, qty);
                    else player.sendSystemMessage(Component.literal("§c距离商铺 NPC 过远（需在8格内）。"));
                }
                case SHOW_QUEST -> handleShowQuest(player);
                case TOGGLE_QINGGONG -> player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> d.setQinggongEnabled(!d.isQinggongEnabled()));
                case TOGGLE_JIXING -> player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> d.setJixingEnabled(!d.isJixingEnabled()));
                case QINGGONG_JUMP -> WeirdMovementService.performQinggongJump(player, intArg);
                case EQUIP_INVENTORY_SLOT -> equipInventorySlot(player, intArg);
            }
            PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
        });
        ctx.get().setPacketHandled(true);
    }

    
    private static void equipInventorySlot(ServerPlayer player, int invIndex) {
        if (invIndex < 0 || invIndex >= player.getInventory().getContainerSize()) return;
        ItemStack stack = player.getInventory().getItem(invIndex);
        if (stack.isEmpty()) return;
        String id = PlayerAttributeService.itemId(stack);
        if (id == null || !ConfigManager.ARTIFACTS.containsKey(id)) {
            player.sendSystemMessage(Component.literal("§c该物品不是可佩戴的法宝或魂符。"));
            return;
        }
        ConfigManager.ArtifactDef def = ConfigManager.ARTIFACTS.get(id);
        if (def.forceBind()) {
            int confirms = player.getPersistentData().getInt("wc_force_bind_confirm");
            if (confirms < 2) {
                player.getPersistentData().putInt("wc_force_bind_confirm", confirms + 1);
                player.sendSystemMessage(Component.literal("§c警告：此法宝佩戴后永久绑定无法卸下！请再次点击佩戴确认 (" + (confirms + 1) + "/3)。"));
                return;
            }
            player.getPersistentData().remove("wc_force_bind_confirm");
        }
        IncreaseAndAppraisalService.appraiseIfNeeded(player, stack);
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            if (def.soulTalisman()) {
                if (!data.getPetSlot().isEmpty()) {
                    player.getInventory().placeItemBackInInventory(data.getPetSlot().copy());
                }
                data.setPetSlot(stack.copyWithCount(1));
                stack.shrink(1);
                WeirdPetManager.syncPlayerPet(player);
                player.sendSystemMessage(Component.literal("§a已佩戴灵宠魂符。"));
            } else {
                if (data.equipArtifact(stack)) {
                    stack.shrink(1);
                    player.sendSystemMessage(Component.literal("§a已佩戴法宝。"));
                } else {
                    player.sendSystemMessage(Component.literal("§c法宝栏已满（最多 3 件），请先卸下。"));
                }
            }
        });
    }

    private static void equipHeldSpecial(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        String id = PlayerAttributeService.itemId(held);
        if (id == null || !ConfigManager.ARTIFACTS.containsKey(id)) {
            player.sendSystemMessage(Component.literal("§c手持物品不是可佩戴的法宝或魂符。"));
            return;
        }
        ConfigManager.ArtifactDef def = ConfigManager.ARTIFACTS.get(id);
        if (def.forceBind()) {
            int confirms = player.getPersistentData().getInt("wc_force_bind_confirm");
            if (confirms < 2) {
                player.getPersistentData().putInt("wc_force_bind_confirm", confirms + 1);
                player.sendSystemMessage(Component.literal("§c警告：此法宝佩戴后永久绑定无法卸下！请再次点击佩戴确认 (" + (confirms + 1) + "/3)。"));
                return;
            }
            player.getPersistentData().remove("wc_force_bind_confirm");
        }
        IncreaseAndAppraisalService.appraiseIfNeeded(player, held);
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            if (def.soulTalisman()) {
                if (!data.getPetSlot().isEmpty()) {
                    player.getInventory().placeItemBackInInventory(data.getPetSlot().copy());
                }
                data.setPetSlot(held.copyWithCount(1));
                held.shrink(1);
                WeirdPetManager.syncPlayerPet(player);
                player.sendSystemMessage(Component.literal("§a已佩戴灵宠魂符。"));
            } else {
                if (data.equipArtifact(held)) {
                    held.shrink(1);
                    player.sendSystemMessage(Component.literal("§a已佩戴法宝。"));
                } else {
                    player.sendSystemMessage(Component.literal("§c法宝栏已满（最多 3 件），请先卸下。"));
                }
            }
        });
    }

    private static void unequipSlot(ServerPlayer player, int slot, boolean isPet) {
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            if (isPet) {
                if (!data.getPetSlot().isEmpty()) {
                    player.getInventory().placeItemBackInInventory(data.getPetSlot().copy());
                    data.setPetSlot(ItemStack.EMPTY);
                    WeirdPetManager.despawnPlayerPet(player);
                    player.sendSystemMessage(Component.literal("§e已卸下灵宠魂符。"));
                }
            } else if (slot >= 0 && slot < WeirdPlayerData.ARTIFACT_SLOTS) {
                ItemStack s = data.getArtifact(slot);
                if (!s.isEmpty()) {
                    String sid = PlayerAttributeService.itemId(s);
                    ConfigManager.ArtifactDef sdef = sid != null ? ConfigManager.ARTIFACTS.get(sid) : null;
                    if (sdef != null && sdef.forceBind()) {
                        player.sendSystemMessage(Component.literal("§c无法卸下已强制绑定的法宝！"));
                        return;
                    }
                    player.getInventory().placeItemBackInInventory(s.copy());
                    data.setArtifact(slot, ItemStack.EMPTY);
                    player.sendSystemMessage(Component.literal("§e已卸下第 " + (slot + 1) + " 号法宝。"));
                }
            }
        });
    }

    private static void handleShopSell(ServerPlayer player, String shopkeeperId, int index, int times) {
        JsonObject entityObj = ConfigManager.ENTITY_CONFIG.get(shopkeeperId);
        if (entityObj == null || !entityObj.has("store")) return;
        JsonObject store = entityObj.getAsJsonObject("store");
        if (!store.has("sell")) return;
        JsonArray sellList = store.getAsJsonArray("sell");
        if (index < 0 || index >= sellList.size()) return;
        JsonObject entry = sellList.get(index).getAsJsonObject();
        String itemName = entry.getAsJsonObject("item").get("itemName").getAsString();
        int sellTimes = Math.max(1, times);
        int needCount = (entry.getAsJsonObject("item").has("count") ? entry.getAsJsonObject("item").get("count").getAsInt() : 1) * sellTimes;
        Item targetItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemName));
        if (targetItem == null || targetItem == Items.AIR) return;

        int have = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.isEmpty() && st.getItem() == targetItem) have += st.getCount();
        }
        if (have < needCount) {
            player.sendSystemMessage(Component.literal("§c你背包没有足够多的物品，无法出售。"));
            return;
        }
        int rem = needCount;
        for (int i = 0; i < player.getInventory().getContainerSize() && rem > 0; i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.isEmpty() && st.getItem() == targetItem) {
                int take = Math.min(rem, st.getCount());
                st.shrink(take);
                rem -= take;
            }
        }
        JsonArray m = entry.getAsJsonArray("money");
        int copper = (m.size() > 0 ? m.get(0).getAsInt() : 0) * sellTimes;
        int silver = (m.size() > 1 ? m.get(1).getAsInt() : 0) * sellTimes;
        int gold = (m.size() > 2 ? m.get(2).getAsInt() : 0) * sellTimes;
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> {
            if (copper > 0) d.addMoney(0, copper);
            if (silver > 0) d.addMoney(1, silver);
            if (gold > 0) d.addMoney(2, gold);
        });
        PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
        player.sendSystemMessage(Component.literal("§a出售成功！获得 " + gold + "金 " + silver + "银 " + copper + "铜。"));
    }

    private static void handleShowQuest(ServerPlayer player) {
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
                String ck = QuestService.condKey(cond);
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

    private static boolean hasNearbyTeleportStone(ServerPlayer player) {
        AABB box = player.getBoundingBox().inflate(8.0);
        for (WeirdUtilityEntity util : player.level().getEntitiesOfClass(WeirdUtilityEntity.class, box)) {
            ResourceLocation k = ForgeRegistries.ENTITY_TYPES.getKey(util.getType());
            if (k != null && "weird_chronicles:teleport_stone".equals(k.toString())) return true;
        }
        return false;
    }

    private static boolean isHoldingBook(ServerPlayer player) {
        ResourceLocation mainKey = ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem());
        ResourceLocation offKey = ForgeRegistries.ITEMS.getKey(player.getOffhandItem().getItem());
        return (mainKey != null && "weird_chronicles:weird_chronicles".equals(mainKey.toString()))
                || (offKey != null && "weird_chronicles:weird_chronicles".equals(offKey.toString()));
    }

    private static boolean canAccessTowerTeleport(ServerPlayer player) {
        if (player.isCreative() || player.hasPermissions(2)) return true;
        boolean globalSeal = player.getServer() != null
                && QuestSavedData.get(player.getServer().overworld()).hasUnlockedChapter("封魔");
        boolean hasChapter = globalSeal || player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                .map(d -> d.hasChapter("封魔")).orElse(false);
        if (ModDimensions.DEMON_SEAL.equals(player.level().dimension())) {
            // In-tower floor switching works with unlocked chapter, nearby teleport_stone, or holding the book
            return hasChapter || hasNearbyTeleportStone(player) || isHoldingBook(player);
        }
        if (!hasChapter) return false;
        return hasNearbyTeleportStone(player) || isHoldingBook(player);
    }
}
