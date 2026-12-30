#!/usr/bin/env python3
"""
M17 Round-2 Audit Fixes:
1. #08 ArtifactEffectRegistry.java: corpse_talisman zombie_qing binds ownerUUID
2. #12 PetSkillRegistry.java: peach_fairy rattan_gg binds ownerUUID + define isHostileAoETarget + apply to AoE skills
3. #17 ArtifactEffectRegistry.java: tiger_bone shield = Math.max(0.0, player.getMaxHealth() - 2.0)
4. #26 Bind weird_chronicles:chests/ruin_chest in .nbt chest BlockEntities AND DimensionStructureService.java
5. #21 QuestService.java: send OpenGuiPacket.talkScreen on quest completion
6. #19 CombatCooldowns <-> WeirdPlayerData NBT sync (wall-clock epoch ms),
       WeirdProjectileEntity AoE remove_effect + exclude owned WeirdPetEntity + maxHealth - 10 + fix customDamage NBT,
       WorldGameplayEventHandler firecracker compatible with Items.FIREWORK_ROCKET
"""
import gzip
import io
import os
import struct
from pathlib import Path

ROOT = Path("/working_dir/c_21ea969abea0a864/artifacts/file_generation/ttl=63d/intermediate/WeirdChronicles-1.20.1-Forge-Port")


# ============================================================
# Minimal lossless Big-Endian Java NBT Reader / Writer
# ============================================================
TAG_END = 0
TAG_BYTE = 1
TAG_SHORT = 2
TAG_INT = 3
TAG_LONG = 4
TAG_FLOAT = 5
TAG_DOUBLE = 6
TAG_BYTE_ARRAY = 7
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10
TAG_INT_ARRAY = 11
TAG_LONG_ARRAY = 12


def _read_str(buf: io.BytesIO) -> str:
    n = struct.unpack(">H", buf.read(2))[0]
    return buf.read(n).decode("utf-8")


def _write_str(buf: io.BytesIO, s: str) -> None:
    b = s.encode("utf-8")
    buf.write(struct.pack(">H", len(b)))
    buf.write(b)


def _read_payload(buf: io.BytesIO, tid: int):
    if tid == TAG_BYTE:
        return struct.unpack(">b", buf.read(1))[0]
    if tid == TAG_SHORT:
        return struct.unpack(">h", buf.read(2))[0]
    if tid == TAG_INT:
        return struct.unpack(">i", buf.read(4))[0]
    if tid == TAG_LONG:
        return struct.unpack(">q", buf.read(8))[0]
    if tid == TAG_FLOAT:
        return struct.unpack(">f", buf.read(4))[0]
    if tid == TAG_DOUBLE:
        return struct.unpack(">d", buf.read(8))[0]
    if tid == TAG_BYTE_ARRAY:
        n = struct.unpack(">i", buf.read(4))[0]
        return buf.read(n)
    if tid == TAG_STRING:
        return _read_str(buf)
    if tid == TAG_LIST:
        elem_tid = struct.unpack(">B", buf.read(1))[0]
        n = struct.unpack(">i", buf.read(4))[0]
        return (elem_tid, [_read_payload(buf, elem_tid) for _ in range(n)])
    if tid == TAG_COMPOUND:
        items = []
        while True:
            ctid = struct.unpack(">B", buf.read(1))[0]
            if ctid == TAG_END:
                break
            cname = _read_str(buf)
            items.append((cname, ctid, _read_payload(buf, ctid)))
        return items
    if tid == TAG_INT_ARRAY:
        n = struct.unpack(">i", buf.read(4))[0]
        return list(struct.unpack(f">{n}i", buf.read(4 * n)))
    if tid == TAG_LONG_ARRAY:
        n = struct.unpack(">i", buf.read(4))[0]
        return list(struct.unpack(f">{n}q", buf.read(8 * n)))
    raise ValueError(f"Unknown NBT tag {tid}")


