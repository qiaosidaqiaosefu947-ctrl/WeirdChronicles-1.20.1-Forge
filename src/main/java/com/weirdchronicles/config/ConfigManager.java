package com.weirdchronicles.config;

import com.google.gson.*;
import com.weirdchronicles.WeirdChroniclesMod;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Data-driven configuration loader replacing the 3,948-line modConfig.py god file.
 * Loads all 13 JSON tables from data/weird_chronicles/config/*.json into typed Java records.
 */
public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().create();
    private static final String BASE = "/data/" + WeirdChroniclesMod.MOD_ID + "/config/";

    public record RankTier(String title, int required, int maxLevel) {}
    public record SuitBonus(List<String> items, Map<String, Double> attributes) {}
    public record ArtifactDef(boolean soulTalisman, boolean stableGrade, boolean unableIncrease, boolean forceBind, List<String> text, Map<String, Double> attributes) {}
    public record ArtifactEvolution(int threshold, String nextItem) {}
    public record BowDef(String ammoId, double minDamage, double maxDamage) {}
    public record QuestCondition(String type, String target, int requiredCount) {}
    public record QuestReward(String type, String itemId, int count, int rankIndex, int rankAmount) {}
    public record QuestDef(
        String id,
        String title,
        List<String> content,
        List<String> message,
        List<QuestCondition> conditions,
        List<QuestReward> rewards,
        List<String> nextQuests
    ) {}

    public static final List<RankTier> RANKS = new ArrayList<>();
    public static final Map<String, QuestDef> QUESTS = new LinkedHashMap<>();
    public static final Map<String, Map<String, Double>> WEAPON_ATTRS = new HashMap<>();
    public static final Map<String, Map<String, Double>> ARMOR_ATTRS = new HashMap<>();
    public static final Map<String, ArtifactDef> ARTIFACTS = new HashMap<>();
    public static final Map<String, Map<String, Double>> FOOD_CONFIG = new HashMap<>();
    public static final List<SuitBonus> SUIT_BONUSES = new ArrayList<>();
    public static final Map<String, Double> BENCH_OFFSETS = new HashMap<>();
    public static final Map<String, JsonObject> ENTITY_CONFIG = new HashMap<>();
    public static final Map<String, JsonObject> DIMENSION_CONFIG = new HashMap<>();
    public static final Map<String, ArtifactEvolution> ARTIFACT_EVOLUTIONS = new HashMap<>();
    public static final Map<String, Map<String, int[]>> ARTIFACT_LOOT = new HashMap<>();
    public static final Map<String, BowDef> BOWS = new HashMap<>();
    public static final Map<String, JsonObject> PROJECTILES = new HashMap<>();

    private static boolean loaded = false;

    private ConfigManager() {}

    public static synchronized void loadAll() {
        if (loaded) return;
        loadRanks();
        loadQuests();
        loadSimpleAttrMap("weapon_config.json", WEAPON_ATTRS);
        loadSimpleAttrMap("armor_config.json", ARMOR_ATTRS);
        loadSimpleAttrMap("food_config.json", FOOD_CONFIG);
        loadArtifacts();
        loadSuits();
        loadBenches();
        loadRawObjectMap("entity_config.json", ENTITY_CONFIG);
        loadRawObjectMap("dimension_config.json", DIMENSION_CONFIG);
        loadBows();
        loadRawObjectMap("projectile_config.json", PROJECTILES);
        loaded = true;
        WeirdChroniclesMod.LOGGER.info(
            "Loaded WeirdChronicles configs: {} rank tiers, {} quests, {} artifacts, {} weapons, {} armors, {} suits.",
            RANKS.size(), QUESTS.size(), ARTIFACTS.size(), WEAPON_ATTRS.size(), ARMOR_ATTRS.size(), SUIT_BONUSES.size()
        );
    }

    private static JsonElement readJson(String filename) {
        try (InputStream is = ConfigManager.class.getResourceAsStream(BASE + filename)) {
            if (is == null) {
                WeirdChroniclesMod.LOGGER.warn("Missing config resource: {}", BASE + filename);
                return null;
            }
            return JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        } catch (Exception e) {
            WeirdChroniclesMod.LOGGER.error("Failed reading config {}", filename, e);
            return null;
        }
    }

    private static Map<String, Double> extractDoubleMap(JsonObject obj) {
        Map<String, Double> map = new HashMap<>();
        if (obj == null) return map;
        for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
            if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isNumber()) {
                map.put(e.getKey(), e.getValue().getAsDouble());
            }
        }
        return map;
    }

    private static List<String> extractStringList(JsonArray arr) {
        List<String> list = new ArrayList<>();
        if (arr == null) return list;
        for (JsonElement el : arr) {
            if (el.isJsonPrimitive()) list.add(el.getAsString());
        }
        return list;
    }

    private static void loadRanks() {
        JsonElement el = readJson("ranks_config.json");
        if (el == null || !el.isJsonArray()) return;
        for (JsonElement item : el.getAsJsonArray()) {
            JsonObject o = item.getAsJsonObject();
            RANKS.add(new RankTier(
                o.get("title").getAsString(),
                o.get("required").getAsInt(),
                o.get("max").getAsInt()
            ));
        }
    }

    private static void loadQuests() {
        JsonElement el = readJson("quest_config.json");
        if (el == null || !el.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> entry : el.getAsJsonObject().entrySet()) {
            JsonObject o = entry.getValue().getAsJsonObject();
            List<QuestCondition> conds = new ArrayList<>();
            if (o.has("condition") && o.get("condition").isJsonArray()) {
                for (JsonElement ce : o.getAsJsonArray("condition")) {
                    JsonArray arr = ce.getAsJsonArray();
                    String type = arr.get(0).getAsString();
                    String target = arr.get(1).getAsString();
                    int count = arr.size() >= 3 ? arr.get(2).getAsInt() : 1;
                    conds.add(new QuestCondition(type, target, count));
                }
            }
            List<QuestReward> rewards = new ArrayList<>();
            if (o.has("reward") && o.get("reward").isJsonArray()) {
                for (JsonElement re : o.getAsJsonArray("reward")) {
                    JsonArray arr = re.getAsJsonArray();
                    String rtype = arr.get(0).getAsString();
                    if ("item".equals(rtype) && arr.get(1).isJsonObject()) {
                        JsonObject io = arr.get(1).getAsJsonObject();
                        rewards.add(new QuestReward("item",
                            io.has("itemName") ? io.get("itemName").getAsString() : "",
                            io.has("count") ? io.get("count").getAsInt() : 1,
                            0, 0));
                    } else if ("ranks".equals(rtype) && arr.size() >= 3) {
                        rewards.add(new QuestReward("ranks", "", 0, arr.get(1).getAsInt(), arr.get(2).getAsInt()));
                    }
                }
            }
            QUESTS.put(entry.getKey(), new QuestDef(
                entry.getKey(),
                o.has("title") ? o.get("title").getAsString() : entry.getKey(),
                extractStringList(o.getAsJsonArray("content")),
                extractStringList(o.getAsJsonArray("message")),
                conds,
                rewards,
                extractStringList(o.getAsJsonArray("next"))
            ));
        }
    }

    private static void loadSimpleAttrMap(String file, Map<String, Map<String, Double>> dest) {
        JsonElement el = readJson(file);
        if (el == null || !el.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            if (e.getValue().isJsonObject()) {
                dest.put(e.getKey(), extractDoubleMap(e.getValue().getAsJsonObject()));
            }
        }
    }

    private static void loadArtifacts() {
        JsonElement el = readJson("item_config.json");
        if (el == null || !el.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject o = e.getValue().getAsJsonObject();
            boolean isSoul = o.has("soul_talisman") && o.get("soul_talisman").isJsonPrimitive() && o.get("soul_talisman").getAsBoolean();
            boolean stable = o.has("stable_grade");
            boolean unableInc = o.has("unable_increase") && o.get("unable_increase").isJsonPrimitive() && o.get("unable_increase").getAsBoolean();
            boolean forceBind = o.has("force_bind") && o.get("force_bind").isJsonPrimitive() && o.get("force_bind").getAsBoolean();
            List<String> textLines = new ArrayList<>();
            if (o.has("text")) {
                JsonElement te = o.get("text");
                if (te.isJsonArray()) {
                    for (JsonElement line : te.getAsJsonArray()) {
                        if (line.isJsonPrimitive()) textLines.add(line.getAsString());
                    }
                } else if (te.isJsonPrimitive()) {
                    textLines.add(te.getAsString());
                }
            }
            Map<String, Double> attrs = o.has("attr") && o.get("attr").isJsonObject()
                ? extractDoubleMap(o.getAsJsonObject("attr"))
                : Collections.emptyMap();
            ARTIFACTS.put(e.getKey(), new ArtifactDef(isSoul, stable, unableInc, forceBind, List.copyOf(textLines), attrs));
            if (o.has("ranks") && o.get("ranks").isJsonArray()) {
                JsonArray ra = o.getAsJsonArray("ranks");
                if (ra.size() >= 2) {
                    ARTIFACT_EVOLUTIONS.put(e.getKey(), new ArtifactEvolution(ra.get(0).getAsInt(), ra.get(1).getAsString()));
                }
            }
            if (o.has("loot") && o.get("loot").isJsonObject()) {
                Map<String, int[]> lmap = new HashMap<>();
                for (Map.Entry<String, JsonElement> le : o.getAsJsonObject("loot").entrySet()) {
                    if (le.getValue().isJsonArray()) {
                        JsonArray la = le.getValue().getAsJsonArray();
                        int min = la.size() > 0 ? la.get(0).getAsInt() : 1;
                        int max = la.size() > 1 ? la.get(la.size() - 1).getAsInt() : min;
                        lmap.put(le.getKey(), new int[]{min, max});
                    }
                }
                ARTIFACT_LOOT.put(e.getKey(), lmap);
            }
        }
    }

    private static void loadSuits() {
        JsonElement el = readJson("suit_config.json");
        if (el == null || !el.isJsonArray()) return;
        for (JsonElement item : el.getAsJsonArray()) {
            JsonObject o = item.getAsJsonObject();
            SUIT_BONUSES.add(new SuitBonus(
                extractStringList(o.getAsJsonArray("suit")),
                extractDoubleMap(o.getAsJsonObject("attr"))
            ));
        }
    }

    private static void loadBenches() {
        JsonElement el = readJson("bench_config.json");
        if (el == null || !el.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            if (e.getValue().isJsonPrimitive()) {
                BENCH_OFFSETS.put(e.getKey(), e.getValue().getAsDouble());
            }
        }
    }

    private static void loadRawObjectMap(String file, Map<String, JsonObject> dest) {
        JsonElement el = readJson(file);
        if (el == null || !el.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            if (e.getValue().isJsonObject()) {
                dest.put(e.getKey(), e.getValue().getAsJsonObject());
            }
        }
    }

    private static void loadBows() {
        JsonElement el = readJson("bow_config.json");
        if (el == null || !el.isJsonObject()) return;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            JsonObject o = e.getValue().getAsJsonObject();
            String ammo = o.has("ammo") ? o.get("ammo").getAsString() : "minecraft:arrow";
            double minD = 4.0, maxD = 12.0;
            if (o.has("damage") && o.get("damage").isJsonArray()) {
                JsonArray da = o.getAsJsonArray("damage");
                if (da.size() >= 2) {
                    minD = da.get(0).getAsDouble();
                    maxD = da.get(1).getAsDouble();
                }
            }
            BOWS.put(e.getKey(), new BowDef(ammo, minD, maxD));
        }
    }
}
