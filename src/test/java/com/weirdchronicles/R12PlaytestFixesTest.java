package com.weirdchronicles;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.weirdchronicles.client.screen.WeirdRadialMenuScreen;
import com.weirdchronicles.entity.EntityAnimationProfiles;
import com.weirdchronicles.service.WeirdMovementService;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class R12PlaytestFixesTest {
    private static final Path RES_ROOT = Path.of("src/main/resources");

    @Test
    void all74AnimationFilesHaveSortedKeyframesAndValidLengths() throws Exception {
        Path animDir = RES_ROOT.resolve("assets/weird_chronicles/animations");
        assertTrue(Files.isDirectory(animDir));
        List<Path> files;
        try (Stream<Path> s = Files.list(animDir)) {
            files = s.filter(p -> p.toString().endsWith(".json")).toList();
        }
        assertEquals(74, files.size(), "Expected all 74 entity animation JSON files");

        for (Path p : files) {
            String raw = Files.readString(p);
            assertFalse(raw.contains("query.life_time"), "Found unsupported Bedrock query.life_time in " + p.getFileName());
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
            JsonObject anims = root.getAsJsonObject("animations");
            assertNotNull(anims, "Missing animations object in " + p.getFileName());
            for (Map.Entry<String, JsonElement> clipEntry : anims.entrySet()) {
                JsonObject clip = clipEntry.getValue().getAsJsonObject();
                assertTrue(clip.has("animation_length") && clip.get("animation_length").getAsDouble() > 0.0,
                    "Missing/non-positive animation_length in " + p.getFileName() + ":" + clipEntry.getKey());
                if (!clip.has("bones")) continue;
                JsonObject bones = clip.getAsJsonObject("bones");
                for (Map.Entry<String, JsonElement> boneEntry : bones.entrySet()) {
                    JsonObject bone = boneEntry.getValue().getAsJsonObject();
                    for (String prop : List.of("position", "rotation", "scale")) {
                        if (bone.has(prop) && bone.get(prop).isJsonObject()) {
                            JsonObject kfs = bone.getAsJsonObject(prop);
                            double prev = -1.0;
                            for (String ts : kfs.keySet()) {
                                try {
                                    double cur = Double.parseDouble(ts);
                                    assertTrue(cur >= prev, "Unsorted keyframes in " + p.getFileName() + ":" + clipEntry.getKey() + ":" + boneEntry.getKey() + "." + prop);
                                    prev = cur;
                                } catch (NumberFormatException ignored) {}
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    void hurtLocomotionSpeedIsCalmerThanNormalWalk() {
        double hurt = EntityAnimationProfiles.computeLocomotionAnimSpeed(true, true, false);
        double walk = EntityAnimationProfiles.computeLocomotionAnimSpeed(true, false, false);
        double run = EntityAnimationProfiles.computeLocomotionAnimSpeed(true, false, true);
        assertTrue(hurt > 0.5 && hurt < walk, "Hurt flee animation speed should be calmer than normal walk");
        assertTrue(walk <= run && run <= 1.0);
    }

    @Test
    void qinggongTiersAndJixingThresholdWorkCorrectly() {
        double vWalk = WeirdMovementService.computeQinggongVerticalVelocity(0);
        double vSprint = WeirdMovementService.computeQinggongVerticalVelocity(1);
        double vSprintJump = WeirdMovementService.computeQinggongVerticalVelocity(2);
        assertTrue(vWalk >= 0.80 && vWalk <= 0.92);
        assertTrue(vSprint > vWalk);
        assertTrue(vSprintJump > vSprint);

        assertEquals(0, WeirdMovementService.classifyQinggongTier(false, 0.2, 0.1));
        assertEquals(1, WeirdMovementService.classifyQinggongTier(true, 0.0, 0.02));
        assertEquals(2, WeirdMovementService.classifyQinggongTier(true, 0.25, 0.08));

        assertFalse(WeirdMovementService.shouldGrantJixingSpeed(false, true, 100));
        assertFalse(WeirdMovementService.shouldGrantJixingSpeed(true, true, 10));
        assertTrue(WeirdMovementService.shouldGrantJixingSpeed(true, true, WeirdMovementService.JIXING_SPRINT_THRESHOLD_TICKS));
    }

    @Test
    void radialMenuResolvesFourDirectionsAndDeadzone() {
        assertEquals(-1, WeirdRadialMenuScreen.resolveSector(0, 0, 20));
        assertEquals(0, WeirdRadialMenuScreen.resolveSector(0, -60, 20));  // Top: 玩家
        assertEquals(1, WeirdRadialMenuScreen.resolveSector(60, 0, 20));   // Right: 位面
        assertEquals(2, WeirdRadialMenuScreen.resolveSector(0, 60, 20));   // Bottom: 任务
        assertEquals(3, WeirdRadialMenuScreen.resolveSector(-60, 0, 20));  // Left: 轶事
    }

    @Test
    void berryLootTableGuaranteesDropAndSurfaceWorldgenForbidsFloatingOrWater() throws Exception {
        JsonObject berryLt = JsonParser.parseString(Files.readString(
            RES_ROOT.resolve("data/weird_chronicles/loot_tables/blocks/weird_chronicles_berry.json"))).getAsJsonObject();
        int minCount = berryLt.getAsJsonArray("pools").get(0).getAsJsonObject()
            .getAsJsonArray("entries").get(0).getAsJsonObject()
            .getAsJsonArray("functions").get(0).getAsJsonObject()
            .getAsJsonObject("count").get("min").getAsInt();
        assertTrue(minCount >= 1, "Berry bush must guarantee at least 1 drop");

        for (String feat : List.of("overworld_berry.json", "overworld_gravel.json")) {
            String cf = Files.readString(RES_ROOT.resolve("data/weird_chronicles/worldgen/configured_feature/" + feat));
            String pf = Files.readString(RES_ROOT.resolve("data/weird_chronicles/worldgen/placed_feature/" + feat));
            assertTrue(cf.contains("minecraft:all_of") && cf.contains("\"offset\"") && cf.contains("minecraft:grass_block"),
                feat + " must require solid natural ground below");
            assertTrue(pf.contains("MOTION_BLOCKING_NO_LEAVES"),
                feat + " must use MOTION_BLOCKING_NO_LEAVES heightmap");
        }

        assertTrue(Files.exists(RES_ROOT.resolve("assets/weird_chronicles/textures/ui/weird_chronicles/hud/qinggong.png")));
        assertTrue(Files.exists(RES_ROOT.resolve("assets/weird_chronicles/textures/ui/weird_chronicles/hud/jixing.png")));
    }

    @Test
    void allShapedRecipesHaveDefinedSymbolsAndBlockLootTablesHaveNoKillerCondition() throws Exception {
        Path recipeDir = RES_ROOT.resolve("data/weird_chronicles/recipes");
        try (Stream<Path> s = Files.list(recipeDir)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject obj = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                if (obj.has("type") && "minecraft:crafting_shaped".equals(obj.get("type").getAsString()) && obj.has("pattern")) {
                    JsonObject key = obj.getAsJsonObject("key");
                    for (JsonElement rowEl : obj.getAsJsonArray("pattern")) {
                        String row = rowEl.getAsString();
                        for (int i = 0; i < row.length(); i++) {
                            char ch = row.charAt(i);
                            if (ch != ' ') {
                                assertTrue(key != null && key.has(String.valueOf(ch)),
                                    "Undefined pattern symbol '" + ch + "' in " + p.getFileName());
                            }
                        }
                    }
                }
            }
        }
        Path blkLtDir = RES_ROOT.resolve("data/weird_chronicles/loot_tables/blocks");
        try (Stream<Path> s = Files.list(blkLtDir)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".json")).toList()) {
                String raw = Files.readString(p);
                assertFalse(raw.contains("killed_by_player"), "Invalid killed_by_player in block loot table " + p.getFileName());
                assertFalse(raw.contains("random_chance_with_looting"), "Invalid random_chance_with_looting in block loot table " + p.getFileName());
            }
        }
    }
}
