package com.weirdchronicles;

import com.weirdchronicles.capability.WeirdPlayerData;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.command.WeirdCommands;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.network.ModNetwork;
import com.weirdchronicles.registry.*;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import software.bernie.geckolib.GeckoLib;

@Mod(WeirdChroniclesMod.MOD_ID)
public class WeirdChroniclesMod {
    public static final String MOD_ID = "weird_chronicles";
    public static final Logger LOGGER = LogUtils.getLogger();

    public WeirdChroniclesMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        GeckoLib.initialize();

        ModBlocks.BLOCKS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        ModEffects.EFFECTS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModFeatures.FEATURES.register(modBus);

        modBus.addListener(this::commonSetup);
        modBus.addListener(ModEntities::registerAttributes);
        modBus.addListener(this::registerCapabilities);

        MinecraftForge.EVENT_BUS.addGenericListener(Entity.class, this::attachCapabilities);
        MinecraftForge.EVENT_BUS.addListener(this::onPlayerClone);
        MinecraftForge.EVENT_BUS.addListener(this::onRegisterCommands);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        ConfigManager.loadAll();
        event.enqueueWork(ModNetwork::register);
        LOGGER.info("WeirdChronicles 1.20.1 Forge initialized.");
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.register(WeirdPlayerData.class);
    }

    private void attachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            if (!event.getObject().getCapability(WeirdPlayerDataProvider.PLAYER_DATA).isPresent()) {
                event.addCapability(new ResourceLocation(MOD_ID, "player_data"), new WeirdPlayerDataProvider());
            }
        }
    }

    private void onPlayerClone(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        event.getOriginal().getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(oldData ->
            event.getEntity().getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(newData ->
                newData.copyFrom(oldData)
            )
        );
        event.getOriginal().invalidateCaps();
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        WeirdCommands.register(event.getDispatcher());
    }
}
