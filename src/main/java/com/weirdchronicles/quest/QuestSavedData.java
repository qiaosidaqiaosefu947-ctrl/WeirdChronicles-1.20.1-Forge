package com.weirdchronicles.quest;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/**
 * World-level quest & unlocked-chapter progression storage
 * (matches original QuestManager.py & DimensionManager.py world-shared state so multiplayer teammates never desync).
 */
public class QuestSavedData extends SavedData {
    private static final String DATA_NAME = "weird_chronicles_quests";

    private final List<String> activeQuests = new ArrayList<>();
    private final List<String> finishedQuests = new ArrayList<>();
    // questId -> ("type|target" -> currentCount)
    private final Map<String, Map<String, Integer>> progress = new HashMap<>();
    private final Set<String> unlockedChapters = new LinkedHashSet<>();

    public QuestSavedData() {
        activeQuests.add("main0");
        unlockedChapters.add("源界");
    }

    public static QuestSavedData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(QuestSavedData::load, QuestSavedData::new, DATA_NAME);
    }

    public List<String> getActiveQuests() { return activeQuests; }
    public List<String> getFinishedQuests() { return finishedQuests; }

    public Set<String> getUnlockedChapters() {
        return Collections.unmodifiableSet(unlockedChapters);
    }

    public boolean hasUnlockedChapter(String chapter) {
        return "源界".equals(chapter) || unlockedChapters.contains(chapter);
    }

    public boolean unlockChapter(String chapter) {
        if (chapter == null || chapter.isEmpty()) return false;
        boolean added = unlockedChapters.add(chapter);
        if (added) {
            setDirty();
        }
        return added;
    }

    public int getProgress(String questId, String condKey) {
        return progress.getOrDefault(questId, Collections.emptyMap()).getOrDefault(condKey, 0);
    }

    public void setProgress(String questId, String condKey, int value) {
        progress.computeIfAbsent(questId, k -> new HashMap<>()).put(condKey, value);
        setDirty();
    }

    public void completeQuest(String questId, List<String> nextQuests) {
        activeQuests.remove(questId);
        progress.remove(questId);
        if (!finishedQuests.contains(questId)) {
            finishedQuests.add(questId);
        }
        for (String next : nextQuests) {
            if (!activeQuests.contains(next) && !finishedQuests.contains(next)) {
                activeQuests.add(next);
            }
        }
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag activeTag = new ListTag();
        activeQuests.forEach(q -> activeTag.add(StringTag.valueOf(q)));
        tag.put("Active", activeTag);

        ListTag finishTag = new ListTag();
        finishedQuests.forEach(q -> finishTag.add(StringTag.valueOf(q)));
        tag.put("Finished", finishTag);

        CompoundTag progTag = new CompoundTag();
        for (Map.Entry<String, Map<String, Integer>> e : progress.entrySet()) {
            CompoundTag qTag = new CompoundTag();
            e.getValue().forEach(qTag::putInt);
            progTag.put(e.getKey(), qTag);
        }
        tag.put("Progress", progTag);

        ListTag chaptersTag = new ListTag();
        unlockedChapters.forEach(c -> chaptersTag.add(StringTag.valueOf(c)));
        tag.put("UnlockedChapters", chaptersTag);
        return tag;
    }

    public static QuestSavedData load(CompoundTag tag) {
        QuestSavedData data = new QuestSavedData();
        data.activeQuests.clear();
        ListTag activeTag = tag.getList("Active", Tag.TAG_STRING);
        for (int i = 0; i < activeTag.size(); i++) data.activeQuests.add(activeTag.getString(i));
        if (data.activeQuests.isEmpty() && tag.getList("Finished", Tag.TAG_STRING).isEmpty()) {
            data.activeQuests.add("main0");
        }
        ListTag finishTag = tag.getList("Finished", Tag.TAG_STRING);
        for (int i = 0; i < finishTag.size(); i++) data.finishedQuests.add(finishTag.getString(i));

        CompoundTag progTag = tag.getCompound("Progress");
        for (String qid : progTag.getAllKeys()) {
            CompoundTag qTag = progTag.getCompound(qid);
            Map<String, Integer> map = new HashMap<>();
            for (String ck : qTag.getAllKeys()) map.put(ck, qTag.getInt(ck));
            data.progress.put(qid, map);
        }

        data.unlockedChapters.clear();
        data.unlockedChapters.add("源界");
        ListTag chaptersTag = tag.getList("UnlockedChapters", Tag.TAG_STRING);
        for (int i = 0; i < chaptersTag.size(); i++) {
            String ch = chaptersTag.getString(i);
            if (!ch.isEmpty()) data.unlockedChapters.add(ch);
        }
        return data;
    }
}
