package com.weirdchronicles.dimension;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * World-persisted delayed boss spawn queue (Peach Core -> peach_fairy after 60 ticks,
 * Zombie Coffin -> drought_demon after 200 ticks at Y+100).
 * Survives single-player logout / server restart and never leaks across different worlds.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public class PendingBossSpawnData extends SavedData {
    private static final String DATA_NAME = "weird_chronicles_pending_boss_spawns";

    public static final class PendingSpawn {
        public final String dimensionId;
        public final String entityPath;
        public final double x;
        public final double y;
        public final double z;
        public int remainingTicks;
        public final String spawnParticleId;

        public PendingSpawn(String dimensionId, String entityPath, double x, double y, double z,
                            int remainingTicks, String spawnParticleId) {
            this.dimensionId = dimensionId;
            this.entityPath = entityPath;
            this.x = x;
            this.y = y;
            this.z = z;
            this.remainingTicks = Math.max(1, remainingTicks);
            this.spawnParticleId = spawnParticleId == null ? "" : spawnParticleId;
        }
    }

    private final List<PendingSpawn> entries = new ArrayList<>();

    public static PendingBossSpawnData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(
                PendingBossSpawnData::load, PendingBossSpawnData::new, DATA_NAME);
    }

    public static void schedulePersistedSpawn(ServerLevel targetLevel, String entityPath,
                                              double x, double y, double z, int delayTicks,
                                              String spawnParticleId) {
        ServerLevel overworld = targetLevel.getServer().overworld();
        PendingBossSpawnData data = get(overworld);
        data.addEntry(new PendingSpawn(
                targetLevel.dimension().location().toString(),
                entityPath, x, y, z, delayTicks, spawnParticleId));
    }

    public void addEntry(PendingSpawn entry) {
        entries.add(entry);
        setDirty();
    }

    public List<PendingSpawn> getEntries() {
        return entries;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;

        PendingBossSpawnData data = get(overworld);
        if (data.entries.isEmpty()) return;

        boolean changed = false;
        Iterator<PendingSpawn> it = data.entries.iterator();
        while (it.hasNext()) {
            PendingSpawn ps = it.next();
            ps.remainingTicks--;
            changed = true;
            if (ps.remainingTicks > 0) continue;

            ResourceLocation dimLoc = ResourceLocation.tryParse(ps.dimensionId);
            ServerLevel target = dimLoc != null
                    ? server.getLevel(ResourceKey.create(Registries.DIMENSION, dimLoc))
                    : null;
            if (target == null) {
                it.remove();
                continue;
            }
            // Wait until the chunk is loaded so the boss is never lost on world reload
            if (!target.isLoaded(net.minecraft.core.BlockPos.containing(ps.x, ps.y, ps.z))) {
                ps.remainingTicks = 20;
                continue;
            }

            if (!ps.spawnParticleId.isEmpty()) {
                WeirdParticleEffects.spawn(target, ps.spawnParticleId, ps.x, ps.y, ps.z, 28, 1.0);
            }
            EntityType<?> type = ModEntities.getById(ps.entityPath);
            if (type != null) {
                Entity ent = type.create(target);
                if (ent != null) {
                    ent.moveTo(ps.x, ps.y, ps.z, target.random.nextFloat() * 360.0f, 0.0f);
                    target.addFreshEntity(ent);
                }
            }
            it.remove();
        }
        if (changed) {
            data.setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (PendingSpawn ps : entries) {
            CompoundTag e = new CompoundTag();
            e.putString("Dim", ps.dimensionId);
            e.putString("Entity", ps.entityPath);
            e.putDouble("X", ps.x);
            e.putDouble("Y", ps.y);
            e.putDouble("Z", ps.z);
            e.putInt("Ticks", ps.remainingTicks);
            e.putString("Particle", ps.spawnParticleId);
            list.add(e);
        }
        tag.put("Entries", list);
        return tag;
    }

    public static PendingBossSpawnData load(CompoundTag tag) {
        PendingBossSpawnData data = new PendingBossSpawnData();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            data.entries.add(new PendingSpawn(
                    e.getString("Dim"),
                    e.getString("Entity"),
                    e.getDouble("X"),
                    e.getDouble("Y"),
                    e.getDouble("Z"),
                    e.getInt("Ticks"),
                    e.getString("Particle")
            ));
        }
        return data;
    }
}
