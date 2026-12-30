package com.weirdchronicles.block;

import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 法宝增幅台：严格校验手持法宝与鉴定状态后再通过 OpenGuiPacket 打开 WeirdIncreaseScreen，
 * 并在客户端播放常驻增幅台粒子特效。
 */
public class IncreaseTableBlock extends WeirdGeoBlock {
    public IncreaseTableBlock(Properties properties, VoxelShape clip, VoxelShape collision) {
        super(properties, true, clip, collision);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            ItemStack held = sp.getMainHandItem();
            String id = PlayerAttributeService.itemId(held);
            if (held.isEmpty() || id == null || !ConfigManager.ARTIFACTS.containsKey(id)) {
                sp.sendSystemMessage(Component.literal("§c请手持已鉴定的法宝再使用增幅台。"));
                return InteractionResult.CONSUME;
            }
            ConfigManager.ArtifactDef def = ConfigManager.ARTIFACTS.get(id);
            if (def.unableIncrease()) {
                sp.sendSystemMessage(Component.literal("§c此法宝无法进行强化。"));
                return InteractionResult.CONSUME;
            }
            CompoundTag tag = held.getTag();
            if (!def.stableGrade() && !def.soulTalisman() && (tag == null || !tag.contains("wc_modulus"))) {
                sp.sendSystemMessage(Component.literal("§c未鉴定的法宝严禁强化，请先完成鉴定！"));
                return InteractionResult.CONSUME;
            }
            ModNetwork.sendToPlayer(OpenGuiPacket.increaseScreen(), sp);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            double px = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.7;
            double py = pos.getY() + 1.05 + random.nextDouble() * 0.35;
            double pz = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.7;
            level.addParticle(ParticleTypes.ENCHANT, px, py, pz, 0.0, 0.04, 0.0);
        }
        if (random.nextInt(8) == 0) {
            level.addParticle(ParticleTypes.END_ROD,
                    pos.getX() + 0.5, pos.getY() + 1.25, pos.getZ() + 0.5,
                    (random.nextDouble() - 0.5) * 0.02, 0.02, (random.nextDouble() - 0.5) * 0.02);
        }
    }
}
