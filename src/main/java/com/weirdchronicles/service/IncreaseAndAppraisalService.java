package com.weirdchronicles.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.dimension.DimensionStructureService;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import com.weirdchronicles.quest.QuestSavedData;
import com.weirdchronicles.quest.QuestService;
import com.weirdchronicles.registry.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

/**
 * Clean server-side service porting EventManager.py's:
 * - Artifact Appraisal (weighted modulus grades 0..4)
 * - Artifact Enhancement (increase_stone + protection_scroll + exact probability & failure tiers)
 * - Artifact Dismantle (item_config loot)
 * - NPC Store Buy / Sell (validates item before spending currency; updates crafted quest progress)
 * - Dimension Teleport (server-side chapter unlock check + back_pos + quest tags 10/19 + Resistance V)
 */
public final class IncreaseAndAppraisalService {
    private static final double[][] GRADE_RANGES = {
        {0.5, 0.8}, {0.8, 1.0}, {1.0, 1.2}, {1.2, 1.5}, {1.5, 2.0}
    };
    public static final int[] DEFAULT_WEIGHTS = {50, 25, 20, 4, 1};

    private static final Map<String, String> DIM_KEY_TO_CHAPTER = Map.ofEntries(
        Map.entry("overworld", "源界"),
        Map.entry("boar_forest", "野猪林"),
        Map.entry("jingyang_ridge", "景阳冈"),
        Map.entry("peach_island", "桃花岛"),
        Map.entry("sword_tomb", "剑冢"),
        Map.entry("demon_seal", "封魔"),
        Map.entry("ghostfire_forest", "鬼火之森"),
        Map.entry("silent_plain", "寂静平原"),
        Map.entry("fengdu_ruins", "酆都废墟"),
        Map.entry("naihe_bridge", "奈何桥畔"),
        Map.entry("underworld", "阴曹地府")
    );

    private IncreaseAndAppraisalService() {}

    public static boolean appraiseIfNeeded(ServerPlayer player, ItemStack stack) {
        String id = PlayerAttributeService.itemId(stack);
        if (id == null) return false;
        ConfigManager.ArtifactDef def = ConfigManager.ARTIFACTS.get(id);
        if (def == null || def.stableGrade() || def.soulTalisman()) return false;
        CompoundTag tag = stack.getOrCreateTag();
        if (tag.contains("wc_modulus")) return false;

        int totalWeight = 0;
        for (int w : DEFAULT_WEIGHTS) totalWeight += w;
        int roll = player.getRandom().nextInt(totalWeight);
        int gradeIdx = 0;
        for (int i = 0; i < DEFAULT_WEIGHTS.length; i++) {
            roll -= DEFAULT_WEIGHTS[i];
            if (roll < 0) {
                gradeIdx = i;
                break;
            }
        }
        double lo = GRADE_RANGES[gradeIdx][0];
        double hi = GRADE_RANGES[gradeIdx][1];
        double modulus = Math.round((lo + player.getRandom().nextDouble() * (hi - lo)) * 10.0) / 10.0;
        tag.putInt("wc_grade", gradeIdx);
        tag.putDouble("wc_modulus", modulus);
        tag.putInt("wc_increase", 0);
        player.sendSystemMessage(Component.literal("§a法宝鉴定完成！品质系数: §f" + modulus));
        return true;
    }

