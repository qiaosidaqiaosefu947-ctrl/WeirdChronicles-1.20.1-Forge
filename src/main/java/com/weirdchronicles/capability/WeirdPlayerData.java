package com.weirdchronicles.capability;

import com.weirdchronicles.config.ConfigManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Clean per-player progression capability replacing modConfig.statistics global state.
 * Stores: 3-tier currency (copper/silver/gold), 5-tier cultivation ranks,
 * 3 artifact slots + 1 soul-talisman pet slot, active shield, temp attributes,
 * per-player Mengpo delivery stage, and claimed rewards.
 */
public class WeirdPlayerData {
    public static final int ARTIFACT_SLOTS = 3;

    // [0] = copper (铜币), [1] = silver (银币), [2] = gold (金币)
    private final int[] money = new int[]{0, 0, 0};

    // Cultivation rank: [exp, level (1-based), tierIndex (0..4)]
    private int rankExp = 0;
    private int rankLevel = 1;
    private int rankTier = 0;

    // 3 artifact slots + 1 pet talisman slot
    private final ItemStack[] artifacts = new ItemStack[]{ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    private ItemStack petSlot = ItemStack.EMPTY;

    // Combat runtime state
    private double currentShield = 0.0;
    private double maxShield = 0.0;
    private double cachedBonusDamage = 0.0;
    private double cachedCrit = 0.0;
    private double cachedCritDamage = 0.0;
    private double cachedDodge = 0.0;
    private double cachedBloodsuck = 0.0;
    private double cachedLuck = 0.0;
    private long lastHurtGameTime = 0L;
    private final Set<String> chapters = new HashSet<>();
    private final Map<String, Long> persistedCooldowns = new HashMap<>();

    // Per-player Mengpo 3-stage delivery progress (0 = needs rebirth_water, 1 = needs rebirth_flower, 2 = needs rebirth_stone)
    private int mengpoStage = 0;
    private boolean qinggongEnabled = true;
    private boolean jixingEnabled = true;

    // Saved Overworld return coordinates when traveling via Dimension Teleport Panel
    private boolean hasBackPos = false;
    private double backX = 0.5;
    private double backY = 80.0;
    private double backZ = 0.5;

    // Claimed quest/book reward IDs
    private final Set<String> claimedRewards = new HashSet<>();

    // Temporary timed attribute buffs: key -> (expireGameTime, attrs)
    public record TempBuff(long expireTick, Map<String, Double> attributes) {}
    private final Map<String, TempBuff> tempBuffs = new HashMap<>();

    // --- Currency (fixes original Python carry bug when adding >= 200 coins) ---
    public int[] getMoney() { return money.clone(); }

    public void addMoney(int index, int amount) {
        if (index < 0 || index > 2 || amount == 0) return;
        money[index] = Math.max(0, money[index] + amount);
        for (int i = 0; i < 2; i++) {
            if (money[i] >= 100) {
                int carry = money[i] / 100;
                money[i] = money[i] % 100;
                money[i + 1] += carry;
            }
        }
    }

    public static boolean trySpendCopper(int[] money, int copperCost) {
        if (money == null || money.length < 3 || copperCost <= 0) return false;
        long total = money[0] + money[1] * 100L + money[2] * 10000L;
        if (total < copperCost) return false;
        total -= copperCost;
        money[2] = (int) (total / 10000L);
        total %= 10000L;
        money[1] = (int) (total / 100L);
        money[0] = (int) (total % 100L);
        return true;
    }

    public boolean spendMoney(int copperCost) {
        return trySpendCopper(this.money, copperCost);
    }

    // --- Cultivation Ranks ---
    public int getRankExp() { return rankExp; }
    public int getRankLevel() { return rankLevel; }
    public int getRankTier() { return rankTier; }

    public String getRankTitle() {
        if (ConfigManager.RANKS.isEmpty()) return "侠阶";
        int idx = Math.max(0, Math.min(rankTier, ConfigManager.RANKS.size() - 1));
        return ConfigManager.RANKS.get(idx).title();
    }

    public int getTotalRankLevel() {
        int total = rankLevel;
        for (int i = 0; i < rankTier && i < ConfigManager.RANKS.size(); i++) {
            total += ConfigManager.RANKS.get(i).maxLevel();
        }
        return total;
    }

    public void addRankValue(int index, int delta) {
        if (index == 0) rankExp = Math.max(0, rankExp + delta);
        else if (index == 1) rankLevel = Math.max(1, rankLevel + delta);
        else if (index == 2) rankTier = Math.max(0, Math.min(rankTier + delta, Math.max(0, ConfigManager.RANKS.size() - 1)));

        if (ConfigManager.RANKS.isEmpty()) return;
        ConfigManager.RankTier tier = ConfigManager.RANKS.get(Math.min(rankTier, ConfigManager.RANKS.size() - 1));
        while (rankExp >= tier.required() * rankLevel) {
            rankExp -= tier.required() * rankLevel;
            rankLevel++;
            if (rankLevel > tier.maxLevel()) {
                if (rankTier + 1 < ConfigManager.RANKS.size()) {
                    rankTier++;
                    rankLevel = 1;
                    tier = ConfigManager.RANKS.get(rankTier);
                } else {
                    rankLevel = tier.maxLevel();
                    break;
                }
            }
        }
    }

    // --- Equipment Slots ---
    public ItemStack getArtifact(int slot) {
        return (slot >= 0 && slot < ARTIFACT_SLOTS) ? artifacts[slot] : ItemStack.EMPTY;
    }

    public void setArtifact(int slot, ItemStack stack) {
        if (slot >= 0 && slot < ARTIFACT_SLOTS) {
            artifacts[slot] = stack == null ? ItemStack.EMPTY : stack.copy();
        }
    }

    public boolean equipArtifact(ItemStack stack) {
        for (int i = 0; i < ARTIFACT_SLOTS; i++) {
            if (artifacts[i].isEmpty()) {
                artifacts[i] = stack.copyWithCount(1);
                return true;
            }
        }
        return false;
    }

    public ItemStack getPetSlot() { return petSlot; }
    public void setPetSlot(ItemStack stack) { this.petSlot = stack == null ? ItemStack.EMPTY : stack.copy(); }

    public List<ItemStack> getAllEquippedSpecials() {
        List<ItemStack> list = new ArrayList<>(4);
        for (ItemStack s : artifacts) if (!s.isEmpty()) list.add(s);
        if (!petSlot.isEmpty()) list.add(petSlot);
        return list;
    }

    // --- Shield & Combat Cache ---
    public double getCurrentShield() { return currentShield; }
    public void setCurrentShield(double v) { this.currentShield = Math.max(0.0, v); }
    public double getMaxShield() { return maxShield; }
    public void setMaxShield(double v) { this.maxShield = Math.max(0.0, v); }
    public double getCachedBonusDamage() { return cachedBonusDamage; }
    public void setCachedBonusDamage(double v) { this.cachedBonusDamage = v; }
    public double getCachedCrit() { return cachedCrit; }
    public void setCachedCrit(double v) { this.cachedCrit = v; }
    public double getCachedCritDamage() { return cachedCritDamage; }
    public void setCachedCritDamage(double v) { this.cachedCritDamage = v; }
    public double getCachedDodge() { return cachedDodge; }
    public void setCachedDodge(double v) { this.cachedDodge = v; }
    public double getCachedBloodsuck() { return cachedBloodsuck; }
    public void setCachedBloodsuck(double v) { this.cachedBloodsuck = v; }
    public double getCachedLuck() { return cachedLuck; }
    public void setCachedLuck(double v) { this.cachedLuck = v; }
    public boolean hasChapter(String name) { return chapters.contains(name); }
    public boolean unlockChapter(String name) { return chapters.add(name); }
    public Set<String> getChapters() { return Collections.unmodifiableSet(chapters); }
    public void setPersistedCooldown(String key, long expireMs) { persistedCooldowns.put(key, expireMs); }
    public long getPersistedCooldown(String key) { return persistedCooldowns.getOrDefault(key, 0L); }
    public Map<String, Long> getPersistedCooldowns() { return Collections.unmodifiableMap(persistedCooldowns); }
    public void replacePersistedCooldowns(Map<String, Long> active) {
        persistedCooldowns.clear();
        if (active != null) persistedCooldowns.putAll(active);
    }
    public long getLastHurtGameTime() { return lastHurtGameTime; }
    public void setLastHurtGameTime(long t) { this.lastHurtGameTime = t; }

    public int getMengpoStage() { return mengpoStage; }
    public void setMengpoStage(int stage) { this.mengpoStage = Math.max(0, Math.min(2, stage)); }

    public double absorbDamageWithShield(double incoming) {
        if (currentShield <= 0 || incoming <= 0) return incoming;
        double absorbed = Math.min(currentShield, incoming);
        currentShield -= absorbed;
        return incoming - absorbed;
    }

    // --- Temporary Buffs ---
    public void addTempBuff(String key, Map<String, Double> attrs, long expireTick) {
        tempBuffs.put(key, new TempBuff(expireTick, new HashMap<>(attrs)));
    }

    public Map<String, Double> collectActiveTempBuffs(long currentTick) {
        Map<String, Double> sum = new HashMap<>();
        tempBuffs.entrySet().removeIf(e -> e.getValue().expireTick() <= currentTick);
        for (TempBuff buff : tempBuffs.values()) {
            buff.attributes().forEach((k, v) -> sum.merge(k, v, Double::sum));
        }
        return sum;
    }

    // --- Dimension Return Position ---
    public boolean hasBackPos() { return hasBackPos; }
    public double getBackX() { return backX; }
    public double getBackY() { return backY; }
    public double getBackZ() { return backZ; }
    public void setBackPos(double x, double y, double z) {
        this.hasBackPos = true;
        this.backX = x;
        this.backY = y;
        this.backZ = z;
    }

    // --- Rewards ---
    public boolean hasClaimedReward(String id) { return claimedRewards.contains(id); }
    public void markRewardClaimed(String id) { claimedRewards.add(id); }

    public boolean isQinggongEnabled() { return qinggongEnabled; }
    public void setQinggongEnabled(boolean enabled) { this.qinggongEnabled = enabled; }
    public boolean isJixingEnabled() { return jixingEnabled; }
    public void setJixingEnabled(boolean enabled) { this.jixingEnabled = enabled; }

    public void copyFrom(WeirdPlayerData other) {
        System.arraycopy(other.money, 0, this.money, 0, 3);
        this.rankExp = other.rankExp;
        this.rankLevel = other.rankLevel;
        this.rankTier = other.rankTier;
        for (int i = 0; i < ARTIFACT_SLOTS; i++) this.artifacts[i] = other.artifacts[i].copy();
        this.petSlot = other.petSlot.copy();
        this.currentShield = other.currentShield;
        this.maxShield = other.maxShield;
        this.claimedRewards.clear();
        this.claimedRewards.addAll(other.claimedRewards);
        this.hasBackPos = other.hasBackPos;
        this.backX = other.backX;
        this.backY = other.backY;
        this.backZ = other.backZ;
        this.chapters.clear();
        this.chapters.addAll(other.chapters);
        this.tempBuffs.clear();
        this.tempBuffs.putAll(other.tempBuffs);
        this.persistedCooldowns.clear();
        this.persistedCooldowns.putAll(other.persistedCooldowns);
        this.mengpoStage = other.mengpoStage;
        this.qinggongEnabled = other.qinggongEnabled;
        this.jixingEnabled = other.jixingEnabled;
    }

    public void saveNBT(CompoundTag tag) {
        tag.putIntArray("Money", money);
        tag.putInt("RankExp", rankExp);
        tag.putInt("RankLevel", rankLevel);
        tag.putInt("RankTier", rankTier);
        tag.putDouble("CurrentShield", currentShield);
        tag.putDouble("MaxShield", maxShield);
        tag.putInt("MengpoStage", mengpoStage);
        tag.putBoolean("QinggongEnabled", qinggongEnabled);
        tag.putBoolean("JixingEnabled", jixingEnabled);

        ListTag artList = new ListTag();
        for (int i = 0; i < ARTIFACT_SLOTS; i++) {
            CompoundTag slotTag = new CompoundTag();
            artifacts[i].save(slotTag);
            artList.add(slotTag);
        }
        tag.put("Artifacts", artList);

        CompoundTag petTag = new CompoundTag();
        petSlot.save(petTag);
        tag.put("PetSlot", petTag);

        ListTag rewardList = new ListTag();
        for (String r : claimedRewards) rewardList.add(StringTag.valueOf(r));
        tag.put("ClaimedRewards", rewardList);
        tag.putBoolean("HasBackPos", hasBackPos);
        if (hasBackPos) {
            tag.putDouble("BackX", backX);
            tag.putDouble("BackY", backY);
            tag.putDouble("BackZ", backZ);
        }
        ListTag chapterList = new ListTag();
        for (String ch : chapters) chapterList.add(StringTag.valueOf(ch));
        tag.put("Chapters", chapterList);
        CompoundTag buffTag = new CompoundTag();
        for (Map.Entry<String, TempBuff> e : tempBuffs.entrySet()) {
            CompoundTag bt = new CompoundTag();
            bt.putLong("Expire", e.getValue().expireTick());
            CompoundTag at = new CompoundTag();
            e.getValue().attributes().forEach(at::putDouble);
            bt.put("Attrs", at);
            buffTag.put(e.getKey(), bt);
        }
        tag.put("TempBuffs", buffTag);
        CompoundTag cdTag = new CompoundTag();
        persistedCooldowns.forEach(cdTag::putLong);
        tag.put("Cooldowns", cdTag);
    }

    public void loadNBT(CompoundTag tag) {
        int[] m = tag.getIntArray("Money");
        if (m.length == 3) System.arraycopy(m, 0, money, 0, 3);
        rankExp = tag.getInt("RankExp");
        rankLevel = Math.max(1, tag.getInt("RankLevel"));
        rankTier = tag.getInt("RankTier");
        currentShield = tag.getDouble("CurrentShield");
        maxShield = tag.getDouble("MaxShield");
        mengpoStage = Math.max(0, Math.min(2, tag.getInt("MengpoStage")));
        qinggongEnabled = !tag.contains("QinggongEnabled") || tag.getBoolean("QinggongEnabled");
        jixingEnabled = !tag.contains("JixingEnabled") || tag.getBoolean("JixingEnabled");

        ListTag artList = tag.getList("Artifacts", Tag.TAG_COMPOUND);
        for (int i = 0; i < ARTIFACT_SLOTS; i++) {
            artifacts[i] = i < artList.size() ? ItemStack.of(artList.getCompound(i)) : ItemStack.EMPTY;
        }
        petSlot = tag.contains("PetSlot", Tag.TAG_COMPOUND) ? ItemStack.of(tag.getCompound("PetSlot")) : ItemStack.EMPTY;

        claimedRewards.clear();
        ListTag rewardList = tag.getList("ClaimedRewards", Tag.TAG_STRING);
        for (int i = 0; i < rewardList.size(); i++) claimedRewards.add(rewardList.getString(i));

        hasBackPos = tag.getBoolean("HasBackPos");
        if (hasBackPos) {
            backX = tag.getDouble("BackX");
            backY = tag.getDouble("BackY");
            backZ = tag.getDouble("BackZ");
        }
        chapters.clear();
        ListTag chapterList = tag.getList("Chapters", Tag.TAG_STRING);
        for (int i = 0; i < chapterList.size(); i++) chapters.add(chapterList.getString(i));

        tempBuffs.clear();
        if (tag.contains("TempBuffs", Tag.TAG_COMPOUND)) {
            CompoundTag buffTag = tag.getCompound("TempBuffs");
            for (String k : buffTag.getAllKeys()) {
                CompoundTag bt = buffTag.getCompound(k);
                long exp = bt.getLong("Expire");
                CompoundTag at = bt.getCompound("Attrs");
                Map<String, Double> map = new HashMap<>();
                for (String ak : at.getAllKeys()) map.put(ak, at.getDouble(ak));
                tempBuffs.put(k, new TempBuff(exp, map));
            }
        }
        persistedCooldowns.clear();
        if (tag.contains("Cooldowns", Tag.TAG_COMPOUND)) {
            CompoundTag cdTag = tag.getCompound("Cooldowns");
            for (String k : cdTag.getAllKeys()) {
                persistedCooldowns.put(k, cdTag.getLong(k));
            }
        }
    }
}
