package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.registry.ModBlockEntities;
import com.weirdchronicles.registry.ModEntities;
import com.weirdchronicles.registry.ModItems;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            List<RegistryObject<Item>> bows = List.of(
                ModItems.HUNTER_BOW,
                ModItems.TUNGSTEN_STEEL_BOW,
                ModItems.HEROIC_BOW,
                ModItems.BLACK_IRON_BOW,
                ModItems.SEAL_DEMON_BOW,
                ModItems.WRONG_SOUL_BOW,
                ModItems.REBIRTH_BOW
            );
            ResourceLocation pullProp = new ResourceLocation("pull");
            ResourceLocation pullingProp = new ResourceLocation("pulling");
            for (RegistryObject<Item> bowObj : bows) {
                Item bow = bowObj.get();
                ItemProperties.register(bow, pullProp, (stack, level, entity, seed) -> {
                    if (entity == null) return 0.0F;
                    return entity.getUseItem() != stack ? 0.0F : (float) (stack.getUseDuration() - entity.getUseItemRemainingTicks()) / 20.0F;
                });
                ItemProperties.register(bow, pullingProp, (stack, level, entity, seed) ->
                        entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F);
            }
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.WEIRD_GEO_BLOCK_ENTITY.get(), WeirdGeoBlockRenderer::new);
        event.registerEntityRenderer(ModEntities.A_SONG.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BAMBOO_GHOST.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BAMBOO_GHOST_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BEGGAR.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BLACK_FOX.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BLACK_MINISTER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BOAR.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BOAR_KING.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BOAR_KING_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.BRANCHES.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.CHAIN_IRON_BEAST.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.CHAIN_IRON_BEAST_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.CHAIN_IRON_MAN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.CHAIN_KNOCKBACK_ROAR.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0f, true));
        event.registerEntityRenderer(ModEntities.COMMON_ARROW.get(), WeirdProjectileGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.COMMON_BENCH.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.COMMON_PROJECTILE.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0f, true));
        event.registerEntityRenderer(ModEntities.COW_HEAD_MAN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DEAD_TIGER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DEMON.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DEMON_SCORPION.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DEMON_SPIDER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DEMON_TREE_SPIRIT.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DISASTER_FOX.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DISASTER_FOX_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DISASTER_FOX_SWORD_EFFECT.get(), WeirdProjectileGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DROUGHT_DEMON.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DROUGHT_DEMON_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.DROUGHT_DEMON_SKILL.get(), WeirdProjectileGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.EVIL_SLAVE.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.EVIL_SWORDER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.EVIL_SWORDER_KNOCKBACK_ROAR.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0f, true));
        event.registerEntityRenderer(ModEntities.EVIL_SWORDER_SWORD.get(), WeirdProjectileGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.FAN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.GHOST.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.GHOST_RED.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.GOAT.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.GOBLIN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.GREED_GHOST.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.GRIZZLY.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.HORSE_HEAD_MAN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.HUNTER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ISLAND_MASTER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ISLANDER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.JACKALS_AND_WOLVES.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.JADE_ENDER_DRAGON.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.KNOCKBACK_ROAR.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0f, true));
        event.registerEntityRenderer(ModEntities.LIZARD.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_BEAR.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.MENGPO.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.METEOR_WITHER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.MOUNTAIN_BANDIT.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.NIANSHOW.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.NIANSHOW_JN.get(), WeirdProjectileGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.NIANSHOW_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.PEACH_FAIRY.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.PEACH_FAIRY_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.PHEASANT.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.PHEASANT_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.POACHER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.PRISON_WOLF.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.PYTHON.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.RATTAN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.RATTAN_GG.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.RED_FOX.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.RED_TIGER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.RED_TIGER_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SCARECROW.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SECRET_WOMAN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SOUL_FIRE.get(), WeirdProjectileGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SPECTER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SQUIRREL.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.STELE_SPIRIT.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_IDIOT.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_LION.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_RHINOCEROS.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_RHINOCEROS_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_SOUL.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_SOUL_KNOCKBACK_ROAR.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0f, true));
        event.registerEntityRenderer(ModEntities.SWORD_SPARROW.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_SPARROW_EFFECT.get(), WeirdProjectileGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_SPARROW_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORD_TIGER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORDER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORDER_EFFECT.get(), WeirdProjectileGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.SWORDER_KNOCKBACK_ROAR.get(), ctx -> new ThrownItemRenderer<>(ctx, 1.0f, true));
        event.registerEntityRenderer(ModEntities.SWORDER_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.TAOIST_LIN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.TELEPORT_STONE.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.TORTOISE.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.UANG.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.VIPER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.WAITER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.WEIRD_TRAVELER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.WHITE_MINISTER.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZHONGKUI.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZHONGKUI_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZHONGKUI_S.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZOMBIE_GREEN.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZOMBIE_QING.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZOMBIE_QING_PET.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZOMBIE_RED.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZOMBIE_WHITE.get(), WeirdGeoRenderer::new);
        event.registerEntityRenderer(ModEntities.ZOMBIE_WORM.get(), WeirdGeoRenderer::new);
    }
}
