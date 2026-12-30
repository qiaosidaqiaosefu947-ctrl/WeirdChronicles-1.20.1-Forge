package com.weirdchronicles.entity;

import com.google.gson.JsonObject;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import com.weirdchronicles.quest.QuestSavedData;
import com.weirdchronicles.quest.QuestService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * NPC entity supporting:
 * - Beggar (main7 quest talk)
 * - Mengpo invulnerability & 3-stage per-player delivery (rebirth_water -> rebirth_flower -> rebirth_stone -> chapter_dim9)
 *   with pre-check ensuring missing reward item never consumes material or resets stage
 * - Taoist Lin dark_soul_crystal weighted exchange (50/25/15/9/1%) with 2s cooldown, pre-check before shrink,
 *   and full virtual HP heal matching Bedrock entities/taoist_lin.json jiaxue (instant_health amp=50)
 * - Store GUI & dialogue fallback
 */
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
    public boolean hurt(DamageSource source, float amount) {
        // Mengpo is invulnerable in Bedrock entities/mengpo.json (damage_sensor: deals_damage=false)
        if ("mengpo".equals(getEntityIdPath()) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key != null && !this.level().isClientSide && player instanceof ServerPlayer sp) {
            String id = key.toString();

            // 1. Mengpo 3-stage rebirth delivery (entities/mengpo.json: transaction_0/1/2)
            if ("weird_chronicles:mengpo".equals(id)) {
                if (handleMengpoInteract(sp)) {
                    return InteractionResult.sidedSuccess(false);
                }
            }

            // 2. Taoist Lin dark_soul_crystal weighted exchange (entities/taoist_lin.json)
            if ("weird_chronicles:taoist_lin".equals(id)) {
                if (handleTaoistLinInteract(sp)) {
                    return InteractionResult.sidedSuccess(false);
                }
            }

            // 3. Beggar main7 quest tag
            boolean triggeredQuestTalk = false;
            if ("weird_chronicles:beggar".equals(id)) {
                boolean wasMain7Active = sp.getServer() != null
                        && QuestSavedData.get(sp.getServer().overworld()).getActiveQuests().contains("main7");
                QuestService.triggerTag(sp, "7");
                boolean isMain7Finished = sp.getServer() != null
                        && QuestSavedData.get(sp.getServer().overworld()).getFinishedQuests().contains("main7");
                triggeredQuestTalk = wasMain7Active && isMain7Finished;
            }
            if (triggeredQuestTalk) {
                return InteractionResult.sidedSuccess(false);
            }

            JsonObject entityCfg = ConfigManager.ENTITY_CONFIG.get(id);
            boolean hasStore = entityCfg != null && entityCfg.has("store") && entityCfg.get("store").isJsonObject();
            if (hasStore && !player.isShiftKeyDown()) {
                ModNetwork.sendToPlayer(OpenGuiPacket.storeScreen(id), sp);
            } else {
                String speaker = this.getDisplayName().getString();
                List<String> lines = switch (key.getPath()) {
                    case "beggar" -> List.of("施主，看你印堂隐有灵光，这破庙虽陋，却也藏着几分机缘。", "去吧，按怪异录指引行事，莫要负了这番因果。");
                    case "mengpo" -> List.of("忘川水·魂、彼岸花·魄、三生石·灵，依次交付方可熬制轮回汤。", "饮罢前尘尽忘，方得脱胎换骨。");
                    case "taoist_lin" -> List.of("手持暗魂晶交予老道，可为你置换灵果与镇魂符箓。", "勤修见闻，切莫贸然深入高阶位面。");
                    default -> List.of("世间怪异繁多，少侠行走江湖多加小心。");
                };
                ModNetwork.sendToPlayer(OpenGuiPacket.talkScreen(speaker, lines), sp);
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    private boolean handleMengpoInteract(ServerPlayer sp) {
        ItemStack held = sp.getMainHandItem();
        ResourceLocation heldKey = held.isEmpty() ? null : ForgeRegistries.ITEMS.getKey(held.getItem());
        String heldId = heldKey != null ? heldKey.toString() : "";

        boolean[] handled = new boolean[]{false};
        sp.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            int stage = data.getMengpoStage();
            String requiredId = switch (stage) {
                case 0 -> "weird_chronicles:rebirth_water";
                case 1 -> "weird_chronicles:rebirth_flower";
                default -> "weird_chronicles:rebirth_stone";
            };
            String requiredName = switch (stage) {
                case 0 -> "忘川水·魂";
                case 1 -> "彼岸花·魄";
                default -> "三生石·灵";
            };

            if (!requiredId.equals(heldId)) {
                // If player holds one of the other two rebirth materials out of order, give exact stage hint
                if ("weird_chronicles:rebirth_water".equals(heldId)
                        || "weird_chronicles:rebirth_flower".equals(heldId)
                        || "weird_chronicles:rebirth_stone".equals(heldId)) {
                    sp.sendSystemMessage(Component.literal("§d[孟婆] §e当前第 " + (stage + 1) + "/3 阶段需要交付 §f" + requiredName + "§e。"));
                    handled[0] = true;
                }
                return;
            }

            long now = System.currentTimeMillis();
            if (data.getPersistedCooldown("npc_mengpo") > now) {
                sp.displayClientMessage(Component.literal("§7孟婆正在熬汤，请稍候片刻..."), true);
                handled[0] = true;
                return;
            }

            // Pre-verify stage 3 reward item BEFORE setting cooldown, consuming material, or resetting stage
            String rewardId = "weird_chronicles:chapter_dim9";
            Item rewardItem = null;
            if (stage >= 2) {
                rewardItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation(rewardId));
                if (rewardItem == null || rewardItem == Items.AIR) {
                    sp.sendSystemMessage(Component.literal("§c[孟婆] 轮回汤奖励物品未注册，交付已中止且未消耗材料。"));
                    handled[0] = true;
                    return;
                }
            }

            if (stage >= 2) {
                ItemStack soup = new ItemStack(rewardItem, 1);
                if (!deliverRewardSafely(sp, soup)) {
                    sp.sendSystemMessage(Component.literal("§c[孟婆] 背包已满且掉落受阻，轮回汤未能发放，材料与交付阶段未变更。"));
                    handled[0] = true;
                    return;
                }
            }

            data.setPersistedCooldown("npc_mengpo", now + 1000L);
            if (!sp.isCreative()) {
                held.shrink(1);
            }
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.NEUTRAL, 1.0f, 1.0f);
                WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_soul_suppress", this.getX(), this.getY() + 1.5, this.getZ(), 16, 0.6);
            }

            if (stage == 0) {
                data.setMengpoStage(1);
                sp.sendSystemMessage(Component.literal("§d[孟婆] §a已交付忘川水·魂 (1/3)。接下来请交付 §f彼岸花·魄§a。"));
            } else if (stage == 1) {
                data.setMengpoStage(2);
                sp.sendSystemMessage(Component.literal("§d[孟婆] §a已交付彼岸花·魄 (2/3)。最后请交付 §f三生石·灵§a，即可熬成轮回汤。"));
            } else {
                data.setMengpoStage(0);
                QuestService.addProgress(sp, "pickup", rewardId, 1);
                sp.sendSystemMessage(Component.literal("§d[孟婆] §6三物齐聚，轮回汤已成！§a获得 §f轮回汤§a。"));
            }
            handled[0] = true;
        });
        return handled[0];
    }

    private boolean handleTaoistLinInteract(ServerPlayer sp) {
        ItemStack held = sp.getMainHandItem();
        if (held.isEmpty()) return false;
        ResourceLocation heldKey = ForgeRegistries.ITEMS.getKey(held.getItem());
        if (heldKey == null || !"weird_chronicles:dark_soul_crystal".equals(heldKey.toString())) {
            return false;
        }

        sp.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            long now = System.currentTimeMillis();
            if (data.getPersistedCooldown("npc_taoist_lin") > now) {
                sp.displayClientMessage(Component.literal("§7林道长正在施法置换，请稍候 (2秒冷却)..."), true);
                return;
            }

            // Exact weighted pool from loot_tables/weird_chronicles/entities/dark_soul_crystal.json (total weight 100)
            int roll = this.getRandom().nextInt(100);
            String rewardId;
            if (roll < 50) {
                rewardId = "weird_chronicles:wrong_soul_fruit";
            } else if (roll < 75) {
                rewardId = "weird_chronicles:ethereal_fruit";
            } else if (roll < 90) {
                rewardId = "weird_chronicles:talisman_soul_damage";
            } else if (roll < 99) {
                rewardId = "weird_chronicles:talisman_soul_suppress";
            } else {
                rewardId = "weird_chronicles:talisman_soul_annihilate";
            }

            // Pre-verify reward item BEFORE setting cooldown or consuming dark_soul_crystal
            Item rewardItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation(rewardId));
            if (rewardItem == null || rewardItem == Items.AIR) {
                sp.sendSystemMessage(Component.literal("§c[林道长] 置换奖励物品未注册，暗魂晶未消耗。"));
                return;
            }

            ItemStack stack = new ItemStack(rewardItem, 1);
            String itemName = stack.getHoverName().getString();
            if (!deliverRewardSafely(sp, stack)) {
                sp.sendSystemMessage(Component.literal("§c[林道长] 背包已满且掉落受阻，置换已中止，暗魂晶未消耗。"));
                return;
            }

            data.setPersistedCooldown("npc_taoist_lin", now + 2000L);
            if (!sp.isCreative()) {
                held.shrink(1);
            }
            // Bedrock entities/taoist_lin.json: on_interact triggers jiaxue (instant_health amp=50 -> full heal)
            EntityHealthService.healEntity(this, EntityHealthService.getVirtualMaxHealth(this));

            QuestService.addProgress(sp, "pickup", rewardId, 1);
            sp.sendSystemMessage(Component.literal("§e[林道长] §a收下暗魂晶，为你置换出 §f" + itemName + "§a！"));
            if (this.level() instanceof ServerLevel sl) {
                sl.playSound(null, this.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 1.0f, 1.1f);
                WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_soul_damage_projectile", this.getX(), this.getY() + 1.2, this.getZ(), 14, 0.5);
            }
        });
        return true;
    }

    /**
     * Delivers reward into player inventory or as an alive world drop.
     * Returns false if inventory is full AND drop was canceled/rejected so caller never consumes input materials.
     */
    private static boolean deliverRewardSafely(ServerPlayer sp, ItemStack stack) {
        if (sp.getInventory().add(stack)) {
            return true;
        }
        ItemEntity dropped = sp.drop(stack, false);
        return dropped != null && dropped.isAlive();
    }
}
