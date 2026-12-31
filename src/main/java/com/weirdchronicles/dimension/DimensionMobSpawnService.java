package com.weirdchronicles.dimension;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.entity.WeirdGeoEntity;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Data-driven natural mob spawner for custom WeirdChronicles dimensions,
 * ported from the original 29 Bedrock spawn_rules/*.json definitions.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DimensionMobSpawnService {
    public record SpawnRule(String entityId, int weight, int minCount, int maxCount, int minLight, int maxLight, List<String> dimensions) {}

    private static final List<SpawnRule> RULES = new ArrayList<>();
    private static boolean loaded = false;

    private DimensionMobSpawnService() {}

    public static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        String path = "/data/" + WeirdChroniclesMod.MOD_ID + "/config/spawn_rules.json";
        try (InputStream in = DimensionMobSpawnService.class.getResourceAsStream(path)) {
            if (in == null) return;
            JsonArray arr = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray();
            for (JsonElement el : arr) {
                JsonObject obj = el.getAsJsonObject();
                List<String> dims = new ArrayList<>();
                if (obj.has("dimensions")) {
                    for (JsonElement d : obj.getAsJsonArray("dimensions")) {
                        dims.add(d.getAsString());
                    }
                }
                RULES.add(new SpawnRule(
                    obj.get("entity").getAsString(),
                    obj.has("weight") ? obj.get("weight").getAsInt() : 40,
                    obj.has("min_count") ? obj.get("min_count").getAsInt() : 1,
                    obj.has("max_count") ? obj.get("max_count").getAsInt() : 2,
                    obj.has("min_light") ? obj.get("min_light").getAsInt() : 0,
                    obj.has("max_light") ? obj.get("max_light").getAsInt() : 15,
                    dims
                ));
            }
        } catch (Exception e) {
            WeirdChroniclesMod.LOGGER.warn("Failed to load spawn_rules.json: {}", e.getMessage());
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        ResourceLocation dimId = level.dimension().location();
        boolean isOverworld = net.minecraft.world.level.Level.OVERWORLD.equals(level.dimension());
        if (!isOverworld && !WeirdChroniclesMod.MOD_ID.equals(dimId.getNamespace())) {
            return;
        }
        // Demon Seal Tower manages its own wave spawns via DemonSealTowerService
        String dimPath = isOverworld ? "overworld" : dimId.getPath();
        if ("demon_seal".equals(dimPath)) {
            return;
        }
        // Run every 12 seconds (240 ticks) to prevent mob overcrowding
        if (level.getGameTime() % 240L != 0L) {
            return;
        }
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return;
        }
        ensureLoaded();
        List<SpawnRule> candidates = new ArrayList<>();
        int totalWeight = 0;
        for (SpawnRule r : RULES) {
            if (!r.dimensions().isEmpty() && r.dimensions().contains(dimPath)) {
                candidates.add(r);
                totalWeight += Math.max(1, r.weight());
            }
        }
        if (candidates.isEmpty() || totalWeight <= 0) {
            return;
        }

        RandomSource rand = level.random;
        for (ServerPlayer player : players) {
            if (player.isSpectator()) continue;
            AABB nearbyBox = player.getBoundingBox().inflate(48.0);
            int nearbyMobs = level.getEntitiesOfClass(Mob.class, nearbyBox).size();
            if (nearbyMobs >= 8) continue;

            int roll = rand.nextInt(totalWeight);
            SpawnRule chosen = candidates.get(0);
            int acc = 0;
            for (SpawnRule r : candidates) {
                acc += Math.max(1, r.weight());
                if (roll < acc) {
                    chosen = r;
                    break;
                }
            }

            EntityType<?> type = ModEntities.getById(chosen.entityId());
            if (type == null) continue;

            double angle = rand.nextDouble() * Math.PI * 2.0;
            double dist = 18.0 + rand.nextDouble() * 24.0;
            int sx = (int) Math.floor(player.getX() + Math.cos(angle) * dist);
            int sz = (int) Math.floor(player.getZ() + Math.sin(angle) * dist);
            if (!level.isLoaded(new BlockPos(sx, 64, sz))) continue;

            int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
            if (sy <= level.getMinBuildHeight() + 1) continue;
            BlockPos spawnPos = new BlockPos(sx, sy, sz);
            int light = level.getMaxLocalRawBrightness(spawnPos);
            if (light < chosen.minLight() || light > chosen.maxLight()) continue;

            int count = Math.min(2, chosen.minCount() + rand.nextInt(Math.max(1, chosen.maxCount() - chosen.minCount() + 1)));
            for (int i = 0; i < count; i++) {
                Entity ent = type.create(level);
                if (ent == null) break;
                double ox = sx + 0.5 + (rand.nextDouble() - 0.5) * 3.0;
                double oz = sz + 0.5 + (rand.nextDouble() - 0.5) * 3.0;
                ent.moveTo(ox, sy + 0.1, oz, rand.nextFloat() * 360.0f, 0.0f);
                if (ent instanceof Mob mob) {
                    mob.finalizeSpawn(level, level.getCurrentDifficultyAt(spawnPos), MobSpawnType.NATURAL, null, null);
                }
                level.addFreshEntity(ent);
            }
        }
    }
}
