package com.weirdchronicles.dimension;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Places the one-time Overworld Ruined Temple (pomiao_0..3) near spawn (for main7)
 * with per-shard placement tracking & placeInWorld boolean verification.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class OverworldFeatureService {
    private OverworldFeatureService() {}

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel sl)) return;
        if (!Level.OVERWORLD.equals(sl.dimension())) return;
        ensureRuinedTemple(sl);
    }

    public static BlockPos getRuinedTemplePos(ServerLevel sl) {
        OverworldGenState state = sl.getDataStorage().computeIfAbsent(
                OverworldGenState::load,
                OverworldGenState::new,
                "weird_chronicles_overworld_gen"
        );
        return state.getTemplePos();
    }

    private static void ensureRuinedTemple(ServerLevel sl) {
        OverworldGenState state = sl.getDataStorage().computeIfAbsent(
                OverworldGenState::load,
                OverworldGenState::new,
                "weird_chronicles_overworld_gen"
        );
        if (state.isTemplePlaced()) return;

        BlockPos origin = state.getTemplePos();
        int bx;
        int y;
        int bz;
        if (origin != null) {
            bx = origin.getX();
            y = origin.getY();
            bz = origin.getZ();
        } else {
            BlockPos spawn = sl.getSharedSpawnPos();
            bx = ((spawn.getX() + 64) >> 4) << 4;
            bz = ((spawn.getZ() + 64) >> 4) << 4;
            for (int dx = 0; dx <= 32; dx += 16) {
                for (int dz = 0; dz <= 32; dz += 16) {
                    sl.getChunk((bx + dx) >> 4, (bz + dz) >> 4);
                }
            }
            y = Math.max(63, sl.getHeight(Heightmap.Types.WORLD_SURFACE, bx + 16, bz + 16) - 1);
            state.setTemplePos(new BlockPos(bx, y, bz));
        }

        boolean allOk = true;
        allOk &= placeStructOnce(sl, state, "pomiao_0", new BlockPos(bx, y, bz));
        allOk &= placeStructOnce(sl, state, "pomiao_1", new BlockPos(bx + 16, y, bz));
        allOk &= placeStructOnce(sl, state, "pomiao_2", new BlockPos(bx, y, bz + 16));
        allOk &= placeStructOnce(sl, state, "pomiao_3", new BlockPos(bx + 16, y, bz + 16));

        if (!allOk) {
            WeirdChroniclesMod.LOGGER.warn("Ruined Temple (pomiao_0..3) partially placed; only missing shards will retry on next login.");
            return;
        }

        // pomiao_3.nbt already embeds weird_chronicles:beggar; only fallback-spawn if missing
        EntityType<?> beggarType = ModEntities.getById("beggar");
        if (beggarType != null) {
            AABB templeBox = new AABB(bx - 2, y - 2, bz - 2, bx + 34, y + 24, bz + 34);
            List<Entity> existingBeggars = sl.getEntities((Entity) null, templeBox, e -> e.getType() == beggarType);
            if (existingBeggars.isEmpty()) {
                Entity beggar = beggarType.create(sl);
                if (beggar != null) {
                    beggar.moveTo(bx + 16.5, y + 2.0, bz + 19.5, 0, 0);
                    sl.addFreshEntity(beggar);
                }
            }
        }

        state.markTemplePlaced(new BlockPos(bx, y, bz));
    }

    private static boolean placeStructOnce(ServerLevel sl, OverworldGenState state, String name, BlockPos pos) {
        if (state.isShardPlaced(name)) return true;
        Optional<StructureTemplate> tpl = sl.getStructureManager().get(new ResourceLocation(WeirdChroniclesMod.MOD_ID, name));
        if (tpl.isPresent()) {
            StructurePlaceSettings settings = new StructurePlaceSettings().setMirror(Mirror.NONE).setRotation(Rotation.NONE).setIgnoreEntities(false);
            boolean placed = tpl.get().placeInWorld(sl, pos, pos, settings, sl.random, 2);
            if (placed) {
                state.markShardPlaced(name);
                return true;
            }
            WeirdChroniclesMod.LOGGER.warn("Overworld structure placeInWorld returned false: weird_chronicles:{}", name);
            return false;
        }
        WeirdChroniclesMod.LOGGER.warn("Missing Overworld structure template: weird_chronicles:{}", name);
        return false;
    }

    public static class OverworldGenState extends SavedData {
        private boolean templePlaced = false;
        private BlockPos templePos = null;
        private final Set<String> placedShards = new LinkedHashSet<>();

        public boolean isTemplePlaced() { return templePlaced; }
        public BlockPos getTemplePos() { return templePos; }
        public boolean isShardPlaced(String s) { return placedShards.contains(s); }

        public void setTemplePos(BlockPos pos) {
            this.templePos = pos != null ? pos.immutable() : null;
            this.setDirty();
        }

        public void markShardPlaced(String s) {
            if (s != null && placedShards.add(s)) this.setDirty();
        }

        public void markTemplePlaced(BlockPos pos) {
            this.templePlaced = true;
            this.templePos = pos != null ? pos.immutable() : null;
            this.setDirty();
        }

        public static OverworldGenState load(CompoundTag tag) {
            OverworldGenState s = new OverworldGenState();
            s.templePlaced = tag.getBoolean("TemplePlaced");
            if (tag.contains("TemplePos")) {
                s.templePos = BlockPos.of(tag.getLong("TemplePos"));
            }
            ListTag shards = tag.getList("PlacedShards", Tag.TAG_STRING);
            for (int i = 0; i < shards.size(); i++) s.placedShards.add(shards.getString(i));
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("TemplePlaced", templePlaced);
            if (templePos != null) {
                tag.putLong("TemplePos", templePos.asLong());
            }
            ListTag shards = new ListTag();
            for (String sh : placedShards) shards.add(StringTag.valueOf(sh));
            tag.put("PlacedShards", shards);
            return tag;
        }
    }
}
