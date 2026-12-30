package com.weirdchronicles.combat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.dimension.DimensionStructureService;
import com.weirdchronicles.dimension.OverworldFeatureService;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.entity.WeirdProjectileEntity;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import com.weirdchronicles.quest.QuestSavedData;
import com.weirdchronicles.quest.QuestService;
import com.weirdchronicles.registry.ModEntities;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Clean port of EventManager.player_use & player_release:
 * - All 17 talisman/projectile active items (projectile_config.json) with custom particles
 *   (R4: projectile talismans only consume the item AFTER addFreshEntity succeeds)
 * - Disaster Fox Sword 3s CD piercing wave
 * - Gossip Compass 10s CD full landmark probe (Overworld Ruined Temple + all dimension landmarks)
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class ActiveItemAndProjectileService {
    private ActiveItemAndProjectileService() {}

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getItemStack();
        String itemId = PlayerAttributeService.itemId(stack);
        if (itemId == null) return;

        // 1. WeirdChronicles Book -> trigger main0 quest tag "0" first without clobbering dialogue;
        //    otherwise open WeirdChroniclesInfoScreen via S2C packet.
        if ("weird_chronicles:weird_chronicles".equals(itemId)) {
            boolean main0Active = player.getServer() != null
                    && QuestSavedData.get(player.getServer().overworld()).getActiveQuests().contains("main0");
            QuestService.triggerTag(player, "0");
            if (!main0Active) {
                ModNetwork.sendToPlayer(OpenGuiPacket.infoScreen(), player);
            }
            return;
        }

        // 2. All 17 projectile_config talismans
        JsonObject projRoot = ConfigManager.PROJECTILES.get(itemId);
        if (projRoot != null) {
            if (projRoot.has("projectile") && projRoot.get("projectile").isJsonObject()) {
                JsonObject pcfg = projRoot.getAsJsonObject("projectile");
                float dmg = pcfg.has("damage") ? pcfg.get("damage").getAsFloat() : 4.0f;
                if (pcfg.has("type") && "weird_chronicles:talisman_soul_damage".equals(pcfg.get("type").getAsString())) {
                    dmg = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                        .map(d -> Math.max(0.0, d.getCachedBonusDamage() / 2.0)).orElse(6.0).floatValue();
                }
                WeirdProjectileEntity proj = new WeirdProjectileEntity(ModEntities.COMMON_PROJECTILE.get(), player.level());
                proj.setOwner(player);
                proj.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
                proj.configure(itemId, dmg);
                proj.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.6f, 0.5f);
                // Consume talisman ONLY after projectile entity successfully enters the world
                if (!player.level().addFreshEntity(proj)) {
                    event.setCancellationResult(InteractionResult.FAIL);
                    event.setCanceled(true);
                    return;
                }
            }
            if (!player.isCreative()) {
                stack.shrink(1);
            }
            if (projRoot.has("remove_effect") && projRoot.get("remove_effect").isJsonArray()) {
                List<MobEffect> toRemove = new ArrayList<>();
                for (MobEffectInstance inst : player.getActiveEffects()) {
                    if (inst.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                        toRemove.add(inst.getEffect());
                    }
                }
                for (MobEffect me : toRemove) {
                    player.removeEffect(me);
                }
            }
            if (projRoot.has("effect") && projRoot.get("effect").isJsonObject()) {
                for (Map.Entry<String, JsonElement> e : projRoot.getAsJsonObject("effect").entrySet()) {
                    MobEffect me = ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(e.getKey()));
                    if (me != null && e.getValue().isJsonArray()) {
                        JsonArray ea = e.getValue().getAsJsonArray();
                        int dur = ea.size() > 0 ? ea.get(0).getAsInt() : 5;
                        int amp = ea.size() > 1 ? ea.get(1).getAsInt() : 0;
                        player.addEffect(new MobEffectInstance(me, dur * 20, amp));
                    }
                }
            }
            if (projRoot.has("particle") && player.level() instanceof ServerLevel sl) {
                WeirdParticleEffects.spawn(sl, projRoot.get("particle").getAsString(),
                        player.getX(), player.getY() + 1.0, player.getZ(), 18, 0.6);
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // 3. Disaster Fox Sword: 3s CD 10-step piercing wave
        if ("weird_chronicles:disaster_fox_sword".equals(itemId)) {
            if (CombatCooldowns.isCooling(player.getUUID(), itemId)) return;
            CombatCooldowns.setCooldownSeconds(player.getUUID(), itemId, 3);
            if (player.level() instanceof ServerLevel sl) {
                float dmg = player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                    .map(d -> Math.max(8.0, d.getCachedBonusDamage())).orElse(8.0).floatValue();
                Vec3 start = player.position().add(0, 1.0, 0);
                Vec3 dir = player.getLookAngle().multiply(1, 0, 1).normalize();
                for (int step = 1; step <= 10; step++) {
                    final Vec3 pt = start.add(dir.scale(step));
                    CombatCooldowns.schedule(step * 2, () -> {
                        WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_fire", pt.x, pt.y, pt.z, 8, 0.35);
                        sl.sendParticles(ParticleTypes.FLAME, pt.x, pt.y, pt.z, 5, 0.2, 0.2, 0.2, 0.02);
                        AABB box = AABB.ofSize(pt, 2.2, 2.2, 2.2);
                        for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
                            mob.hurt(player.damageSources().playerAttack(player), dmg);
                        }
                    });
                }
            }
            return;
        }

        // 4. Gossip Compass (10s CD)
        if ("weird_chronicles:gossip_compass".equals(itemId)) {
            if (CombatCooldowns.isCooling(player.getUUID(), itemId)) {
                player.sendSystemMessage(Component.literal("§c[八卦罗盘] 罗盘冷却中，请稍候再试。"));
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
                return;
            }
            CombatCooldowns.setCooldownSeconds(player.getUUID(), itemId, 10);
            if (player.level() instanceof ServerLevel sl) {
                if (Level.OVERWORLD.equals(sl.dimension())) {
                    BlockPos temple = OverworldFeatureService.getRuinedTemplePos(sl);
                    if (temple != null) {
                        player.sendSystemMessage(Component.literal(
                                "§6[八卦罗盘] §a破庙 (商店)§r: (" + temple.getX() + ", " + temple.getY() + ", " + temple.getZ() + ")"));
                    } else {
                        player.sendSystemMessage(Component.literal("§c[八卦罗盘] 罗盘并未指向任何地方。"));
                    }
                } else {
                    String dimPath = sl.dimension().location().getPath();
                    Map<String, BlockPos> all = DimensionStructureService.locateAllLandmarks(sl, dimPath);
                    if (!all.isEmpty()) {
                        player.sendSystemMessage(Component.literal("§6[八卦罗盘] §e当前位面地标坐标:"));
                        for (Map.Entry<String, BlockPos> e : all.entrySet()) {
                            BlockPos p = e.getValue();
                            player.sendSystemMessage(Component.literal("  §f" + e.getKey() + "§7: (" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ")"));
                        }
                    } else {
                        BlockPos targetPos = DimensionStructureService.locateLandmark(sl, dimPath);
                        if (targetPos != null) {
                            player.sendSystemMessage(Component.literal(
                                    "§6[八卦罗盘] §e目标结构坐标: §f(" + targetPos.getX() + ", " + targetPos.getY() + ", " + targetPos.getZ() + ")"));
                        } else {
                            player.sendSystemMessage(Component.literal("§c[八卦罗盘] 当前位面没有可探测的地点."));
                        }
                    }
                }
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        // Custom bows are handled natively by WeirdBowItem.releaseUsing (#04).
    }
}