    public static void tryIncreaseHeldArtifact(ServerPlayer player, boolean useProtectionScroll) {
        ItemStack held = player.getMainHandItem();
        String id = PlayerAttributeService.itemId(held);
        if (id == null || !ConfigManager.ARTIFACTS.containsKey(id)) {
            player.sendSystemMessage(Component.literal("§c需要手持法宝才能进行强化。"));
            return;
        }
        ConfigManager.ArtifactDef def = ConfigManager.ARTIFACTS.get(id);
        if (def.unableIncrease()) {
            player.sendSystemMessage(Component.literal("§c此法宝无法进行强化。"));
            return;
        }
        CompoundTag tag = held.getTag();
        if (!def.stableGrade() && !def.soulTalisman() && (tag == null || !tag.contains("wc_modulus"))) {
            player.sendSystemMessage(Component.literal("§c未鉴定的法宝无法强化，请先完成鉴定！"));
            return;
        }
        if (tag == null) {
            tag = held.getOrCreateTag();
        }

        int currentInc = tag.getInt("wc_increase");
        int needStones = (int) Math.floor(1 + currentInc * 0.5 + 0.5);
        Item stoneItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "increase_stone"));
        Item scrollItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "protection_scroll"));
        if (stoneItem == null || countItem(player, stoneItem) < needStones) {
            player.sendSystemMessage(Component.literal("§c增幅石不足，需要 " + needStones + " 个。"));
            return;
        }
        if (useProtectionScroll && (scrollItem == null || countItem(player, scrollItem) < 1)) {
            player.sendSystemMessage(Component.literal("§c背包内没有保护卷轴。"));
            return;
        }

        consumeItems(player, stoneItem, needStones);
        if (useProtectionScroll) consumeItems(player, scrollItem, 1);

        double luck = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).map(d -> d.getCachedLuck()).orElse(0.0);
        double chance = Math.max(1.0, 100.0 - currentInc * 5.0 + luck * 0.1);
        if (player.getRandom().nextDouble() * 100.0 < chance) {
            tag.putInt("wc_increase", currentInc + 1);
            player.level().playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0f, 1.2f);
            if (player.level() instanceof ServerLevel sl) {
                WeirdParticleEffects.spawn(sl, "weird_chronicles:increase_table", player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.7);
            }
            player.sendSystemMessage(Component.literal("§a强化成功！当前增幅 +" + (currentInc + 1)));
        } else {
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0f, 0.8f);
            if (currentInc > 15) {
                if (useProtectionScroll) {
                    tag.putInt("wc_increase", 0);
                    player.sendSystemMessage(Component.literal("§c强化失败，保护卷轴生效，增幅归零。"));
                } else {
                    held.shrink(1);
                    player.sendSystemMessage(Component.literal("§c强化失败，法宝已碎裂！"));
                    ModNetwork.sendToPlayer(OpenGuiPacket.closeScreen(), player);
                }
            } else if (currentInc > 10) {
                tag.putInt("wc_increase", 0);
                player.sendSystemMessage(Component.literal("§c强化失败，增幅归零。"));
            } else if (currentInc > 5) {
                tag.putInt("wc_increase", currentInc - 1);
                player.sendSystemMessage(Component.literal("§c强化失败，增幅降为 +" + (currentInc - 1)));
            } else {
                player.sendSystemMessage(Component.literal("§c强化失败。"));
            }
        }
    }

    public static void dismantleHeldArtifact(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        String id = PlayerAttributeService.itemId(held);
        if (id == null) return;
        Map<String, int[]> loot = ConfigManager.ARTIFACT_LOOT.get(id);
        if (loot == null || loot.isEmpty()) {
            player.sendSystemMessage(Component.literal("§c此物品无法分解。"));
            return;
        }
        held.shrink(1);
        for (Map.Entry<String, int[]> e : loot.entrySet()) {
            Item drop = ForgeRegistries.ITEMS.getValue(new ResourceLocation(e.getKey()));
            if (drop != null) {
                int min = e.getValue()[0];
                int max = Math.max(min, e.getValue()[1]);
                int cnt = min + player.getRandom().nextInt(max - min + 1);
                player.getInventory().placeItemBackInInventory(new ItemStack(drop, cnt));
            }
        }
        player.sendSystemMessage(Component.literal("§a法宝分解完成。"));
    }

    public static void teleportToDimension(ServerPlayer player, String dimKeyName) {
        if (player.getServer() == null || dimKeyName == null) return;
        ResourceKey<Level> targetKey = "overworld".equals(dimKeyName) ? Level.OVERWORLD : ModDimensions.ALL.get(dimKeyName);
        if (targetKey == null) return;
        if (player.level().dimension().equals(targetKey)) return;

        // Enforce chapter unlock on server side (matching WeirdChroniclesInfo.py L199)
        if (!"overworld".equals(dimKeyName) && !player.isCreative()) {
            String requiredChapter = DIM_KEY_TO_CHAPTER.get(dimKeyName);
            boolean globalUnlocked = requiredChapter == null
                    || QuestSavedData.get(player.getServer().overworld()).hasUnlockedChapter(requiredChapter);
            boolean unlocked = globalUnlocked || player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                    .map(d -> d.hasChapter(requiredChapter)).orElse(false);
            if (!unlocked) {
                player.sendSystemMessage(Component.literal("§c尚未解锁位面 [§f" + requiredChapter + "§c]，请先获取并使用对应篇章！"));
                return;
            }
        }

        ServerLevel target = player.getServer().getLevel(targetKey);
        if (target == null) return;

        DimensionStructureService.ensureDimensionStructures(target, dimKeyName);

        if ("boar_forest".equals(dimKeyName)) QuestService.triggerTag(player, "10");
        if ("ghostfire_forest".equals(dimKeyName)) QuestService.triggerTag(player, "19");

        // Save Overworld position when leaving Overworld (matching EventManager.py L369-377)
        if (player.level().dimension().equals(Level.OVERWORLD)) {
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d ->
                d.setBackPos(player.getX(), player.getY(), player.getZ())
            );
        }

        double destX = player.getX();
        double destY = player.getY();
        double destZ = player.getZ();
        boolean fixedSpawn = false;

        if ("overworld".equals(dimKeyName)) {
            var opt = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).resolve();
            if (opt.isPresent() && opt.get().hasBackPos()) {
                destX = opt.get().getBackX();
                destY = opt.get().getBackY();
                destZ = opt.get().getBackZ();
            } else {
                BlockPos sharedSpawn = target.getSharedSpawnPos();
                destX = sharedSpawn.getX() + 0.5;
                destY = sharedSpawn.getY() + 1.0;
                destZ = sharedSpawn.getZ() + 0.5;
            }
        } else if ("demon_seal".equals(dimKeyName)) {
            destX = 32.5;
            destY = 5.0;
            destZ = 32.5;
            fixedSpawn = true;
        } else if ("naihe_bridge".equals(dimKeyName)) {
            destX = 28.5;
            destY = 70.0;
            destZ = 17.5;
            fixedSpawn = true;
        }

        if (!fixedSpawn) {
            int bx = (int) Math.floor(destX);
            int by = (int) Math.floor(destY);
            int bz = (int) Math.floor(destZ);
            target.getChunk(bx >> 4, bz >> 4);
            BlockPos foot = new BlockPos(bx, by, bz);
            boolean safe = !target.getBlockState(foot.below()).isAir()
                && target.getBlockState(foot).isAir()
                && target.getBlockState(foot.above()).isAir();
            if (!safe) {
                int topY = target.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                destX = bx + 0.5;
                destY = Math.max(target.getMinBuildHeight() + 4, topY + 1);
                destZ = bz + 0.5;
            }
        }

        player.teleportTo(target, destX, destY, destZ, player.getYRot(), player.getXRot());
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, false, false));

        if ("demon_seal".equals(dimKeyName)) {
            player.sendSystemMessage(Component.literal("§e已进入封魔塔维度，可通过试炼面板开启各层挑战。"));
        } else if ("naihe_bridge".equals(dimKeyName)) {
            player.sendSystemMessage(Component.literal("§d已抵达奈何桥畔。"));
        }
    }

    public static boolean buyFromShop(ServerPlayer player, String shopkeeperId, int index, int amount) {
        JsonObject entityObj = ConfigManager.ENTITY_CONFIG.get(shopkeeperId);
        if (entityObj == null || !entityObj.has("store")) return false;
        JsonObject store = entityObj.getAsJsonObject("store");
        if (!store.has("buy")) return false;
        JsonArray list = store.getAsJsonArray("buy");
        if (index < 0 || index >= list.size()) return false;
        JsonObject entry = list.get(index).getAsJsonObject();

        // Validate item BEFORE spending currency (fixes P0-02 compile bug & prevents coin loss)
        if (!entry.has("item") || !entry.get("item").isJsonObject()) return false;
        JsonObject itemObj = entry.getAsJsonObject("item");
        if (!itemObj.has("itemName")) return false;
        String itemName = itemObj.get("itemName").getAsString();
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemName));
        if (item == null || item == Items.AIR) {
            player.sendSystemMessage(Component.literal("§c商品配置异常，无法购买: " + itemName));
            return false;
        }

        int buyTimes = Math.max(1, Math.min(64, amount));
        long unitCost = moneyArrayToCopper(entry.getAsJsonArray("money"));
        long totalCostLong = unitCost * (long) buyTimes;
        if (totalCostLong <= 0L || totalCostLong > Integer.MAX_VALUE) {
            player.sendSystemMessage(Component.literal("§c交易金额异常，无法购买。"));
            return false;
        }
        int totalCost = (int) totalCostLong;
        int unitCount = Math.max(1, itemObj.has("count") ? itemObj.get("count").getAsInt() : 1);
        int totalCount = unitCount * buyTimes;

        return player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).map(data -> {
            if (!data.spendMoney(totalCost)) {
                player.sendSystemMessage(Component.literal("§c货币不足，无法购买。"));
                return false;
            }
            // Split stacks strictly respecting item.getMaxStackSize() (prevents illegal 64-stacks of unstackable artifacts)
            int maxStack = Math.max(1, new ItemStack(item).getMaxStackSize());
            int remaining = totalCount;
            while (remaining > 0) {
                int give = Math.min(maxStack, remaining);
                player.getInventory().placeItemBackInInventory(new ItemStack(item, give));
                remaining -= give;
            }
            QuestService.addProgress(player, "crafted", itemName, totalCount);
            player.sendSystemMessage(Component.literal("§a购买成功！"));
            return true;
        }).orElse(false);
    }

    private static int moneyArrayToCopper(JsonArray arr) {
        if (arr == null || arr.size() < 3) return 0;
        return arr.get(0).getAsInt() + arr.get(1).getAsInt() * 100 + arr.get(2).getAsInt() * 10000;
    }

    private static int countItem(ServerPlayer player, Item item) {
        int sum = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) sum += s.getCount();
        }
        return sum;
    }

    private static void consumeItems(ServerPlayer player, Item item, int count) {
        int left = count;
        for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(item)) {
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
    }
}
