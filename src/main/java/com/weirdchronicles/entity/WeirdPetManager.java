package com.weirdchronicles.entity;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.registry.ModEntities;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages active summoned WeirdPetEntity companions for players who have equipped a soul_talisman_*.
 * Restores P0-02 pet follow & mutation visual parity (wc_mutation -> variant 1 *_by.png).
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class WeirdPetManager {
    private static final Map<UUID, UUID> ACTIVE_PETS = new ConcurrentHashMap<>();

    private WeirdPetManager() {}

    public static void despawnPlayerPet(ServerPlayer player) {
        UUID petUuid = ACTIVE_PETS.remove(player.getUUID());
        if (petUuid != null && player.getServer() != null) {
            for (ServerLevel lvl : player.getServer().getAllLevels()) {
                Entity e = lvl.getEntity(petUuid);
                if (e != null) {
                    e.discard();
                    break;
                }
            }
        }
    }

    public static void syncPlayerPet(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel sl)) return;
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            ItemStack petStack = data.getPetSlot();
            String id = PlayerAttributeService.itemId(petStack);
            if (petStack.isEmpty() || id == null || !id.startsWith("weird_chronicles:soul_talisman_")) {
                despawnPlayerPet(player);
                return;
            }
            String species = id.substring("weird_chronicles:soul_talisman_".length()) + "_pet";
            UUID curUuid = ACTIVE_PETS.get(player.getUUID());
            if (curUuid != null) {
                Entity existing = sl.getEntity(curUuid);
                if (existing instanceof WeirdPetEntity pet && pet.isAlive() && species.equals(pet.getEntityIdPath())) {
                    return;
                }
                despawnPlayerPet(player);
            }
            EntityType<?> type = ModEntities.getById(species);
            if (type == null) return;
            Entity created = type.create(sl);
            if (!(created instanceof WeirdPetEntity pet)) return;
            pet.moveTo(player.getX() + 1.2, player.getY(), player.getZ() + 1.2, player.getYRot(), 0.0f);
            pet.setOwnerUUID(player.getUUID());
            CompoundTag tag = petStack.getTag();
            if (tag != null && tag.getBoolean("wc_mutation")) {
                pet.getPersistentData().putBoolean("wc_mutation", true);
                if (pet.getAnimProfile().hasVariantTexture()) {
                    pet.setVariant(1);
                }
            }
            if (sl.addFreshEntity(pet)) {
                ACTIVE_PETS.put(player.getUUID(), pet.getUUID());
            }
        });
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) return;
        if (sp.tickCount % 40 == 0 && sp.isAlive()) {
            syncPlayerPet(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerDimChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            despawnPlayerPet(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            despawnPlayerPet(sp);
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            despawnPlayerPet(sp);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_PETS.clear();
    }
}
