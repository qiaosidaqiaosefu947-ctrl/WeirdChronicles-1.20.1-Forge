package com.weirdchronicles.registry;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.block.WeirdGeoBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, WeirdChroniclesMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<WeirdGeoBlockEntity>> WEIRD_GEO_BLOCK_ENTITY =
        BLOCK_ENTITIES.register("weird_geo_block", () ->
            BlockEntityType.Builder.of(
                WeirdGeoBlockEntity::new,
                ModBlocks.BOSS_ALTAR_GLOOMY.get(),
                ModBlocks.DARK_SOUL_ORE.get(),
                ModBlocks.REBIRTH_ORE.get(),
                ModBlocks.SOUL_LANTERN_BLUE.get(),
                ModBlocks.SOUL_LANTERN_GREEN.get(),
                ModBlocks.SOUL_LANTERN_ORANGE.get(),
                ModBlocks.SOUL_LANTERN_PURPLE.get(),
                ModBlocks.SOUL_LANTERN_RED.get(),
                ModBlocks.SOUL_LANTERN_YELLOW.get(),
                ModBlocks.STATUE_10.get(),
                ModBlocks.STATUE_11.get(),
                ModBlocks.STATUE_12.get(),
                ModBlocks.STATUE_13.get(),
                ModBlocks.STATUE_14.get(),
                ModBlocks.STATUE_15.get(),
                ModBlocks.STATUE_16.get(),
                ModBlocks.STATUE_17.get(),
                ModBlocks.STATUE_18.get(),
                ModBlocks.STATUE_19.get(),
                ModBlocks.STATUE_2.get(),
                ModBlocks.STATUE_20.get(),
                ModBlocks.STATUE_21.get(),
                ModBlocks.STATUE_22.get(),
                ModBlocks.STATUE_23.get(),
                ModBlocks.STATUE_24.get(),
                ModBlocks.STATUE_25.get(),
                ModBlocks.STATUE_26.get(),
                ModBlocks.STATUE_27.get(),
                ModBlocks.STATUE_28.get(),
                ModBlocks.STATUE_29.get(),
                ModBlocks.STATUE_3.get(),
                ModBlocks.STATUE_30.get(),
                ModBlocks.STATUE_31.get(),
                ModBlocks.STATUE_4.get(),
                ModBlocks.STATUE_5.get(),
                ModBlocks.STATUE_6.get(),
                ModBlocks.STATUE_7.get(),
                ModBlocks.STATUE_8.get(),
                ModBlocks.STATUE_9.get(),
                ModBlocks.TOMBSTONE_STONE.get(),
                ModBlocks.TOMBSTONE_WOOD.get(),
                ModBlocks.WEIRD_CHRONICLES_BOSS_ALTAR_BOAR.get(),
                ModBlocks.WEIRD_CHRONICLES_BOSS_ALTAR_SWORDER.get(),
                ModBlocks.WEIRD_CHRONICLES_CUP_0.get(),
                ModBlocks.WEIRD_CHRONICLES_FIRECRACKER.get(),
                ModBlocks.WEIRD_CHRONICLES_INCREASE_TABLE.get(),
                ModBlocks.WEIRD_CHRONICLES_PEACH_SCREEN_0.get(),
                ModBlocks.WEIRD_CHRONICLES_PEACH_SCREEN_1.get(),
                ModBlocks.WEIRD_CHRONICLES_PEACH_SCREEN_2.get(),
                ModBlocks.WEIRD_CHRONICLES_RED_LANTERN.get(),
                ModBlocks.WEIRD_CHRONICLES_STATUE_0.get(),
                ModBlocks.WEIRD_CHRONICLES_STATUE_1.get(),
                ModBlocks.WRONG_SOUL_ORE.get(),
                ModBlocks.ZOMBIE_COFFIN.get()
            ).build(null)
        );
}
