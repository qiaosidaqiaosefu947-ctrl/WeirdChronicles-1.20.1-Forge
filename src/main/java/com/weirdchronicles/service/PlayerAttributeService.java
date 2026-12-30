package com.weirdchronicles.service;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerData;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.SyncPlayerDataPacket;
import com.weirdchronicles.dimension.DemonSealTowerData;
import com.weirdchronicles.quest.QuestSavedData;
import com.weirdchronicles.registry.ModDimensions;
import com.weirdchronicles.registry.ModEffects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;

/**
 * Clean, deterministic attribute engine ported from StatisticsManager.py.
 * Runs every 10 ticks (0.5s) on server players to recalculate armor/weapon/artifact/pet/suit bonuses,
 * apply max-health modifier, regenerate shield & HP, enforce Tier-2 miasma, and sync HUD data.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class PlayerAttributeService {
    private static final UUID HEALTH_MODIFIER_ID = UUID.fromString("a7b8c9d0-1122-4455-8899-00aabbccdd01");

    private static final Map<String, Double> PET_RANK_MULT = Map.of(
        "nian1", 1.0, "nian2", 1.2, "nian3", 1.5, "nian4", 1.8, "nian5", 2.0, "nian6", 3.0
    );

    private static final Set<ResourceKey<Level>> MIASMA_DIMENSIONS = Set.of(
        ModDimensions.GHOSTFIRE_FOREST,
        ModDimensions.SILENT_PLAIN,
        ModDimensions.FENGDU_RUINS,
        ModDimensions.NAIHE_BRIDGE,
        ModDimensions.UNDERWORLD
    );

    private PlayerAttributeService() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        long tick = player.level().getGameTime();
        // Every 0.5s (10 ticks): recalculate attributes & sync HUD
        if (tick % 10 == 0) {
            recalculateAndSync(player, tick);
        }
        // Every 1.0s (20 ticks): miasma check
        if (tick % 20 == 0) {
            checkMiasma(player);
        }
    }

    /**
     * Convenience overload delegating to the 2-argument method with current world gameTime.
     */
    public static void recalculateAndSync(ServerPlayer player) {
        if (player == null) return;
        recalculateAndSync(player, player.level().getGameTime());
    }

    public static void recalculateAndSync(ServerPlayer player, long currentTick) {
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            Map<String, Double> totals = data.collectActiveTempBuffs(currentTick);
            Set<String> equippedIds = new HashSet<>();

            // 1. Worn Armor
            for (ItemStack armor : player.getArmorSlots()) {
                String id = itemId(armor);
                if (id != null && ConfigManager.ARMOR_ATTRS.containsKey(id)) {
                    mergeAttrs(totals, ConfigManager.ARMOR_ATTRS.get(id));
                    equippedIds.add(id);
                }
            }

            // 2. Artifacts (3 slots) + Soul Talisman Pet (1 slot)
            for (ItemStack special : data.getAllEquippedSpecials()) {
                String id = itemId(special);
                if (id == null) continue;
                ConfigManager.ArtifactDef def = ConfigManager.ARTIFACTS.get(id);
                if (def == null) continue;
                equippedIds.add(id);

                CompoundTag tag = special.getTag();
                if (def.soulTalisman()) {
                    String rank = tag != null && tag.contains("wc_rank") ? tag.getString("wc_rank") : "nian1";
                    double mult = PET_RANK_MULT.getOrDefault(rank, 1.0);
                    if (tag != null && tag.getBoolean("wc_mutation")) mult *= 1.5;
                    for (Map.Entry<String, Double> e : def.attributes().entrySet()) {
                        totals.merge(e.getKey(), Math.floor(e.getValue() * mult + 0.5), Double::sum);
                    }
                    // High-tier pet passives (nian4..nian6) from StatisticsManager.py
                    int highIdx = switch (rank) {
                        case "nian4" -> 0;
                        case "nian5" -> 1;
                        case "nian6" -> 2;
                        default -> -1;
                    };
                    if (highIdx >= 0) {
                        if ("weird_chronicles:soul_talisman_pheasant".equals(id)) {
                            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, highIdx, false, false));
                        } else if ("weird_chronicles:soul_talisman_bamboo_ghost".equals(id)) {
                            int[] regains = {3, 5, 10};
                            totals.merge("regain", (double) regains[highIdx], Double::sum);
                        }
                    }
                } else {
                    double modulus = tag != null && tag.contains("wc_modulus") ? tag.getDouble("wc_modulus") : 1.0;
                    int increase = tag != null ? tag.getInt("wc_increase") : 0;
                    for (Map.Entry<String, Double> e : def.attributes().entrySet()) {
                        double val = e.getValue();
                        if ((e.getKey().equals("health") || e.getKey().equals("shield") || e.getKey().equals("damage")) && val > 0) {
                            val = Math.floor(val * modulus + 0.5);
                            val += Math.floor(val * increase * 0.1 + 0.5);
                        }
                        totals.merge(e.getKey(), val, Double::sum);
                    }
                }
            }

            // 3. Held Weapon
            String heldId = itemId(player.getMainHandItem());
            if (heldId != null && ConfigManager.WEAPON_ATTRS.containsKey(heldId)) {
                mergeAttrs(totals, ConfigManager.WEAPON_ATTRS.get(heldId));
                equippedIds.add(heldId);
            }

            // 4. Armor / Weapon Set Bonuses (suit_config)
            for (ConfigManager.SuitBonus suit : ConfigManager.SUIT_BONUSES) {
                if (equippedIds.containsAll(suit.items())) {
                    mergeAttrs(totals, suit.attributes());
                }
            }

            // Apply Max Health modifier cleanly
            double bonusHealth = totals.getOrDefault("health", 0.0);
            AttributeInstance maxHp = player.getAttribute(Attributes.MAX_HEALTH);
            if (maxHp != null) {
                AttributeModifier existing = maxHp.getModifier(HEALTH_MODIFIER_ID);
                if (existing == null || existing.getAmount() != bonusHealth) {
                    if (existing != null) maxHp.removeModifier(HEALTH_MODIFIER_ID);
                    if (bonusHealth != 0.0) {
                        maxHp.addTransientModifier(new AttributeModifier(
                            HEALTH_MODIFIER_ID, "weird_chronicles_bonus_hp", bonusHealth, AttributeModifier.Operation.ADDITION
                        ));
                    }
                    if (player.getHealth() > player.getMaxHealth()) {
                        player.setHealth(player.getMaxHealth());
                    }
                }
            }

            // Periodic HP regain (original regain / 2)
            double regain = totals.getOrDefault("regain", 0.0);
            if (regain > 0.0 && player.getHealth() < player.getMaxHealth()) {
                player.heal((float) (regain / 2.0));
            }

            // Shield cap & out-of-combat regeneration (5 seconds = 100 ticks)
            double maxShield = totals.getOrDefault("shield", 0.0);
            data.setMaxShield(maxShield);
            if (maxShield > 0 && (currentTick - data.getLastHurtGameTime()) > 100) {
                double next = Math.min(maxShield, data.getCurrentShield() + Math.max(1.0, maxShield * 0.1));
                data.setCurrentShield(next);
            } else if (data.getCurrentShield() > maxShield) {
                data.setCurrentShield(maxShield);
            }

            // Cache melee bonus damage & secondary combat stats (#05)
            double dmg = totals.getOrDefault("damage", 0.0) + totals.getOrDefault("final_damage", 0.0);
            data.setCachedBonusDamage(dmg);
            data.setCachedCrit(totals.getOrDefault("crit", 0.0));
            data.setCachedCritDamage(totals.getOrDefault("crit_damage", 0.0));
            data.setCachedDodge(totals.getOrDefault("dodge", 0.0));
            data.setCachedBloodsuck(totals.getOrDefault("bloodsuck", 0.0));
            data.setCachedLuck(totals.getOrDefault("luck", 0.0));

            // Sync HUD, unlocked chapters & active quest packet to client
            int[] money = data.getMoney();
            String qId = "";
            String qTitle = "暂无进行中的主线任务";
            String qDesc = "";
            if (player.getServer() != null) {
                QuestSavedData qSaved = QuestSavedData.get(player.getServer().overworld());
                for (String active : qSaved.getActiveQuests()) {
                    ConfigManager.QuestDef qDef = ConfigManager.QUESTS.get(active);
                    if (qDef != null) {
                        qId = active;
                        qTitle = qDef.title();
                        qDesc = qDef.content().isEmpty() ? "" : qDef.content().get(0);
                        break;
                    }
                }
            }
            java.util.Set<String> mergedChapters = new java.util.HashSet<>(data.getChapters());
            if (player.getServer() != null) {
                QuestSavedData qChapters = QuestSavedData.get(player.getServer().overworld());
                mergedChapters.addAll(qChapters.getUnlockedChapters());
                for (String ch : data.getChapters()) {
                    qChapters.unlockChapter(ch);
                }
            }
            int clearedFloor = player.getServer() != null
                ? DemonSealTowerData.get(player.getServer().overworld()).getClearedFloor() : 1;
            java.util.List<String> slotInfo = new java.util.ArrayList<>(4);
            for (int i = 0; i < WeirdPlayerData.ARTIFACT_SLOTS; i++) {
                slotInfo.add(formatSlotSummary(data.getArtifact(i), "法宝" + (i + 1)));
            }
            slotInfo.add(formatSlotSummary(data.getPetSlot(), "灵宠"));
            ModNetwork.sendToPlayer(new SyncPlayerDataPacket(
                data.getRankTier(), data.getRankLevel(), data.getRankExp(),
                money[0], money[1], money[2],
                (int) data.getCurrentShield(), (int) data.getMaxShield(),
                qId, qTitle, qDesc,
                mergedChapters,
                clearedFloor, data.getCachedLuck(),
                data.getCachedBonusDamage(), data.getCachedCrit(),
                data.getCachedDodge(), data.getCachedBloodsuck(),
                slotInfo,
                data.isQinggongEnabled(), data.isJixingEnabled()
            ), player);
        });
    }

    private static void checkMiasma(ServerPlayer player) {
        if (!MIASMA_DIMENSIONS.contains(player.level().dimension())) {
            if (player.hasEffect(ModEffects.MIASMA.get())) {
                player.removeEffect(ModEffects.MIASMA.get());
            }
            return;
        }
        boolean globalUnderworld = player.getServer() != null
            && QuestSavedData.get(player.getServer().overworld()).hasUnlockedChapter("阴曹地府");
        boolean immuneByChapterOrShroud = globalUnderworld || player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
            .map(d -> d.hasChapter("阴曹地府")
                || d.getAllEquippedSpecials().stream().anyMatch(s -> "weird_chronicles:shroud".equals(itemId(s))))
            .orElse(false);
        if (player.hasEffect(ModEffects.IMMUNITY_MIASMA.get()) || immuneByChapterOrShroud) {
            if (player.hasEffect(ModEffects.MIASMA.get())) {
                player.removeEffect(ModEffects.MIASMA.get());
            }
            return;
        }
        player.addEffect(new MobEffectInstance(ModEffects.MIASMA.get(), 80, 0, false, true));
    }

    private static void mergeAttrs(Map<String, Double> target, Map<String, Double> src) {
        src.forEach((k, v) -> target.merge(k, v, Double::sum));
    }

    private static String formatSlotSummary(ItemStack s, String label) {
        if (s == null || s.isEmpty()) return label + ": 空";
        String name = s.getHoverName().getString();
        CompoundTag tag = s.getTag();
        if (tag != null) {
            if (tag.contains("wc_rank")) {
                String mut = tag.getBoolean("wc_mutation") ? "§d[变异]" : "";
                return label + ": " + name + " §e(" + tag.getString("wc_rank") + ")" + mut;
            }
            StringBuilder sb = new StringBuilder(label).append(": ").append(name);
            if (tag.contains("wc_modulus")) sb.append(" §b[").append(tag.getDouble("wc_modulus")).append("]");
            int inc = tag.getInt("wc_increase");
            if (inc > 0) sb.append(" §e+").append(inc);
            return sb.toString();
        }
        return label + ": " + name;
    }

    public static String itemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        return key != null ? key.toString() : null;
    }
}