def _write_payload(buf: io.BytesIO, tid: int, val) -> None:
    if tid == TAG_BYTE:
        buf.write(struct.pack(">b", val))
    elif tid == TAG_SHORT:
        buf.write(struct.pack(">h", val))
    elif tid == TAG_INT:
        buf.write(struct.pack(">i", val))
    elif tid == TAG_LONG:
        buf.write(struct.pack(">q", val))
    elif tid == TAG_FLOAT:
        buf.write(struct.pack(">f", val))
    elif tid == TAG_DOUBLE:
        buf.write(struct.pack(">d", val))
    elif tid == TAG_BYTE_ARRAY:
        buf.write(struct.pack(">i", len(val)))
        buf.write(val)
    elif tid == TAG_STRING:
        _write_str(buf, val)
    elif tid == TAG_LIST:
        elem_tid, elems = val
        buf.write(struct.pack(">Bi", elem_tid, len(elems)))
        for e in elems:
            _write_payload(buf, elem_tid, e)
    elif tid == TAG_COMPOUND:
        for cname, ctid, cval in val:
            buf.write(struct.pack(">B", ctid))
            _write_str(buf, cname)
            _write_payload(buf, ctid, cval)
        buf.write(b"\x00")
    elif tid == TAG_INT_ARRAY:
        buf.write(struct.pack(">i", len(val)))
        if val:
            buf.write(struct.pack(f">{len(val)}i", *val))
    elif tid == TAG_LONG_ARRAY:
        buf.write(struct.pack(">i", len(val)))
        if val:
            buf.write(struct.pack(f">{len(val)}q", *val))
    else:
        raise ValueError(f"Unknown NBT tag {tid}")


def read_nbt_gz(path: Path):
    with gzip.open(path, "rb") as f:
        raw = f.read()
    buf = io.BytesIO(raw)
    root_tid = struct.unpack(">B", buf.read(1))[0]
    assert root_tid == TAG_COMPOUND
    root_name = _read_str(buf)
    payload = _read_payload(buf, TAG_COMPOUND)
    assert buf.tell() == len(raw), f"Trailing bytes in {path}"
    return root_name, payload


def write_nbt_gz(path: Path, root_name: str, payload) -> None:
    buf = io.BytesIO()
    buf.write(struct.pack(">B", TAG_COMPOUND))
    _write_str(buf, root_name)
    _write_payload(buf, TAG_COMPOUND, payload)
    with gzip.open(path, "wb") as f:
        f.write(buf.getvalue())


def compound_get(comp, key):
    for k, tid, v in comp:
        if k == key:
            return tid, v
    return None


def compound_set(comp, key, tid, val):
    for i, (k, _, _) in enumerate(comp):
        if k == key:
            comp[i] = (key, tid, val)
            return
    comp.append((key, tid, val))


def patch_structure_chests():
    struct_dir = ROOT / "src/main/resources/data/weird_chronicles/structures"
    patched_files = 0
    patched_chests = 0
    for p in sorted(struct_dir.glob("*.nbt")):
        root_name, root = read_nbt_gz(p)
        pal_entry = compound_get(root, "palette")
        blk_entry = compound_get(root, "blocks")
        if not pal_entry or not blk_entry:
            continue
        _, pal_list = pal_entry[1]
        chest_states = set()
        for idx, state_comp in enumerate(pal_list):
            name_entry = compound_get(state_comp, "Name")
            if name_entry and name_entry[1] == "minecraft:chest":
                chest_states.add(idx)
        if not chest_states:
            continue

        _, blk_list = blk_entry[1]
        changed_here = 0
        for bcomp in blk_list:
            st = compound_get(bcomp, "state")
            if not st or st[1] not in chest_states:
                continue
            nbt_entry = compound_get(bcomp, "nbt")
            if nbt_entry is None:
                nbt_comp = [
                    ("id", TAG_STRING, "minecraft:chest"),
                    ("LootTable", TAG_STRING, "weird_chronicles:chests/ruin_chest"),
                ]
                compound_set(bcomp, "nbt", TAG_COMPOUND, nbt_comp)
                changed_here += 1
            else:
                nbt_comp = nbt_entry[1]
                items_entry = compound_get(nbt_comp, "Items")
                has_items = items_entry is not None and len(items_entry[1][1]) > 0
                lt_entry = compound_get(nbt_comp, "LootTable")
                if not has_items and (lt_entry is None or not lt_entry[1]):
                    if compound_get(nbt_comp, "id") is None:
                        compound_set(nbt_comp, "id", TAG_STRING, "minecraft:chest")
                    compound_set(nbt_comp, "LootTable", TAG_STRING, "weird_chronicles:chests/ruin_chest")
                    changed_here += 1

        if changed_here > 0:
            write_nbt_gz(p, root_name, root)
            # Round-trip verify immediately
            _, verify_root = read_nbt_gz(p)
            _, v_blks = compound_get(verify_root, "blocks")[1]
            verified_chests = sum(
                1 for b in v_blks
                if compound_get(b, "nbt")
                and compound_get(compound_get(b, "nbt")[1], "LootTable")
                and compound_get(compound_get(b, "nbt")[1], "LootTable")[1] == "weird_chronicles:chests/ruin_chest"
            )
            print(f"  [NBT] {p.name}: bound {changed_here} chest(s) (verified={verified_chests})")
            patched_files += 1
            patched_chests += changed_here
    print(f"[#26 NBT] Patched {patched_chests} chests across {patched_files} .nbt files")


