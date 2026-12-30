package com.weirdchronicles.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Individually mapped GeckoLib 4 animation and Phase-2 variant texture profiles
 * for all 91 custom entities (Bosses, monsters, pets, and NPCs).
 */
public final class EntityAnimationProfiles {
    private static final Map<String, EntityAnimationProfile> PROFILES = new HashMap<>();

    static {
        PROFILES.put("a_song", new EntityAnimationProfile("animation.hostility.general", "animation.hostility.move.1", "animation.hostility.move.2", List.of("animation.hostility.attack.1", "animation.hostility.attack.2", "animation.hostility.attack.3", "animation.hostility.attack.4"), "", "", List.of(), ""));
        PROFILES.put("bamboo_ghost", new EntityAnimationProfile("animation.bamboo_leaf_ghost", "", "", List.of(), "", "", List.of(), "bamboo_leaf_ghost_by.png"));
        PROFILES.put("bamboo_ghost_pet", new EntityAnimationProfile("animation.bamboo_ghost.hunshou", "", "", List.of(), "", "", List.of(), "bamboo_leaf_ghost_by.png"));
        PROFILES.put("beggar", new EntityAnimationProfile("animation.peace.general", "animation.peace.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("black_fox", new EntityAnimationProfile("animation.black_fox.general", "animation.black_fox.move", "animation.black_fox.move2", List.of(), "", "", List.of(), ""));
        PROFILES.put("black_minister", new EntityAnimationProfile("animation.black_impermanence.general", "animation.black_impermanence.move", "", List.of("animation.black_impermanence.attack"), "", "", List.of(), ""));
        PROFILES.put("boar", new EntityAnimationProfile("animation.boar.general", "animation.boar.move_2", "animation.boar.move_2", List.of("animation.boar.attack"), "", "", List.of(), ""));
        PROFILES.put("boar_king", new EntityAnimationProfile("animation.boar.general", "animation.boar.move_2", "animation.boar.move_2", List.of("animation.boar.attack"), "", "", List.of(), "boar_king_by.png"));
        PROFILES.put("boar_king_pet", new EntityAnimationProfile("animation.hs_boar.hs", "", "", List.of(), "", "", List.of(), "boar_king_by.png"));
        PROFILES.put("branches", new EntityAnimationProfile("animation.branches.move", "animation.branches.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("chain_iron_beast", new EntityAnimationProfile("animation.chain_iron_beast.general", "animation.chain_iron_beast.move", "", List.of("animation.chain_iron_beast.attack1", "animation.chain_iron_beast.attack2", "animation.chain_iron_beast.attack3", "animation.chain_iron_beast.attack4"), "", "", List.of(), "chain_iron_beast_by.png"));
        PROFILES.put("chain_iron_beast_pet", new EntityAnimationProfile("animation.chain_iron_beast.general", "animation.chain_iron_beast.move", "", List.of("animation.chain_iron_beast.attack1", "animation.chain_iron_beast.attack2", "animation.chain_iron_beast.attack3", "animation.chain_iron_beast.attack4"), "", "", List.of(), "chain_iron_beast_by.png"));
        PROFILES.put("chain_iron_man", new EntityAnimationProfile("animation.chain_iron_man.general", "animation.chain_iron_man.move", "", List.of("animation.chain_iron_man.attack1", "animation.chain_iron_man.attack2", "animation.chain_iron_man.attack3"), "", "", List.of(), ""));
        PROFILES.put("common_bench", new EntityAnimationProfile("", "", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("cow_head_man", new EntityAnimationProfile("animation.cow_head_man.general", "animation.cow_head_man.move", "", List.of("animation.cow_head_man.attack"), "", "", List.of(), ""));
        PROFILES.put("dead_tiger", new EntityAnimationProfile("animation.sword_tiger.general", "animation.sword_tiger.move", "", List.of("animation.sword_tiger.attack", "animation.sword_tiger.attack2"), "", "", List.of(), ""));
        PROFILES.put("demon", new EntityAnimationProfile("", "", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("demon_scorpion", new EntityAnimationProfile("animation.demon_scorpion.general", "animation.demon_scorpion.move", "", List.of("animation.demon_scorpion.attack"), "", "", List.of(), ""));
        PROFILES.put("demon_spider", new EntityAnimationProfile("animation.demon_spider.general", "animation.demon_spider.move", "", List.of("animation.demon_spider.attack"), "", "", List.of(), ""));
        PROFILES.put("demon_tree_spirit", new EntityAnimationProfile("animation.demon_tree_spirit.general", "animation.demon_tree_spirit.move", "", List.of("animation.demon_tree_spirit.attack"), "animation.demon_tree_spirit.summon", "", List.of(), ""));
        PROFILES.put("disaster_fox", new EntityAnimationProfile("animation.evil_fox.general", "animation.evil_fox.move", "", List.of("animation.evil_fox.attack1", "animation.evil_fox.attack2", "animation.evil_fox.attack3", "animation.evil_fox.attack4"), "", "", List.of(), "evil_fox_by.png"));
        PROFILES.put("disaster_fox_pet", new EntityAnimationProfile("animation.disaster_fox.hunshou", "", "", List.of(), "", "", List.of(), "evil_fox_by.png"));
        PROFILES.put("drought_demon", new EntityAnimationProfile("animation.drought_demon.general", "", "", List.of("animation.drought_demon.attack1", "animation.drought_demon.attack2"), "", "", List.of(), ""));
        PROFILES.put("drought_demon_pet", new EntityAnimationProfile("animation.drought_demon.hunshou", "", "", List.of(), "", "", List.of(), "drought_demon_by.png"));
        PROFILES.put("evil_slave", new EntityAnimationProfile("animation.hostility.general", "animation.hostility.move.2", "animation.hostility.move.2", List.of("animation.hostility.attack.1", "animation.hostility.attack.2", "animation.hostility.attack.3", "animation.hostility.attack.4"), "", "", List.of(), ""));
        PROFILES.put("evil_sworder", new EntityAnimationProfile("animation.evil_sworder.general", "animation.evil_sworder.move", "", List.of("animation.evil_sworder.attack1", "animation.evil_sworder.attack2", "animation.evil_sworder.attack3", "animation.evil_sworder.attack4", "animation.evil_sworder.attack5", "animation.evil_sworder.attack6"), "", "", List.of(), ""));
        PROFILES.put("fan", new EntityAnimationProfile("animation.fan", "", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("ghost", new EntityAnimationProfile("animation.ghost.general", "animation.ghost.move", "", List.of("animation.ghost.attack"), "", "", List.of(), ""));
        PROFILES.put("ghost_red", new EntityAnimationProfile("animation.ghost_red.general", "animation.ghost_red.move", "", List.of("animation.ghost_red.attack"), "", "", List.of(), ""));
        PROFILES.put("goat", new EntityAnimationProfile("animation.goat.general", "animation.goat.move", "", List.of("animation.goat.attack"), "", "", List.of(), ""));
        PROFILES.put("goblin", new EntityAnimationProfile("animation.goblin.general", "animation.goblin.move", "", List.of("animation.goblin.attack"), "", "", List.of(), ""));
        PROFILES.put("greed_ghost", new EntityAnimationProfile("animation.greedy_ghost.general", "animation.greedy_ghost.move", "", List.of(), "", "", List.of("animation.greedy_ghost.hurt1", "animation.greedy_ghost.hurt2"), ""));
        PROFILES.put("grizzly", new EntityAnimationProfile("animation.grizzly.general", "animation.grizzly.move", "", List.of("animation.grizzly.attack"), "", "", List.of(), ""));
        PROFILES.put("horse_head_man", new EntityAnimationProfile("animation.cow_head_man.general", "animation.cow_head_man.move", "", List.of("animation.cow_head_man.attack"), "", "", List.of(), ""));
        PROFILES.put("hunter", new EntityAnimationProfile("animation.peace.general", "animation.peace.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("island_master", new EntityAnimationProfile("animation.hostility.general", "animation.hostility.move.1", "animation.hostility.move.2", List.of("animation.hostility.attack.1", "animation.hostility.attack.2", "animation.hostility.attack.3", "animation.hostility.attack.4"), "", "", List.of(), ""));
        PROFILES.put("islander", new EntityAnimationProfile("animation.peace.general", "animation.peace.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("jackals_and_wolves", new EntityAnimationProfile("animation.jackals_and_wolves.general", "animation.jackals_and_wolves.walk", "animation.jackals_and_wolves.run", List.of("animation.jackals_and_wolves.attack"), "", "", List.of(), ""));
        PROFILES.put("jade_ender_dragon", new EntityAnimationProfile("animation.jade_ender_dragon.general", "animation.jade_ender_dragon.move", "", List.of("animation.jade_ender_dragon.attack1", "animation.jade_ender_dragon.attack2", "animation.jade_ender_dragon.attack3"), "", "", List.of(), ""));
        PROFILES.put("lizard", new EntityAnimationProfile("animation.lizard.general", "animation.lizard.move", "", List.of("animation.lizard.attack"), "", "", List.of(), ""));
        PROFILES.put("magic_bear", new EntityAnimationProfile("animation.grizzly.general", "animation.grizzly.move", "", List.of("animation.grizzly.attack"), "", "", List.of(), ""));
        PROFILES.put("mengpo", new EntityAnimationProfile("animation.mengpo", "", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("meteor_wither", new EntityAnimationProfile("animation.meteor_wither.general", "animation.meteor_wither.move", "", List.of("animation.meteor_wither.attack1", "animation.meteor_wither.attack2", "animation.meteor_wither.attack3"), "", "", List.of(), ""));
        PROFILES.put("mountain_bandit", new EntityAnimationProfile("animation.hostility.general", "animation.hostility.move.2", "animation.hostility.move.2", List.of("animation.hostility.attack.1", "animation.hostility.attack.2", "animation.hostility.attack.3", "animation.hostility.attack.4"), "", "", List.of(), ""));
        PROFILES.put("nianshow", new EntityAnimationProfile("animation.nianshow.general", "animation.nianshow.move", "", List.of("animation.nianshow.attack1", "animation.nianshow.attack2", "animation.nianshow.attack3", "animation.nianshow.attack4", "animation.nianshow.attack5"), "", "", List.of(), "nianshow_by.png"));
        PROFILES.put("nianshow_pet", new EntityAnimationProfile("animation.nianshow.general", "animation.nianshow.move", "", List.of("animation.nianshow.attack1", "animation.nianshow.attack2", "animation.nianshow.attack3", "animation.nianshow.attack4", "animation.nianshow.attack5"), "", "", List.of(), "nianshow_by.png"));
        PROFILES.put("peach_fairy", new EntityAnimationProfile("animation.peach_fairy.general", "animation.peach_fairy.move", "", List.of("animation.peach_fairy.attack_1", "animation.peach_fairy.attack_2"), "", "", List.of(), "peach_fairy_by.png"));
        PROFILES.put("peach_fairy_pet", new EntityAnimationProfile("animation.hs_peach_fairy.hs", "", "", List.of(), "", "", List.of(), "peach_fairy_by.png"));
        PROFILES.put("pheasant", new EntityAnimationProfile("animation.pheasant.general", "animation.pheasant.move", "", List.of(), "", "", List.of(), "pheasant_by.png"));
        PROFILES.put("pheasant_pet", new EntityAnimationProfile("animation.hs_pheasant.hs", "", "", List.of(), "", "", List.of(), "pheasant_by.png"));
        PROFILES.put("poacher", new EntityAnimationProfile("animation.hostility.general", "animation.hostility.move.2", "animation.hostility.move.2", List.of("animation.hostility.attack.1", "animation.hostility.attack.2", "animation.hostility.attack.3", "animation.hostility.attack.4"), "", "", List.of(), ""));
        PROFILES.put("prison_wolf", new EntityAnimationProfile("animation.prison_wolf.general", "animation.prison_wolf.walk", "animation.prison_wolf.run", List.of("animation.prison_wolf.attack"), "", "", List.of(), ""));
        PROFILES.put("python", new EntityAnimationProfile("animation.python.general", "animation.python.move", "", List.of("animation.python.attack"), "", "", List.of(), ""));
        PROFILES.put("rattan", new EntityAnimationProfile("animation.rattan.general", "", "", List.of("animation.rattan.attack", "animation.rattan.attack2"), "animation.rattan.spawn", "", List.of(), ""));
        PROFILES.put("rattan_gg", new EntityAnimationProfile("animation.rattan.general", "", "", List.of("animation.rattan.attack", "animation.rattan.attack2"), "animation.rattan.spawn", "", List.of(), ""));
        PROFILES.put("red_fox", new EntityAnimationProfile("animation.red_fox.general", "animation.red_fox.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("red_tiger", new EntityAnimationProfile("animation.sword_tiger.general", "animation.sword_tiger.move", "", List.of("animation.sword_tiger.attack", "animation.sword_tiger.attack2"), "", "", List.of(), "red_tiger_by.png"));
        PROFILES.put("red_tiger_pet", new EntityAnimationProfile("animation.hs_sword_tiger.hs", "", "", List.of(), "", "", List.of(), "red_tiger_by.png"));
        PROFILES.put("scarecrow", new EntityAnimationProfile("animation.scarecrow.hurt", "", "", List.of(), "", "", List.of("animation.scarecrow.hurt"), ""));
        PROFILES.put("secret_woman", new EntityAnimationProfile("animation.peace.general", "animation.peace.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("soul", new EntityAnimationProfile("animation.soul", "animation.soul", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("specter", new EntityAnimationProfile("animation.specter.general", "", "", List.of("animation.specter.attack"), "", "", List.of(), ""));
        PROFILES.put("squirrel", new EntityAnimationProfile("animation.squirrel.general", "animation.squirrel.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("stele_spirit", new EntityAnimationProfile("animation.stele_spirit.general", "animation.stele_spirit.move", "", List.of("animation.stele_spirit.attack1", "animation.stele_spirit.attack2"), "animation.stele_spirit.fuhuo", "animation.stele_spirit.dead", List.of(), ""));
        PROFILES.put("sword_idiot", new EntityAnimationProfile("animation.peace.general", "animation.peace.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("sword_lion", new EntityAnimationProfile("animation.sword_lion.general", "animation.sword_lion.move", "", List.of("animation.sword_lion.attack"), "", "", List.of(), ""));
        PROFILES.put("sword_rhinoceros", new EntityAnimationProfile("animation.sword_rhinoceros.general", "animation.sword_rhinoceros.move_2", "animation.sword_rhinoceros.move_2", List.of("animation.sword_rhinoceros.attack"), "", "", List.of(), "sword_rhinoceros_by.png"));
        PROFILES.put("sword_rhinoceros_pet", new EntityAnimationProfile("animation.hs_sword_rhinoceros.hs", "", "", List.of(), "", "", List.of(), "sword_rhinoceros_by.png"));
        PROFILES.put("sword_soul", new EntityAnimationProfile("animation.sword_soul.general", "animation.sword_soul.move", "", List.of("animation.sword_soul.attack_1", "animation.sword_soul.attack_2"), "", "", List.of(), ""));
        PROFILES.put("sword_sparrow", new EntityAnimationProfile("animation.sword_sparrow.general", "animation.sword_sparrow.fly", "", List.of("animation.sword_sparrow.nao"), "", "", List.of(), "sword_sparrow_by.png"));
        PROFILES.put("sword_sparrow_pet", new EntityAnimationProfile("animation.hs_sword_sparrow.hs", "", "", List.of(), "", "", List.of(), "sword_sparrow_by.png"));
        PROFILES.put("sword_tiger", new EntityAnimationProfile("animation.sword_tiger.general", "animation.sword_tiger.move", "", List.of("animation.sword_tiger.attack", "animation.sword_tiger.attack2"), "", "", List.of(), ""));
        PROFILES.put("sworder", new EntityAnimationProfile("animation.sworder.general", "animation.sworder.move", "", List.of("animation.sworder.attack1", "animation.sworder.attack2", "animation.sworder.attack3", "animation.sworder.attack4", "animation.sworder.attack5"), "", "", List.of(), "sworder_by.png"));
        PROFILES.put("sworder_pet", new EntityAnimationProfile("animation.hs_sworder.hs", "", "", List.of(), "", "", List.of(), "sworder_by.png"));
        PROFILES.put("taoist_lin", new EntityAnimationProfile("animation.hostility.general", "animation.hostility.move.1", "animation.hostility.move.2", List.of("animation.hostility.attack.1", "animation.hostility.attack.2", "animation.hostility.attack.3", "animation.hostility.attack.4"), "", "", List.of(), ""));
        PROFILES.put("teleport_stone", new EntityAnimationProfile("animation.teleport_stone.general", "", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("tortoise", new EntityAnimationProfile("animation.tortoise.general", "animation.tortoise.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("uang", new EntityAnimationProfile("animation.uang.general", "animation.uang.move", "", List.of("animation.uang.attack"), "", "", List.of(), ""));
        PROFILES.put("viper", new EntityAnimationProfile("animation.viper.general", "animation.viper.move", "", List.of("animation.viper.attack", "animation.viper.warning"), "", "", List.of(), ""));
        PROFILES.put("waiter", new EntityAnimationProfile("animation.peace.general", "animation.peace.move", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("weird_traveler", new EntityAnimationProfile("animation.weird_traveler.general", "", "", List.of(), "", "", List.of(), ""));
        PROFILES.put("white_minister", new EntityAnimationProfile("animation.black_impermanence.general", "animation.black_impermanence.move", "", List.of("animation.black_impermanence.attack"), "", "", List.of(), ""));
        PROFILES.put("zhongkui", new EntityAnimationProfile("animation.zhongkui.general", "animation.zhongkui.move", "", List.of("animation.zhongkui.attack1", "animation.zhongkui.attack2", "animation.zhongkui.attack3", "animation.zhongkui.attack4"), "", "", List.of(), "zhongkui_by.png"));
        PROFILES.put("zhongkui_pet", new EntityAnimationProfile("animation.zhongkui.hunshou", "", "", List.of(), "", "", List.of(), "zhongkui_by.png"));
        PROFILES.put("zhongkui_s", new EntityAnimationProfile("animation.zhongkui.general", "animation.zhongkui.move", "", List.of("animation.zhongkui.attack1", "animation.zhongkui.attack2", "animation.zhongkui.attack3", "animation.zhongkui.attack4"), "", "", List.of(), ""));
        PROFILES.put("zombie_green", new EntityAnimationProfile("animation.jiangshi.general", "animation.jiangshi.move", "", List.of("animation.jiangshi.attack"), "", "", List.of(), ""));
        PROFILES.put("zombie_qing", new EntityAnimationProfile("animation.jiangshi.general", "animation.jiangshi.move", "", List.of("animation.jiangshi.attack"), "", "", List.of(), "jiangshi_by.png"));
        PROFILES.put("zombie_qing_pet", new EntityAnimationProfile("animation.zombie.hunshou", "", "", List.of(), "", "", List.of(), "jiangshi_by.png"));
        PROFILES.put("zombie_red", new EntityAnimationProfile("animation.jiangshi.general", "animation.jiangshi.move", "", List.of("animation.jiangshi.attack"), "", "", List.of(), ""));
        PROFILES.put("zombie_white", new EntityAnimationProfile("animation.jiangshi.general", "animation.jiangshi.move", "", List.of("animation.jiangshi.attack"), "", "", List.of(), ""));
        PROFILES.put("zombie_worm", new EntityAnimationProfile("animation.jiangshi_bug.general", "animation.jiangshi_bug.move", "", List.of(), "", "", List.of(), ""));
    }

    private EntityAnimationProfiles() {}

    public static EntityAnimationProfile get(String entityIdPath) {
        return PROFILES.getOrDefault(entityIdPath, EntityAnimationProfile.EMPTY);
    }

    public static String resolveFanTexture(int variant) {
        int idx = Math.max(1, Math.min(6, variant + 1));
        return "fan_" + idx + ".png";
    }

    /**
     * R12: Moderate, natural locomotion playback speed.
     * Calms down frantic rapid leg movement after mobs are hit/fleeing.
     */
    public static double computeLocomotionAnimSpeed(boolean moving, boolean recentlyHurt, boolean running) {
        if (!moving) return 1.0D;
        if (recentlyHurt) return 0.72D;
        if (running) return 0.95D;
        return 0.85D;
    }
}
