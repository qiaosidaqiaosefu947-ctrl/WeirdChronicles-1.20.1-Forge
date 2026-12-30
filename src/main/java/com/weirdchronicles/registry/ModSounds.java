package com.weirdchronicles.registry;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, WeirdChroniclesMod.MOD_ID);

    public static final RegistryObject<SoundEvent> BLACK_MINISTER = SOUNDS.register("black_minister", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "black_minister")));
    public static final RegistryObject<SoundEvent> BRANCHES_ATTACK = SOUNDS.register("branches_attack", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "branches_attack")));
    public static final RegistryObject<SoundEvent> COW_HEAD_MAN = SOUNDS.register("cow_head_man", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "cow_head_man")));
    public static final RegistryObject<SoundEvent> DEMON_SPIDER = SOUNDS.register("demon_spider", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "demon_spider")));
    public static final RegistryObject<SoundEvent> DEMON_TREE_SPIRIT = SOUNDS.register("demon_tree_spirit", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "demon_tree_spirit")));
    public static final RegistryObject<SoundEvent> DISASTER_FOX = SOUNDS.register("disaster_fox", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "disaster_fox")));
    public static final RegistryObject<SoundEvent> DISASTER_FOX_1 = SOUNDS.register("disaster_fox_1", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "disaster_fox_1")));
    public static final RegistryObject<SoundEvent> DROUGHT_DEMON = SOUNDS.register("drought_demon", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "drought_demon")));
    public static final RegistryObject<SoundEvent> GHOST = SOUNDS.register("ghost", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "ghost")));
    public static final RegistryObject<SoundEvent> GOBLIN = SOUNDS.register("goblin", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "goblin")));
    public static final RegistryObject<SoundEvent> GREED_GHOST = SOUNDS.register("greed_ghost", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "greed_ghost")));
    public static final RegistryObject<SoundEvent> LIZARD = SOUNDS.register("lizard", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "lizard")));
    public static final RegistryObject<SoundEvent> MENGPO = SOUNDS.register("mengpo", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "mengpo")));
    public static final RegistryObject<SoundEvent> PRISON_WOLF = SOUNDS.register("prison_wolf", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "prison_wolf")));
    public static final RegistryObject<SoundEvent> PYTHON = SOUNDS.register("python", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "python")));
    public static final RegistryObject<SoundEvent> SPECTER = SOUNDS.register("specter", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "specter")));
    public static final RegistryObject<SoundEvent> STELE_SPIRIT = SOUNDS.register("stele_spirit", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "stele_spirit")));
    public static final RegistryObject<SoundEvent> SWORD_LION = SOUNDS.register("sword_lion", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "sword_lion")));
    public static final RegistryObject<SoundEvent> SWORD_RHINOCEROS = SOUNDS.register("sword_rhinoceros", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "sword_rhinoceros")));
    public static final RegistryObject<SoundEvent> SWORD_SOUL = SOUNDS.register("sword_soul", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "sword_soul")));
    public static final RegistryObject<SoundEvent> SWORD_TIGER = SOUNDS.register("sword_tiger", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "sword_tiger")));
    public static final RegistryObject<SoundEvent> TAOIST_LIN = SOUNDS.register("taoist_lin", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "taoist_lin")));
    public static final RegistryObject<SoundEvent> UANG = SOUNDS.register("uang", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "uang")));
    public static final RegistryObject<SoundEvent> VIPER = SOUNDS.register("viper", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "viper")));
    public static final RegistryObject<SoundEvent> WEIRD_TRAVELER = SOUNDS.register("weird_traveler", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "weird_traveler")));
    public static final RegistryObject<SoundEvent> ZHONGKUI = SOUNDS.register("zhongkui", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "zhongkui")));
    public static final RegistryObject<SoundEvent> ZOMBIE_QING = SOUNDS.register("zombie_qing", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "zombie_qing")));
}