def replace_once(path: Path, old: str, new: str, label: str):
    txt = path.read_text(encoding="utf-8")
    if new in txt and old not in txt:
        print(f"  [SKIP-ALREADY] {label} ({path.name})")
        return
    if old not in txt:
        raise RuntimeError(f"Anchor not found for {label} in {path}")
    assert txt.count(old) == 1, f"Multiple anchors for {label} in {path}"
    path.write_text(txt.replace(old, new, 1), encoding="utf-8")
    print(f"  [OK] {label} ({path.name})")


def patch_java_files():
    # 1. #17 & #08: ArtifactEffectRegistry.java
    art = ROOT / "src/main/java/com/weirdchronicles/combat/ArtifactEffectRegistry.java"
    replace_once(
        art,
        """        // Tiger Bone: 60s CD, grants half max-HP temporary shield for 3*count seconds
        HURT_PRE_EFFECTS.put("weird_chronicles:tiger_bone", (player, data, dmg, count) -> {
            String key = "weird_chronicles:tiger_bone";
            if (CombatCooldowns.isCooling(player.getUUID(), key)) return;
            CombatCooldowns.setCooldownSeconds(player.getUUID(), key, 60);
            double shieldGain = Math.max(2.0, player.getMaxHealth() / 2.0);""",
        """        // Tiger Bone: 60s CD, grants (maxHP - 2) temporary shield for 3*count seconds
        HURT_PRE_EFFECTS.put("weird_chronicles:tiger_bone", (player, data, dmg, count) -> {
            String key = "weird_chronicles:tiger_bone";
            if (CombatCooldowns.isCooling(player.getUUID(), key)) return;
            CombatCooldowns.setCooldownSeconds(player.getUUID(), key, 60);
            double shieldGain = Math.max(0.0, player.getMaxHealth() - 2.0);""",
        "#17 tiger_bone shield",
    )
    replace_once(
        art,
        """                    if (summoned instanceof LivingEntity living) {
                        living.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
                        var hpAttr = living.getAttribute(Attributes.MAX_HEALTH);
                        if (hpAttr != null) hpAttr.setBaseValue(player.getMaxHealth() * 5.0);
                        living.setHealth(living.getMaxHealth());
                        sl.addFreshEntity(living);
                    }""",
        """                    if (summoned instanceof LivingEntity living) {
                        living.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
                        var hpAttr = living.getAttribute(Attributes.MAX_HEALTH);
                        if (hpAttr != null) hpAttr.setBaseValue(player.getMaxHealth() * 5.0);
                        living.setHealth(living.getMaxHealth());
                        if (living instanceof WeirdMonsterEntity wm) {
                            wm.setOwnerUUID(player.getUUID());
                        }
                        sl.addFreshEntity(living);
                    }""",
        "#08 corpse_talisman ownerUUID",
    )

    # 2. #12: PetSkillRegistry.java
    pet = ROOT / "src/main/java/com/weirdchronicles/combat/PetSkillRegistry.java"
    replace_once(
        pet,
        """                        var atk = living.getAttribute(Attributes.ATTACK_DAMAGE);
                        if (atk != null) atk.setBaseValue(Math.max(1.0, d.getCachedBonusDamage() * new double[]{0.3, 0.4, 0.5}[idx]));
                        sl.addFreshEntity(living);""",
        """                        var atk = living.getAttribute(Attributes.ATTACK_DAMAGE);
                        if (atk != null) atk.setBaseValue(Math.max(1.0, d.getCachedBonusDamage() * new double[]{0.3, 0.4, 0.5}[idx]));
                        if (living instanceof WeirdMonsterEntity wm) {
                            wm.setOwnerUUID(p.getUUID());
                        }
                        sl.addFreshEntity(living);""",
        "#12 peach_fairy rattan_gg ownerUUID",
    )
    replace_once(
        pet,
        """                AABB box = p.getBoundingBox().inflate(8.0);
                for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive())) {""",
        """                AABB box = p.getBoundingBox().inflate(8.0);
                for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileAoETarget(p, e) && e.isAlive())) {""",
        "#12 chain_iron_beast AoE friendly filter",
    )
    replace_once(
        pet,
        """                        sl.sendParticles(ParticleTypes.SMOKE, center.x, center.y + 0.5, center.z, 12, 1.5, 0.3, 1.5, 0.02);
                        for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive())) {""",
        """                        sl.sendParticles(ParticleTypes.SMOKE, center.x, center.y + 0.5, center.z, 12, 1.5, 0.3, 1.5, 0.02);
                        for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileAoETarget(p, e) && e.isAlive())) {""",
        "#12 drought_demon AoE friendly filter",
    )
    replace_once(
        pet,
        """    private PetSkillRegistry() {}

    private static int highTierIndex(ItemStack petStack) {""",
        """    private PetSkillRegistry() {}

    private static boolean isHostileAoETarget(ServerPlayer owner, LivingEntity e) {
        if (e == null || e == owner) return false;
        if (owner.isAlliedTo(e)) return false;
        if (e instanceof WeirdNpcEntity || e instanceof WeirdUtilityEntity) return false;
        if (e instanceof WeirdPetEntity pet && owner.getUUID().equals(pet.getOwnerUUID())) return false;
        if (e instanceof WeirdMonsterEntity mob && owner.getUUID().equals(mob.getOwnerUUID())) return false;
        return true;
    }

    private static int highTierIndex(ItemStack petStack) {""",
        "#12 define isHostileAoETarget",
    )

    # 3. #26: DimensionStructureService.java
    dss = ROOT / "src/main/java/com/weirdchronicles/dimension/DimensionStructureService.java"
    replace_once(
        dss,
        """import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;""",
        """import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.ChestBlockEntity;""",
        "#26 DimensionStructureService imports",
    )
    replace_once(
        dss,
        """public class DimensionStructureService {

    public static void ensureDimensionStructures(ServerLevel level, String dimKeyName) {""",
        """public class DimensionStructureService {
    private static final ResourceLocation RUIN_CHEST_LOOT = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "chests/ruin_chest");

    public static void ensureDimensionStructures(ServerLevel level, String dimKeyName) {""",
        "#26 RUIN_CHEST_LOOT constant",
    )
    replace_once(
        dss,
        """        opt.get().placeInWorld(level, origin, origin, settings, level.random, 2);
    }""",
        """        StructureTemplate template = opt.get();
        template.placeInWorld(level, origin, origin, settings, level.random, 2);
        Vec3i size = template.getSize();
        for (BlockPos pos : BlockPos.betweenClosed(origin, origin.offset(Math.max(0, size.getX() - 1), Math.max(0, size.getY() - 1), Math.max(0, size.getZ() - 1)))) {
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.isEmpty()) {
                chest.setLootTable(RUIN_CHEST_LOOT, level.random.nextLong());
            }
        }
    }""",
        "#26 bind ruin_chest on structure placement",
    )

    # 4. #21: QuestService.java
    qs = ROOT / "src/main/java/com/weirdchronicles/quest/QuestService.java"
    replace_once(
        qs,
        """import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;""",
        """import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.network.OpenGuiPacket;""",
        "#21 QuestService imports",
    )
    replace_once(
        qs,
        """            for (String msg : def.message()) {
                triggerPlayer.sendSystemMessage(Component.literal("§e[怪异录] §r" + msg));
            }""",
        """            if (def.message() != null && !def.message().isEmpty()) {
                for (String msg : def.message()) {
                    triggerPlayer.sendSystemMessage(Component.literal("§e[怪异录] §r" + msg));
                }
                ModNetwork.sendToPlayer(OpenGuiPacket.talkScreen(def.title(), def.message()), triggerPlayer);
            }""",
        "#21 QuestService OpenGuiPacket.talkScreen",
    )

    # 5. #19a: WeirdPlayerData.java + CombatCooldowns.java
    wpd = ROOT / "src/main/java/com/weirdchronicles/capability/WeirdPlayerData.java"
    replace_once(
        wpd,
        """    public void setPersistedCooldown(String key, long expireTick) { persistedCooldowns.put(key, expireTick); }
    public long getPersistedCooldown(String key) { return persistedCooldowns.getOrDefault(key, 0L); }""",
        """    public void setPersistedCooldown(String key, long expireMs) { persistedCooldowns.put(key, expireMs); }
    public long getPersistedCooldown(String key) { return persistedCooldowns.getOrDefault(key, 0L); }
    public Map<String, Long> getPersistedCooldowns() { return Collections.unmodifiableMap(persistedCooldowns); }
    public void replacePersistedCooldowns(Map<String, Long> active) {
        persistedCooldowns.clear();
        if (active != null) persistedCooldowns.putAll(active);
    }""",
        "#19 WeirdPlayerData cooldown getters/replace",
    )

    cc = ROOT / "src/main/java/com/weirdchronicles/combat/CombatCooldowns.java"
    cc.write_text("""package com.weirdchronicles.combat;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Clean cooldown, periodic counter, and server-tick delayed task scheduler.
 * Cooldowns use wall-clock epoch milliseconds and synchronize with WeirdPlayerData NBT
 * so active cooldowns persist across logout and server restarts.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class CombatCooldowns {
    private static final Map<UUID, Map<String, Long>> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, Integer>> COUNTERS = new ConcurrentHashMap<>();
    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static long serverTicks = 0L;

    private record ScheduledTask(long runAtTick, Runnable action) {}

    private CombatCooldowns() {}

    public static boolean isCooling(UUID playerId, String key) {
        long now = System.currentTimeMillis();
        long until = COOLDOWNS.getOrDefault(playerId, Collections.emptyMap()).getOrDefault(key, 0L);
        return until > now;
    }

    public static void setCooldownSeconds(UUID playerId, String key, int seconds) {
        long expireMs = System.currentTimeMillis() + Math.max(0, seconds) * 1000L;
        COOLDOWNS.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
            .put(key, expireMs);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            ServerPlayer sp = server.getPlayerList().getPlayer(playerId);
            if (sp != null) {
                sp.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                    .ifPresent(data -> data.setPersistedCooldown(key, expireMs));
            }
        }
    }

    public static int incrementCounter(UUID playerId, String key) {
        Map<String, Integer> map = COUNTERS.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>());
        int next = map.getOrDefault(key, 0) + 1;
        map.put(key, next);
        return next;
    }

    public static void resetCounter(UUID playerId, String key) {
        Map<String, Integer> map = COUNTERS.get(playerId);
        if (map != null) map.remove(key);
    }

    public static void schedule(int delayTicks, Runnable action) {
        synchronized (TASKS) {
            TASKS.add(new ScheduledTask(serverTicks + Math.max(1, delayTicks), action));
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        serverTicks++;
        List<Runnable> due = null;
        synchronized (TASKS) {
            Iterator<ScheduledTask> it = TASKS.iterator();
            while (it.hasNext()) {
                ScheduledTask t = it.next();
                if (t.runAtTick <= serverTicks) {
                    if (due == null) due = new ArrayList<>();
                    due.add(t.action);
                    it.remove();
                }
            }
        }
        if (due != null) {
            for (Runnable r : due) {
                try {
                    r.run();
                } catch (Exception e) {
                    WeirdChroniclesMod.LOGGER.error("Scheduled combat task failed", e);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        long now = System.currentTimeMillis();
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            Map<String, Long> active = new ConcurrentHashMap<>();
            for (Map.Entry<String, Long> e : data.getPersistedCooldowns().entrySet()) {
                if (e.getValue() > now) {
                    active.put(e.getKey(), e.getValue());
                }
            }
            if (!active.isEmpty()) {
                COOLDOWNS.put(player.getUUID(), active);
            }
            data.replacePersistedCooldowns(active);
        });
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        Map<String, Long> map = COOLDOWNS.remove(id);
        COUNTERS.remove(id);
        if (event.getEntity() instanceof ServerPlayer player) {
            long now = System.currentTimeMillis();
            Map<String, Long> active = new HashMap<>();
            if (map != null) {
                for (Map.Entry<String, Long> e : map.entrySet()) {
                    if (e.getValue() > now) {
                        active.put(e.getKey(), e.getValue());
                    }
                }
            }
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA)
                .ifPresent(data -> data.replacePersistedCooldowns(active));
        }
    }
}
""", encoding="utf-8")
    print("  [OK] #19 CombatCooldowns <-> WeirdPlayerData NBT persistence (CombatCooldowns.java)")

    # 6. #19b: WeirdProjectileEntity.java
    wpe = ROOT / "src/main/java/com/weirdchronicles/entity/WeirdProjectileEntity.java"
    replace_once(
        wpe,
        """import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;""",
        """import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;""",
        "#19 WeirdProjectileEntity MobEffectCategory import",
    )
    replace_once(
        wpe,
        """import java.util.Map;""",
        """import java.util.ArrayList;
import java.util.List;
import java.util.Map;""",
        "#19 WeirdProjectileEntity List/ArrayList imports",
    )
    replace_once(
        wpe,
        """        // 2. Soul Talisman capture (soul_talisman)
        if ("weird_chronicles:soul_talisman".equals(ptype) && result.getEntity() instanceof LivingEntity target) {
            ResourceLocation tKey = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
            if (tKey == null || !tKey.getPath().endsWith("_pet")) {
                if (this.getOwner() instanceof ServerPlayer sp) {
                    sp.sendSystemMessage(Component.literal("§c该生物非魂兽无法捕捉!"));
                }
                return;
            }
            if (sl.random.nextInt(100) < 20) {
                String baseName = tKey.getPath().replace("_pet", "");
                Item talisman = ForgeRegistries.ITEMS.getValue(new ResourceLocation("weird_chronicles", "soul_talisman_" + baseName));
                if (talisman != null && talisman != Items.AIR) {
                    ItemStack drop = new ItemStack(talisman, 1);
                    int rankIdx = Math.max(1, Math.min(6, (int) (target.getMaxHealth() / 10.0f)));""",
        """        // 2. Soul Talisman capture (soul_talisman)
        if ("weird_chronicles:soul_talisman".equals(ptype) && result.getEntity() instanceof LivingEntity target) {
            ResourceLocation tKey = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
            if (tKey == null || !tKey.getPath().endsWith("_pet")) {
                if (this.getOwner() instanceof ServerPlayer sp) {
                    sp.sendSystemMessage(Component.literal("§c该生物非魂兽无法捕捉!"));
                }
                return;
            }
            if (target instanceof WeirdPetEntity pet && pet.getOwnerUUID() != null) {
                return;
            }
            if (sl.random.nextInt(100) < 20) {
                String baseName = tKey.getPath().replace("_pet", "");
                Item talisman = ForgeRegistries.ITEMS.getValue(new ResourceLocation("weird_chronicles", "soul_talisman_" + baseName));
                if (talisman != null && talisman != Items.AIR) {
                    ItemStack drop = new ItemStack(talisman, 1);
                    int rankIdx = Math.max(1, Math.min(6, (int) (target.getMaxHealth() - 10.0f)));""",
        "#19 soul_talisman exclude owned pet + maxHealth - 10",
    )
    replace_once(
        wpe,
        """                JsonObject effObj = projCfg.has("effect") && projCfg.get("effect").isJsonObject() ? projCfg.getAsJsonObject("effect") : null;
                Entity owner = this.getOwner();
                for (int sec = 0; sec <= age; sec++) {
                    CombatCooldowns.schedule(sec * 20 + 1, () -> {
                        AABB box = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
                        sl.sendParticles(ParticleTypes.ENCHANT, pos.x, pos.y + 0.5, pos.z, 12, radius * 0.4, 0.3, radius * 0.4, 0.02);
                        for (LivingEntity ent : sl.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                            if (aoeDmg > 0 && ent != owner) {
                                ent.hurt(sl.damageSources().indirectMagic(this, owner), aoeDmg);
                            }
                            if (effObj != null) {
                                for (Map.Entry<String, JsonElement> e : effObj.entrySet()) {
                                    MobEffect me = ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(e.getKey()));
                                    if (me != null && e.getValue().isJsonArray()) {
                                        JsonArray ea = e.getValue().getAsJsonArray();
                                        int durSec = ea.size() > 0 ? ea.get(0).getAsInt() : 5;
                                        int amp = ea.size() > 1 ? ea.get(1).getAsInt() : 0;
                                        ent.addEffect(new MobEffectInstance(me, durSec * 20, amp));
                                    }
                                }
                            }
                        }
                    });
                }""",
        """                JsonObject effObj = projCfg.has("effect") && projCfg.get("effect").isJsonObject() ? projCfg.getAsJsonObject("effect") : null;
                JsonArray removeArr = projCfg.has("remove_effect") && projCfg.get("remove_effect").isJsonArray() ? projCfg.getAsJsonArray("remove_effect") : null;
                Entity owner = this.getOwner();
                for (int sec = 0; sec <= age; sec++) {
                    CombatCooldowns.schedule(sec * 20 + 1, () -> {
                        AABB box = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
                        sl.sendParticles(ParticleTypes.ENCHANT, pos.x, pos.y + 0.5, pos.z, 12, radius * 0.4, 0.3, radius * 0.4, 0.02);
                        for (LivingEntity ent : sl.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                            if (aoeDmg > 0 && ent != owner) {
                                ent.hurt(sl.damageSources().indirectMagic(this, owner), aoeDmg);
                            }
                            if (effObj != null) {
                                for (Map.Entry<String, JsonElement> e : effObj.entrySet()) {
                                    MobEffect me = ForgeRegistries.MOB_EFFECTS.getValue(new ResourceLocation(e.getKey()));
                                    if (me != null && e.getValue().isJsonArray()) {
                                        JsonArray ea = e.getValue().getAsJsonArray();
                                        int durSec = ea.size() > 0 ? ea.get(0).getAsInt() : 5;
                                        int amp = ea.size() > 1 ? ea.get(1).getAsInt() : 0;
                                        ent.addEffect(new MobEffectInstance(me, durSec * 20, amp));
                                    }
                                }
                            }
                            if (removeArr != null && removeArr.size() > 0) {
                                removeConfiguredEffects(ent, removeArr);
                            }
                        }
                    });
                }""",
        "#19 WeirdProjectileEntity AoE remove_effect",
    )
    replace_once(
        wpe,
        """    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("SourceItemId", this.sourceItemId == null ? "" : this.sourceItemId);
        tag.putFloat("BaseDamage", this.baseDamage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SourceItemId")) this.sourceItemId = tag.getString("SourceItemId");
        if (tag.contains("BaseDamage")) this.baseDamage = tag.getFloat("BaseDamage");
    }""",
        """    private static void removeConfiguredEffects(LivingEntity ent, JsonArray removeArr) {
        boolean purgeHarmful = false;
        for (JsonElement el : removeArr) {
            if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
                purgeHarmful = true;
            } else if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
                String name = el.getAsString();
                MobEffect me = ForgeRegistries.MOB_EFFECTS.getValue(
                    new ResourceLocation(name.contains(":") ? name : "minecraft:" + name)
                );
                if (me != null) {
                    ent.removeEffect(me);
                }
            }
        }
        if (purgeHarmful) {
            List<MobEffect> toRemove = new ArrayList<>();
            for (MobEffectInstance inst : ent.getActiveEffects()) {
                if (inst.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                    toRemove.add(inst.getEffect());
                }
            }
            for (MobEffect me : toRemove) {
                ent.removeEffect(me);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("SourceItemId", this.sourceItemId == null ? "" : this.sourceItemId);
        tag.putFloat("CustomDamage", this.customDamage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SourceItemId")) this.sourceItemId = tag.getString("SourceItemId");
        if (tag.contains("CustomDamage")) this.customDamage = tag.getFloat("CustomDamage");
    }""",
        "#19 WeirdProjectileEntity removeConfiguredEffects + customDamage NBT fix",
    )

    # 7. #19c: WorldGameplayEventHandler.java
    wgeh = ROOT / "src/main/java/com/weirdchronicles/combat/WorldGameplayEventHandler.java"
    replace_once(
        wgeh,
        """import net.minecraft.world.item.ItemStack;""",
        """import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;""",
        "#19 WorldGameplayEventHandler Items import",
    )
    replace_once(
        wgeh,
        """        ResourceLocation key = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
        if (key != null && "weird_chronicles:weird_chronicles_firecracker".equals(key.toString())) {""",
        """        ResourceLocation key = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
        boolean isFirecracker = event.getItemStack().is(Items.FIREWORK_ROCKET)
                || (key != null && "weird_chronicles:weird_chronicles_firecracker".equals(key.toString()));
        if (isFirecracker) {""",
        "#19 firecracker also accepts Items.FIREWORK_ROCKET",
    )


if __name__ == "__main__":
    print("=== Applying M17 Round-2 Audit Fixes ===")
    patch_structure_chests()
    patch_java_files()
    print("=== M17 Done ===")
