package com.weirdchronicles.combat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.dimension.DemonSealTowerService;
import com.weirdchronicles.dimension.DimensionStructureService;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.entity.EntityRankService;
import com.weirdchronicles.entity.WeirdMonsterEntity;
import com.weirdchronicles.entity.WeirdPetEntity;
import com.weirdchronicles.quest.QuestSavedData;
import com.weirdchronicles.registry.ModDimensions;
import com.weirdchronicles.registry.ModEntities;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Unified world gameplay event handler:
 * - #06 Auto-deposit copper/silver/gold coins on pickup (+ ArtifactEffectRegistry money bonus)
 * - #07 Food/consumable effects (percentage vs flat health matching modUtils.add_health),
 *       chapter_dim0..9 unlock/exp, seal_demon_scroll unified DemonSealTowerService.resetTower,
 *       dumpling 30s temp attributes, Jingyang Ridge liquor 8-block jushi boulder check
 * - #19 Tier-0 vanilla XP -> rankExp, player death rankExp deduction,
 *       FireworkRocketEntity spawn 5% Nian beast trigger (matching Bedrock EventManager.py L1199)
 * - Entity kill rank-exp grants (using EntityRankService.getExpPoint + pet owner attribution) and bench cleanup
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class WorldGameplayEventHandler {
    private static Map<String, JsonObject> rawFoodConfig = null;

    private WorldGameplayEventHandler() {}

    private static Map<String, JsonObject> getRawFoodConfig() {
        if (rawFoodConfig != null) return rawFoodConfig;
        rawFoodConfig = new HashMap<>();
        try (InputStream is = WorldGameplayEventHandler.class.getResourceAsStream("/data/weird_chronicles/config/food_config.json")) {
            if (is != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                    if (e.getValue().isJsonObject()) {
                        rawFoodConfig.put(e.getKey(), e.getValue().getAsJsonObject());
                    }
                }
            }
        } catch (Exception ignored) {}
        return rawFoodConfig;
    }

    private static MobEffect resolveEffect(String name) {
        if (name == null) return null;
        return switch (name.toLowerCase()) {
            case "poison" -> MobEffects.POISON;
            case "wither" -> MobEffects.WITHER;
            case "nausea", "confusion" -> MobEffects.CONFUSION;
            case "blindness" -> MobEffects.BLINDNESS;
            case "slowness", "mining_fatigue" -> MobEffects.MOVEMENT_SLOWDOWN;
            case "weakness" -> MobEffects.WEAKNESS;
            case "hunger" -> MobEffects.HUNGER;
            case "regeneration" -> MobEffects.REGENERATION;
            case "strength" -> MobEffects.DAMAGE_BOOST;
            case "speed" -> MobEffects.MOVEMENT_SPEED;
            case "resistance", "damage_resistance" -> MobEffects.DAMAGE_RESISTANCE;
            case "fire_resistance" -> MobEffects.FIRE_RESISTANCE;
            case "night_vision" -> MobEffects.NIGHT_VISION;
            case "absorption" -> MobEffects.ABSORPTION;
            case "haste" -> MobEffects.DIG_SPEED;
            default -> ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(name.contains(":") ? name : "weird_chronicles:" + name));
        };
    }

    // #06: Intercept copper/silver/gold coin pickups and deposit into WeirdPlayerData
    @SubscribeEvent
    public static void onItemPickup(EntityItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getItem().getItem();
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null || !WeirdChroniclesMod.MOD_ID.equals(key.getNamespace())) return;
        int coinIdx = switch (key.getPath()) {
            case "copper_coin" -> 0;
            case "silver_coin" -> 1;
            case "gold_coin" -> 2;
            default -> -1;
        };
        if (coinIdx < 0) return;

        int count = stack.getCount();
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            int finalAmount = ArtifactEffectRegistry.applyMoneyBonus(data, count);
            data.addMoney(coinIdx, finalAmount);
        });
        event.getItem().discard();
        event.setCanceled(true);
        PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
    }

    // #07: Food/consumable finish use
    @SubscribeEvent
    public static void onItemFinishUse(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(event.getItem().getItem());
        if (key == null) return;
        String itemId = key.toString();

        JsonObject cfg = getRawFoodConfig().get(itemId);
        if (cfg != null) {
            if (cfg.has("health")) {
                double hp = cfg.get("health").getAsDouble();
                if (hp > 0.0) {
                    // Match Bedrock EventManager.py L547 & modUtils.add_health:
                    // float fractional values (0 < hp <= 1.0) heal maxHealth * hp; integer values heal flat HP.
                    boolean isPercentage = (hp <= 1.0 && Math.floor(hp) != hp);
                    float healAmount = isPercentage ? (float) (player.getMaxHealth() * hp) : (float) hp;
                    player.heal(healAmount);
                }
            }
            if (cfg.has("effect") && cfg.get("effect").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : cfg.getAsJsonObject("effect").entrySet()) {
                    MobEffect eff = resolveEffect(e.getKey());
                    if (eff != null && e.getValue().isJsonArray()) {
                        JsonArray arr = e.getValue().getAsJsonArray();
                        int durSec = arr.size() > 0 ? arr.get(0).getAsInt() : 10;
                        int amp = arr.size() > 1 ? arr.get(1).getAsInt() : 0;
                        player.addEffect(new MobEffectInstance(eff, durSec * 20, amp));
                    }
                }
            }
            if (cfg.has("remove_effect") && cfg.get("remove_effect").isJsonArray()) {
                for (JsonElement el : cfg.getAsJsonArray("remove_effect")) {
                    MobEffect eff = resolveEffect(el.getAsString());
                    if (eff != null) player.removeEffect(eff);
                }
            }
            if (cfg.has("attr") && cfg.get("attr").isJsonObject()) {
                int durSec = cfg.has("attr_duration") ? cfg.get("attr_duration").getAsInt() : 30;
                Map<String, Double> tempAttrs = new HashMap<>();
                for (Map.Entry<String, JsonElement> e : cfg.getAsJsonObject("attr").entrySet()) {
                    tempAttrs.put(e.getKey(), e.getValue().getAsDouble());
                }
                long expireTick = player.level().getGameTime() + durSec * 20L;
                player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d ->
                        d.addTempBuff(itemId, tempAttrs, expireTick));
                PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
            }
            if (cfg.has("dimension") && cfg.get("dimension").isJsonObject()) {
                JsonObject dimObj = cfg.getAsJsonObject("dimension");
                String dimName = dimObj.has("name") ? dimObj.get("name").getAsString() : "";
                int point = dimObj.has("point") ? dimObj.get("point").getAsInt() : 200;
                boolean alreadyGlobal = player.getServer() != null
                        && QuestSavedData.get(player.getServer().overworld()).hasUnlockedChapter(dimName);
                player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                    if (alreadyGlobal || data.hasChapter(dimName)) {
                        data.unlockChapter(dimName);
                        if (player.getServer() != null) {
                            QuestSavedData.get(player.getServer().overworld()).unlockChapter(dimName);
                        }
                        data.addRankValue(0, point);
                        ArtifactEffectRegistry.onAddRanks(player, data, point);
                        player.sendSystemMessage(Component.literal("§a已拥有 §f" + dimName + " §a篇章，转化为 §e" + point + " §a见闻值。"));
                    } else {
                        data.unlockChapter(dimName);
                        if (player.getServer() != null) {
                            QuestSavedData.get(player.getServer().overworld()).unlockChapter(dimName);
                            for (ServerPlayer online : player.getServer().getPlayerList().getPlayers()) {
                                online.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                                        .ifPresent(od -> od.unlockChapter(dimName));
                                if (online != player) {
                                    PlayerAttributeService.recalculateAndSync(online, online.level().getGameTime());
                                }
                            }
                            player.getServer().getPlayerList().broadcastSystemMessage(
                                    Component.literal("§a解锁了 §f" + dimName + " §a位面. §7<"), false);
                        }
                    }
                });
                PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
            }
            if (cfg.has("message")) {
                player.sendSystemMessage(Component.literal(cfg.get("message").getAsString()));
            }
        }

        // Dumpling fallback if attr not in food_config.json
        if ("weird_chronicles:dumpling".equals(itemId)) {
            Map<String, Double> attrs = Map.of("regain", 1.0, "crit", 5.0);
            long expireTick = player.level().getGameTime() + 30L * 20L;
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> d.addTempBuff(itemId, attrs, expireTick));
            PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
        }

        // Seal Demon Scroll: unified full tower reset (batch invalidation, barrier & mob cleanup, TP)
        if ("weird_chronicles:seal_demon_scroll".equals(itemId) && player.getServer() != null) {
            DemonSealTowerService.resetTower(player.getServer(), player);
        }

        // Lucky money (压岁钱): 1..66 copper, 1 -> 666
        if ("weird_chronicles:lucky_money".equals(itemId)) {
            int rand = 1 + player.getRandom().nextInt(66);
            int reward = rand == 1 ? 666 : rand;
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> d.addMoney(0, reward));
            PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
        }

        // Jingyang Ridge liquor: must be within 8 blocks of jushi boulder landmark to summon red_tiger
        if ("weird_chronicles:liquor".equals(itemId) && player.level() instanceof ServerLevel sl) {
            if (ModDimensions.JINGYANG_RIDGE.equals(sl.dimension())) {
                BlockPos jushiPos = DimensionStructureService.locateStructure(sl, "jingyang_ridge", "jushi");
                if (jushiPos != null) {
                    // Bedrock EventManager.py L615 checks center (+8, +8) of jushi structure within 8 blocks
                    BlockPos center = jushiPos.offset(8, 0, 8);
                    double dist = Math.sqrt(player.blockPosition().distSqr(center));
                    if (dist <= 8.0) {
                        EntityType<?> tigerType = ModEntities.getById("red_tiger");
                        if (tigerType != null) {
                            Entity tiger = tigerType.create(sl);
                            if (tiger != null) {
                                double sx = player.getX() + sl.random.nextInt(33) - 16;
                                double sz = player.getZ() + sl.random.nextInt(33) - 16;
                                tiger.moveTo(sx, player.getY(), sz, 0, 0);
                                sl.addFreshEntity(tiger);
                                WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_fire", sx, player.getY() + 1.0, sz, 24, 1.2);
                                player.sendSystemMessage(Component.literal("§c酒气引动妖风，赤虎现身!"));
                            }
                        }
                    } else {
                        player.sendSystemMessage(Component.literal(
                                "§c啥也没有发生.尝试到巨石坐标[§6" + center.getX() + " " + center.getY() + " " + center.getZ() + "§c]周围试试?"));
                    }
                } else {
                    player.sendSystemMessage(Component.literal("§c啥也没有发生."));
                }
            }
        }
    }

    // #19: Tier-0 vanilla XP -> rankExp conversion (capped at 100 per grant + synced)
    @SubscribeEvent
    public static void onPlayerXp(PlayerXpEvent.XpChange event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0) return;
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            if (data.getRankTier() == 0) {
                int gain = Math.min(100, Math.max(1, (int) (event.getAmount() * 0.1f)));
                data.addRankValue(0, gain);
                ArtifactEffectRegistry.onAddRanks(player, data, gain);
                PlayerAttributeService.recalculateAndSync(player, player.level().getGameTime());
            }
        });
    }

    /**
     * Port of Bedrock EventManager.py L1199:
     * Triggers on genuine FireworkRocketEntity spawn (covers right-click block, right-click air/elytra,
     * and dispensers; excludes canceled clicks, decorative firecracker blocks, chunk reloads, and demon_seal)
     * with 5% chance to summon nianshow at (x +- 32, y + 8, z +- 32).
     */
    @SubscribeEvent
    public static void onFireworkSpawn(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk()) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof FireworkRocketEntity rocket)) return;
        if (ModDimensions.DEMON_SEAL.equals(sl.dimension())) return;

        if (sl.random.nextInt(100) < 5) {
            EntityType<?> nianType = ModEntities.getById("nianshow");
            if (nianType == null) return;
            Entity nian = nianType.create(sl);
            if (nian == null) return;

            double sx = rocket.getX() + (sl.random.nextDouble() * 64.0 - 32.0);
            double sy = rocket.getY() + 8.0;
            double sz = rocket.getZ() + (sl.random.nextDouble() * 64.0 - 32.0);
            nian.moveTo(sx, sy, sz, 0.0f, 0.0f);
            if (sl.addFreshEntity(nian)) {
                WeirdParticleEffects.spawn(sl, "weird_chronicles:firecracker_large_projectile", sx, sy, sz, 28, 1.4);
                AABB notifyBox = AABB.ofSize(rocket.position(), 64.0, 48.0, 64.0);
                for (ServerPlayer sp : sl.getEntitiesOfClass(ServerPlayer.class, notifyBox)) {
                    sp.sendSystemMessage(Component.literal("§c烟花爆竹声惊动了年兽!"));
                }
            }
        }
    }

    // Entity kill rank-exp grants + #19 player death rankExp deduction
    @SubscribeEvent
    public static void onEntityKill(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer deadPlayer && !deadPlayer.level().isClientSide) {
            deadPlayer.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                int pct = 30 + deadPlayer.getRandom().nextInt(31); // Original 30%~60%
                int loss = (int) Math.floor(data.getRankExp() * (pct / 100.0));
                if (loss > 0) {
                    data.addRankValue(0, -loss);
                    deadPlayer.sendSystemMessage(Component.literal("§c身陨道消，损失了 " + loss + " 点见闻值。"));
                    PlayerAttributeService.recalculateAndSync(deadPlayer, deadPlayer.level().getGameTime());
                }
            });
            return;
        }
        if (event.getEntity().level().isClientSide) return;

        // R11 (R10-HAL-01): Separate hostile death transforms (!isTowerMob) from wild soul-beast spawns
        // (allowed for non-Floor-10 tower bosses such as Floor 11/12 chain_iron_man & chain_iron_beast)
        boolean isTowerMob = event.getEntity().getPersistentData().getBoolean(DemonSealTowerService.TAG_TOWER_CHALLENGE);
        int towerFloor = event.getEntity().getPersistentData().getInt(DemonSealTowerService.TAG_TOWER_FLOOR);
        boolean isPlayerSummon = (event.getEntity() instanceof WeirdMonsterEntity wm && wm.getOwnerUUID() != null)
                || (event.getEntity() instanceof WeirdPetEntity wp && wp.getOwnerUUID() != null);
        if (!isPlayerSummon && event.getEntity().level() instanceof ServerLevel sl) {
            ResourceLocation deadKey = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
            if (deadKey != null && WeirdChroniclesMod.MOD_ID.equals(deadKey.getNamespace())) {
                String dp = deadKey.getPath();
                boolean allowWildPet = canAttemptWildSoulBeastSpawn(isTowerMob, towerFloor, false);
                boolean spawnedTransform = false;
                boolean handledPetRoll = false;
                if (!isTowerMob) {
                    if ("secret_woman".equals(dp)) {
                        spawnTransformEntity(sl, event.getEntity(), "island_master", false);
                        spawnedTransform = true;
                    } else if ("red_tiger".equals(dp)) {
                        // Original red_tiger.json bying_1 weights: 90 none : 10 red_tiger_pet : 10 a_song
                        handledPetRoll = true;
                        int r = sl.random.nextInt(110);
                        if (r < 10) {
                            spawnTransformEntity(sl, event.getEntity(), "a_song", false);
                            spawnedTransform = true;
                        } else if (r < 20 && allowWildPet) {
                            spawnWildSoulBeast(sl, event.getEntity(), "red_tiger_pet");
                        }
                    } else if ("zombie_qing".equals(dp)) {
                        // Original zombie_qing.json weights: 95 none : 50 zombie_worm : 5 zombie_qing_pet
                        handledPetRoll = true;
                        int r = sl.random.nextInt(150);
                        if (r < 50) {
                            spawnTransformEntity(sl, event.getEntity(), "zombie_worm", false);
                            spawnedTransform = true;
                        } else if (r < 55 && allowWildPet) {
                            spawnWildSoulBeast(sl, event.getEntity(), "zombie_qing_pet");
                        }
                    } else if ("stele_spirit".equals(dp) && !event.getEntity().getPersistentData().getBoolean("wc_revived")) {
                        spawnTransformEntity(sl, event.getEntity(), "stele_spirit", true);
                        spawnedTransform = true;
                    }
                }

                if (allowWildPet && !handledPetRoll && !spawnedTransform && !dp.endsWith("_pet")) {
                    String petSpecies = resolveWildPetSpecies(dp);
                    if (petSpecies != null && ModEntities.getById(petSpecies) != null && sl.random.nextInt(100) < 15) {
                        spawnWildSoulBeast(sl, event.getEntity(), petSpecies);
                    }
                }
            }
        }

        ServerPlayer killer = resolveKillerPlayer(event.getSource().getEntity(), event.getEntity().getServer());
        if (killer == null) return;

        int expGain = EntityRankService.getExpPoint(event.getEntity());
        if (expGain > 0) {
            killer.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                data.addRankValue(0, expGain);
                ArtifactEffectRegistry.onAddRanks(killer, data, expGain);
            });
            killer.sendSystemMessage(Component.literal("§a获得 §f" + expGain + "§a 点见闻值! §7<"));
            PlayerAttributeService.recalculateAndSync(killer, killer.level().getGameTime());
        }
    }

    public static final int[] SOUL_BEAST_TIER_WEIGHTS = {500, 300, 140, 50, 9, 1};
    public static final String[] SOUL_BEAST_TIER_LABELS = {
            "§f百年", "§a千年", "§b万年", "§d十万年", "§6百万年", "§c千万年"
    };

    public static boolean canAttemptWildSoulBeastSpawn(boolean isTowerMob, int towerFloor, boolean isPlayerSummon) {
        if (isPlayerSummon) return false;
        return !(isTowerMob && towerFloor == 10);
    }

    public static String resolveWildPetSpecies(String deadPath) {
        if (deadPath == null || deadPath.isEmpty() || deadPath.endsWith("_pet")) return null;
        return switch (deadPath) {
            case "chain_iron_man", "chain_iron_beast" -> "chain_iron_beast_pet";
            case "zhongkui", "zhongkui_s" -> "zhongkui_pet";
            default -> deadPath + "_pet";
        };
    }

    public static int rollSoulBeastTierIndex(int roll0To999) {
        int r = Math.floorMod(roll0To999, 1000);
        int acc = 0;
        for (int i = 0; i < SOUL_BEAST_TIER_WEIGHTS.length; i++) {
            acc += SOUL_BEAST_TIER_WEIGHTS[i];
            if (r < acc) return i + 1; // 1..6 -> nian1..nian6
        }
        return 1;
    }

    private static void spawnTransformEntity(ServerLevel sl, Entity source, String targetPath, boolean markRevived) {
        EntityType<?> nextType = ModEntities.getById(targetPath);
        if (nextType == null) return;
        Entity spawned = nextType.create(sl);
        if (spawned == null) return;
        if (markRevived) {
            spawned.getPersistentData().putBoolean("wc_revived", true);
        }
        spawned.moveTo(source.getX(), source.getY(), source.getZ(), source.getYRot(), 0.0f);
        sl.addFreshEntity(spawned);
    }

    private static void spawnWildSoulBeast(ServerLevel sl, Entity source, String petSpecies) {
        EntityType<?> petType = ModEntities.getById(petSpecies);
        if (petType == null) return;
        Entity petEnt = petType.create(sl);
        if (!(petEnt instanceof WeirdPetEntity wildPet)) return;
        wildPet.moveTo(source.getX(), source.getY() + 0.5, source.getZ(), sl.random.nextFloat() * 360.0f, 0.0f);
        int tierIdx = rollSoulBeastTierIndex(sl.random.nextInt(1000)); // 1..6 using {500,300,140,50,9,1}
        int tierHp = tierIdx * 10; // 10..60 HP -> nian1..nian6
        var maxHpAttr = wildPet.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (maxHpAttr != null) {
            maxHpAttr.setBaseValue(tierHp);
            wildPet.setHealth(tierHp);
        }
        boolean mutated = source.getPersistentData().getBoolean("wc_mutation") || sl.random.nextInt(100) < 2;
        if (mutated) {
            wildPet.getPersistentData().putBoolean("wc_mutation", true);
            if (wildPet.getAnimProfile().hasVariantTexture()) {
                wildPet.setVariant(1);
            }
        }
        String tierLabel = SOUL_BEAST_TIER_LABELS[Math.max(0, Math.min(5, tierIdx - 1))];
        MutableComponent customName = Component.literal(tierLabel + " §7· §f").append(wildPet.getType().getDescription());
        if (mutated) {
            customName.append(Component.literal(" §e★变异"));
        }
        wildPet.setCustomName(customName);
        wildPet.setCustomNameVisible(true);
        if (sl.addFreshEntity(wildPet)) {
            WeirdParticleEffects.spawn(sl, "weird_chronicles:soul_talisman", wildPet.getX(), wildPet.getY() + 0.8, wildPet.getZ(), 16 + tierIdx * 3, 0.6);
        }
    }

    public static ServerPlayer resolveKillerPlayer(Entity sourceEntity, MinecraftServer server) {
        if (sourceEntity instanceof ServerPlayer sp) return sp;
        if (server == null) return null;
        if (sourceEntity instanceof WeirdPetEntity pet && pet.getOwnerUUID() != null) {
            return server.getPlayerList().getPlayer(pet.getOwnerUUID());
        }
        if (sourceEntity instanceof WeirdMonsterEntity mob && mob.getOwnerUUID() != null) {
            return server.getPlayerList().getPlayer(mob.getOwnerUUID());
        }
        return null;
    }

    @SubscribeEvent
    public static void onDismountBench(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() != null && !event.getEntityBeingMounted().level().isClientSide) {
            ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntityBeingMounted().getType());
            if (key != null && "weird_chronicles:common_bench".equals(key.toString())) {
                event.getEntityBeingMounted().discard();
            }
        }
    }
}
