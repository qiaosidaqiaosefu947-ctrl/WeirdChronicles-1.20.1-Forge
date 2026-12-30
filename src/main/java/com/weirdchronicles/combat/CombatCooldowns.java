package com.weirdchronicles.combat;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Clean cooldown, periodic counter, and server-tick delayed task scheduler.
 * Cooldowns use wall-clock epoch milliseconds and synchronize with WeirdPlayerData NBT
 * so active cooldowns persist across logout and server restarts.
 * Static task/cooldown state is explicitly cleared on server stop so single-player worlds never leak tasks.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class CombatCooldowns {
    private static final Map<UUID, Map<String, Long>> COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, Integer>> COUNTERS = new ConcurrentHashMap<>();
    private static final List<ScheduledTask> TASKS = new ArrayList<>();
    private static long serverTicks = 0L;

    private record ScheduledTask(long runAtTick, Runnable action) {}

    private CombatCooldowns() {}

    public static void clearAllRuntimeState() {
        synchronized (TASKS) {
            TASKS.clear();
        }
        COOLDOWNS.clear();
        COUNTERS.clear();
        serverTicks = 0L;
    }

    public static int getPendingTaskCount() {
        synchronized (TASKS) {
            return TASKS.size();
        }
    }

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
    public static void onServerStopping(ServerStoppingEvent event) {
        clearAllRuntimeState();
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        clearAllRuntimeState();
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
