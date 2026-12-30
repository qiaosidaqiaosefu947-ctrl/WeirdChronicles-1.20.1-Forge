package com.weirdchronicles.block;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.IntUnaryOperator;

/**
 * Ported from BlockManager.py altar_chart (L37-49, L123-163):
 * - boss_altar_gloomy + dark_soul_essence picks ONE boss uniformly at random (random.choice)
 *   from [cow_head_man, horse_head_man, white_minister, black_minister]; wrong_soul_essence summons zhongkui.
 * - Atomic single-target summon: only consumes 1 offering AFTER addFreshEntity succeeds.
 * - Dropped-item ritual uses an independent per-item 60-tick timer bound to the altar BlockPos
 *   (old items dropped into the altar start from 0; stacked items consume 1 per completed 60-tick ritual
 *   and reset the timer for the remaining stack).
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public class BossAltarBlock extends WeirdGeoBlock {
    public static final int RITUAL_TICKS = BossAltarLogic.RITUAL_TICKS;
    private static final String TAG_ALTAR_TICKS = "wc_altar_ticks";
    private static final String TAG_ALTAR_LAST_GAME_TIME = "wc_altar_last_gt";
    private static final String TAG_ALTAR_POS = "wc_altar_pos";

    private final String altarId;

    public BossAltarBlock(String altarId, Properties properties, boolean directional, VoxelShape clip, VoxelShape collision) {
        super(properties, directional, clip, collision);
        this.altarId = altarId;
    }

    /**
     * Delegates to {@link BossAltarLogic#pickBossForAltar(String, String, IntUnaryOperator)}.
     */
    public static @Nullable String pickBossForAltar(String altarId, String itemPath, IntUnaryOperator nextIntBound) {
        return BossAltarLogic.pickBossForAltar(altarId, itemPath, nextIntBound);
    }

    /**
     * Delegates to {@link BossAltarLogic#advanceRitualTicks(int, long, long, long, long)}.
     */
    public static int advanceRitualTicks(int currentTicks, long lastGameTime, long currentGameTime,
                                         long lastAltarPos, long currentAltarPos) {
        return BossAltarLogic.advanceRitualTicks(currentTicks, lastGameTime, currentGameTime, lastAltarPos, currentAltarPos);
    }

    private static boolean summonSingleAtomic(ServerLevel serverLevel, BlockPos pos, double yOffset, String entityPath, boolean randomYaw) {
        EntityType<?> type = ModEntities.getById(entityPath);
        if (type == null) return false;
        Entity entity = type.create(serverLevel);
        if (entity == null) return false;
        float yaw = randomYaw ? serverLevel.random.nextFloat() * 360.0F : 0.0F;
        entity.moveTo(pos.getX() + 0.5, pos.getY() + yOffset, pos.getZ() + 0.5, yaw, 0.0F);
        return serverLevel.addFreshEntity(entity);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (itemKey == null || !WeirdChroniclesMod.MOD_ID.equals(itemKey.getNamespace())) {
            return InteractionResult.PASS;
        }
        if (!BossAltarLogic.hasAltar(altarId)) {
            return InteractionResult.PASS;
        }
        ServerLevel serverLevel = (ServerLevel) level;
        String chosenBoss = BossAltarLogic.pickBossForAltar(altarId, itemKey.getPath(), serverLevel.random::nextInt);
        if (chosenBoss == null) {
            player.displayClientMessage(Component.translatable("block." + WeirdChroniclesMod.MOD_ID + ".boss_altar.wrong_item"), true);
            return InteractionResult.CONSUME;
        }

        if (!summonSingleAtomic(serverLevel, pos, 1.2, chosenBoss, true)) {
            player.displayClientMessage(Component.literal("§c祭坛召唤失败，献祭物品未消耗。"), true);
            return InteractionResult.FAIL;
        }

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.displayClientMessage(Component.translatable("block." + WeirdChroniclesMod.MOD_ID + ".boss_altar.summon", chosenBoss), false);
        return InteractionResult.CONSUME;
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (!level.isClientSide && level instanceof ServerLevel sl && entity instanceof ItemEntity itemEnt) {
            processOfferingItem(sl, pos, this.altarId, itemEnt);
        }
    }

    /**
     * Server-side 3x3x3 scan around players for dropped altar offerings so full-height altars
     * (like boss_altar_gloomy with maxY=1.0) trigger reliably without needing entityInside clipping.
     */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel sl)) return;
        for (net.minecraft.server.level.ServerPlayer sp : sl.players()) {
            AABB scan = sp.getBoundingBox().inflate(16.0);
            for (ItemEntity itemEnt : sl.getEntitiesOfClass(ItemEntity.class, scan, ItemEntity::isAlive)) {
                if (itemEnt.getItem().isEmpty()) continue;
                ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(itemEnt.getItem().getItem());
                if (itemKey == null || !WeirdChroniclesMod.MOD_ID.equals(itemKey.getNamespace())) continue;
                BlockPos center = itemEnt.blockPosition();
                BlockPos foundPos = null;
                String foundAltar = null;
                outer:
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            BlockPos bp = center.offset(dx, dy, dz);
                            if (sl.getBlockState(bp).getBlock() instanceof BossAltarBlock altarBlock
                                    && BossAltarLogic.acceptsOffering(altarBlock.altarId, itemKey.getPath())) {
                                foundPos = bp;
                                foundAltar = altarBlock.altarId;
                                break outer;
                            }
                        }
                    }
                }
                if (foundPos != null && foundAltar != null) {
                    processOfferingItem(sl, foundPos, foundAltar, itemEnt);
                }
            }
        }
    }

    private static void processOfferingItem(ServerLevel sl, BlockPos pos, String altarId, ItemEntity itemEnt) {
        if (!itemEnt.isAlive() || itemEnt.getItem().isEmpty()) return;
        ResourceLocation itemKey = ForgeRegistries.ITEMS.getKey(itemEnt.getItem().getItem());
        if (itemKey == null || !WeirdChroniclesMod.MOD_ID.equals(itemKey.getNamespace())) return;
        if (!BossAltarLogic.acceptsOffering(altarId, itemKey.getPath())) return;

        CompoundTag tag = itemEnt.getPersistentData();
        long now = sl.getGameTime();
        long posKey = pos.asLong();
        int prevTicks = tag.getInt(TAG_ALTAR_TICKS);
        long prevGt = tag.contains(TAG_ALTAR_LAST_GAME_TIME) ? tag.getLong(TAG_ALTAR_LAST_GAME_TIME) : -100L;
        long prevPos = tag.contains(TAG_ALTAR_POS) ? tag.getLong(TAG_ALTAR_POS) : Long.MIN_VALUE;

        if (prevGt == now && prevPos == posKey) return;

        int nextTicks = BossAltarLogic.advanceRitualTicks(prevTicks, prevGt, now, prevPos, posKey);
        tag.putLong(TAG_ALTAR_LAST_GAME_TIME, now);
        tag.putLong(TAG_ALTAR_POS, posKey);

        if (nextTicks % 5 == 0) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 4, 0.35, 0.25, 0.35, 0.02);
        }

        if (nextTicks < RITUAL_TICKS) {
            tag.putInt(TAG_ALTAR_TICKS, nextTicks);
            return;
        }

        String chosenBoss = BossAltarLogic.pickBossForAltar(altarId, itemKey.getPath(), sl.random::nextInt);
        if (chosenBoss == null) return;

        if (!summonSingleAtomic(sl, pos, 1.5, chosenBoss, false)) {
            tag.putInt(TAG_ALTAR_TICKS, 0);
            return;
        }

        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 24, 0.6, 0.6, 0.6, 0.05);
        itemEnt.getItem().shrink(1);
        if (itemEnt.getItem().isEmpty()) {
            itemEnt.discard();
        } else {
            tag.putInt(TAG_ALTAR_TICKS, 0);
        }
    }
}
