package com.weirdchronicles.block;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.combat.ArtifactEffectRegistry;
import com.weirdchronicles.service.PlayerAttributeService;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.quest.QuestService;
import com.weirdchronicles.combat.CombatCooldowns;
import com.weirdchronicles.dimension.PendingBossSpawnData;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.registry.ModDimensions;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Complete block gameplay mechanics ported from Bedrock BlockManager.py:
 * - Atomic Six-Color Soul Lantern Array -> summons disaster_fox (祸狐) and converts lanterns to soul_lantern_void
 *   (rolls back on any entity spawn or block replacement failure so lanterns are never lost)
 * - Demon Seal Tower (demon_seal) survival block place & break protection
 * - seal_demon_* tool auto-smelt on block break
 * - Bench right-click sitting via common_bench mount entity
 * - peach_core (3s) & zombie_coffin drought_demon (10s, safe sky height) delayed spawns
 * - soul_sand 10% soul_crystal drop, heroic_* silver bonus, black_iron_* Haste bonus
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class BlockEventHandler {
    private static final Map<String, int[]> SOUL_LANTERN_OFFSETS = new LinkedHashMap<>();

    static {
        // Exact offsets relative to soul_lantern_red (0, 0) from BlockManager.py L51-73
        SOUL_LANTERN_OFFSETS.put("soul_lantern_red", new int[]{0, 0});
        SOUL_LANTERN_OFFSETS.put("soul_lantern_orange", new int[]{-2, -1});
        SOUL_LANTERN_OFFSETS.put("soul_lantern_yellow", new int[]{-3, -4});
        SOUL_LANTERN_OFFSETS.put("soul_lantern_green", new int[]{-3, -7});
        SOUL_LANTERN_OFFSETS.put("soul_lantern_blue", new int[]{-2, -10});
        SOUL_LANTERN_OFFSETS.put("soul_lantern_purple", new int[]{0, -11});
    }

    private BlockEventHandler() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled()) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;

        // 1. Demon Seal Tower survival block placement protection
        if (ModDimensions.DEMON_SEAL.equals(sl.dimension())) {
            if (event.getEntity() instanceof ServerPlayer sp && !sp.isCreative()) {
                event.setCanceled(true);
                sp.displayClientMessage(Component.literal("§c封魔塔内禁止放置方块。"), true);
                return;
            }
        }

        // 2. Atomic Six-Color Soul Lantern Array -> Disaster Fox (祸狐) summoning
        ResourceLocation placedKey = ForgeRegistries.BLOCKS.getKey(event.getPlacedBlock().getBlock());
        if (placedKey == null || !WeirdChroniclesMod.MOD_ID.equals(placedKey.getNamespace())) return;
        int[] placedOffset = SOUL_LANTERN_OFFSETS.get(placedKey.getPath());
        if (placedOffset == null) return;

        BlockPos placedPos = event.getPos();
        BlockPos origin = placedPos.offset(-placedOffset[0], 0, -placedOffset[1]);
        Map<BlockPos, BlockState> originalLanterns = new LinkedHashMap<>();
        for (Map.Entry<String, int[]> entry : SOUL_LANTERN_OFFSETS.entrySet()) {
            BlockPos checkPos = origin.offset(entry.getValue()[0], 0, entry.getValue()[1]);
            BlockState actualState = checkPos.equals(placedPos)
                    ? event.getPlacedBlock()
                    : sl.getBlockState(checkPos);
            ResourceLocation actualKey = ForgeRegistries.BLOCKS.getKey(actualState.getBlock());
            if (actualKey == null
                    || !WeirdChroniclesMod.MOD_ID.equals(actualKey.getNamespace())
                    || !entry.getKey().equals(actualKey.getPath())) {
                return;
            }
            originalLanterns.put(checkPos.immutable(), actualState);
        }

        // Pre-validate void lantern block & disaster_fox entity BEFORE touching any block
        Block voidLantern = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "soul_lantern_void"));
        if (voidLantern == null || voidLantern == Blocks.AIR) return;
        EntityType<?> foxType = ModEntities.getById("disaster_fox");
        if (foxType == null) return;
        Entity fox = foxType.create(sl);
        if (fox == null) return;

        double fx = origin.getX() + 0.5;
        double fy = origin.getY();
        double fz = origin.getZ() - 5.0 + 0.5;
        fox.moveTo(fx, fy, fz, 0.0f, 0.0f);

        // Spawn entity FIRST; if addFreshEntity fails, leave all 6 lanterns completely untouched
        if (!sl.addFreshEntity(fox)) {
            return;
        }

        // Replace all 6 lanterns; if any cell write or readback fails, restore ALL 6 cells from snapshot (including cell N)
        BlockState voidState = voidLantern.defaultBlockState();
        for (Map.Entry<BlockPos, BlockState> entry : originalLanterns.entrySet()) {
            boolean ok = sl.setBlock(entry.getKey(), voidState, 3)
                    && sl.getBlockState(entry.getKey()).is(voidLantern);
            if (!ok) {
                for (Map.Entry<BlockPos, BlockState> rb : originalLanterns.entrySet()) {
                    sl.setBlock(rb.getKey(), rb.getValue(), 3);
                }
                fox.remove(Entity.RemovalReason.DISCARDED);
                return;
            }
        }

        WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_soul_annihilate_projectile", fx, fy + 1.2, fz, 32, 1.4);
        sl.playSound(null, BlockPos.containing(fx, fy, fz), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.2f, 0.9f);
        if (event.getEntity() instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.literal("§c六色魂灯大阵已成，祸狐现世！"));
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;

        // 0. Demon Seal Tower survival block break protection
        if (ModDimensions.DEMON_SEAL.equals(sl.dimension()) && !player.isCreative()) {
            event.setCanceled(true);
            player.displayClientMessage(Component.literal("§c封魔塔内禁止破坏方块。"), true);
            return;
        }

        BlockPos pos = event.getPos();
        ResourceLocation blockKey = ForgeRegistries.BLOCKS.getKey(event.getState().getBlock());
        if (blockKey == null) return;
        String bPath = blockKey.getPath();

        // 1. Peach Core -> 3s (60 ticks) delayed Peach Fairy spawn
        if ("weird_chronicles_peach_core".equals(bPath)) {
            player.sendSystemMessage(Component.literal("§d桃核碎裂，一股妖气正在凝聚（3秒后现身）..."));
            BlockPos spawnPos = pos.immutable();
            WeirdParticleEffects.spawn(sl, "weird_chronicles:peach_fairy_spawn0",
                    spawnPos.getX() + 0.5, spawnPos.getY() + 0.8, spawnPos.getZ() + 0.5, 22, 0.8);
            PendingBossSpawnData.schedulePersistedSpawn(
                    sl, "peach_fairy",
                    spawnPos.getX() + 0.5, spawnPos.getY() + 1.0, spawnPos.getZ() + 0.5,
                    60, "weird_chronicles:peach_fairy_spawn1");
            return;
        }

        // 2. Zombie Coffin [40% zombie_qing, 20% shroud, 10% drought_demon (10s delay, Y+100), 30% 2-5 silver_coin]
        if ("zombie_coffin".equals(bPath) && !player.isCreative()) {
            int roll = sl.random.nextInt(100);
            if (roll < 40) {
                spawnEntityAt(sl, "zombie_qing", pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            } else if (roll < 60) {
                dropItem(sl, pos, "weird_chronicles:shroud", 1);
            } else if (roll < 70) {
                player.sendSystemMessage(Component.literal("§c你的行为触怒了旱魃!!!"));
                int safeY = Math.min(sl.getMaxBuildHeight() - 2, pos.getY() + 100);
                PendingBossSpawnData.schedulePersistedSpawn(
                        sl, "drought_demon",
                        pos.getX() + 0.5, safeY, pos.getZ() + 0.5,
                        200, "");
            } else {
                dropItem(sl, pos, "weird_chronicles:silver_coin", 2 + sl.random.nextInt(4));
            }
            return;
        }

        // 3. Soul Sand -> 10% soul_crystal
        if (!player.isCreative() && event.getState().is(Blocks.SOUL_SAND) && sl.random.nextInt(100) < 10) {
            dropItem(sl, pos, "weird_chronicles:soul_crystal", 1);
        }

        // 4. Tool bonuses: seal_demon_* auto-smelt, heroic_* extra silver coin, black_iron_* Haste
        ItemStack held = player.getMainHandItem();
        ResourceLocation toolKey = ForgeRegistries.ITEMS.getKey(held.getItem());
        if (toolKey != null && WeirdChroniclesMod.MOD_ID.equals(toolKey.getNamespace())) {
            String tPath = toolKey.getPath();
            boolean isDigTool = tPath.endsWith("_pickaxe") || tPath.endsWith("_axe") || tPath.endsWith("_shovel");
            if (!player.isCreative()) {
                ItemStack smelted = ItemStack.EMPTY;
                if ("seal_demon_pickaxe".equals(tPath)) {
                    if (event.getState().is(Blocks.IRON_ORE) || event.getState().is(Blocks.DEEPSLATE_IRON_ORE)) {
                        smelted = new ItemStack(Items.IRON_INGOT, 1);
                    } else if (event.getState().is(Blocks.GOLD_ORE) || event.getState().is(Blocks.DEEPSLATE_GOLD_ORE) || event.getState().is(Blocks.NETHER_GOLD_ORE)) {
                        smelted = new ItemStack(Items.GOLD_INGOT, 1);
                    }
                } else if ("seal_demon_shovel".equals(tPath)) {
                    if (event.getState().is(Blocks.SAND) || event.getState().is(Blocks.RED_SAND)) {
                        smelted = new ItemStack(Items.GLASS, 1);
                    }
                } else if ("seal_demon_axe".equals(tPath)) {
                    if (event.getState().is(BlockTags.LOGS)) {
                        smelted = new ItemStack(Items.CHARCOAL, 2);
                    }
                }
                if (!smelted.isEmpty()) {
                    QuestService.addProgress(player, "break", blockKey.toString(), 1);
                    event.setCanceled(true);
                    sl.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    sl.addFreshEntity(new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, smelted));
                    sl.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.25, 0.25, 0.25, 0.02);
                    held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
                    return;
                }
            }
            if (!player.isCreative() && isDigTool && tPath.startsWith("heroic_") && sl.random.nextInt(100) < 5) {
                int baseCopper = 1 + sl.random.nextInt(20);
                player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(d -> {
                    int gained = ArtifactEffectRegistry.applyMoneyBonus(d, baseCopper);
                    d.addMoney(0, gained);
                    PlayerAttributeService.recalculateAndSync(player, sl.getGameTime());
                });
            } else if (isDigTool && tPath.startsWith("black_iron_") && sl.random.nextInt(100) < 20) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60, 0, false, false));
            }
        }
    }

    @SubscribeEvent
    public static void onBenchInteract(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isShiftKeyDown() || player.isPassenger()) return;

        BlockPos pos = event.getPos();
        ResourceLocation blockKey = ForgeRegistries.BLOCKS.getKey(sl.getBlockState(pos).getBlock());
        if (blockKey == null || !WeirdChroniclesMod.MOD_ID.equals(blockKey.getNamespace())) return;
        String path = blockKey.getPath();
        if (!"weird_chronicles_bamboo_bench".equals(path)
                && !"weird_chronicles_peach_bench".equals(path)
                && !"weird_chronicles_stone_bench".equals(path)) {
            return;
        }

        EntityType<?> benchType = ModEntities.getById("common_bench");
        if (benchType == null) return;
        AABB seatBox = new AABB(pos).inflate(0.2);
        if (!sl.getEntities(benchType, seatBox, Entity::isVehicle).isEmpty()) {
            return;
        }
        Entity seat = benchType.create(sl);
        if (seat != null) {
            double yOff = ConfigManager.BENCH_OFFSETS.getOrDefault(blockKey.toString(), 0.4);
            seat.moveTo(pos.getX() + 0.5, pos.getY() + yOff, pos.getZ() + 0.5, player.getYRot(), 0.0f);
            seat.setInvulnerable(true);
            if (sl.addFreshEntity(seat)) {
                player.startRiding(seat);
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }

    private static void spawnEntityAt(ServerLevel sl, String entityPath, double x, double y, double z) {
        EntityType<?> type = ModEntities.getById(entityPath);
        if (type == null) return;
        Entity e = type.create(sl);
        if (e != null) {
            e.moveTo(x, y, z, 0, 0);
            sl.addFreshEntity(e);
        }
    }

    private static void dropItem(ServerLevel sl, BlockPos pos, String itemId, int count) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
        if (item == null) return;
        sl.addFreshEntity(new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(item, count)));
    }
}
