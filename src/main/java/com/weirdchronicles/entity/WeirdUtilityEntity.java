package com.weirdchronicles.entity;

import com.weirdchronicles.dimension.DemonSealTowerData;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Stationary, non-hostile functional entity for teleport_stone, scarecrow, common_bench.
 */
public class WeirdUtilityEntity extends WeirdGeoEntity {
    public WeirdUtilityEntity(EntityType<? extends PathfinderMob> type, Level level,
                              String geo, String tex, String anim, String idleAnim, String walkAnim) {
        super(type, level, geo, tex, anim, idleAnim, walkAnim);
    }

    @Override
    protected void registerGoals() {
        // Stationary utility entity: no movement or attack goals
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key != null && "scarecrow".equals(key.getPath())) {
            // Scarecrow accepts damage hits as a training dummy without dying
            return super.hurt(source, Math.min(amount, 0.0f));
        }
        if (key != null && "teleport_stone".equals(key.getPath())) {
            if (!this.level().isClientSide && source.getEntity() instanceof ServerPlayer sp && sp.getServer() != null) {
                int cleared = DemonSealTowerData.get(sp.getServer().overworld()).getClearedFloor();
                ModNetwork.sendToPlayer(OpenGuiPacket.towerScreen(cleared), sp);
            }
            return false;
        }
        return false;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        if (key != null && "teleport_stone".equals(key.getPath())) {
            if (!this.level().isClientSide && player instanceof ServerPlayer sp && sp.getServer() != null) {
                int cleared = DemonSealTowerData.get(sp.getServer().overworld()).getClearedFloor();
                ModNetwork.sendToPlayer(OpenGuiPacket.towerScreen(cleared), sp);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }
}
