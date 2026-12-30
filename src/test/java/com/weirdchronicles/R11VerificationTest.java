package com.weirdchronicles;

import com.weirdchronicles.combat.WorldGameplayEventHandler;
import com.weirdchronicles.entity.EntityAnimationProfiles;
import com.weirdchronicles.entity.ai.BossSkillRegistry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * R11 Final Closure Verification Suite covering R10-HAL-01, R10-HAL-02, R10-HAL-03, and R10-BUG-04.
 */
class R11VerificationTest {

    @Test
    void wildSoulBeastSpawnAllowsTowerBossesExceptFloor10AndBlocksPlayerSummons() {
        // R10-HAL-01: Floor 12 chain_iron_beast & Floor 11 chain_iron_man MUST be allowed to spawn wild pets
        assertTrue(WorldGameplayEventHandler.canAttemptWildSoulBeastSpawn(true, 12, false),
                "Floor 12 chain_iron_beast must be allowed to materialize wild chain_iron_beast_pet");
        assertTrue(WorldGameplayEventHandler.canAttemptWildSoulBeastSpawn(true, 11, false),
                "Floor 11 chain_iron_man must be allowed to materialize wild chain_iron_beast_pet");
        assertTrue(WorldGameplayEventHandler.canAttemptWildSoulBeastSpawn(true, 4, false),
                "Floor 4 red_tiger may materialize passive wild red_tiger_pet (no hostile a_song transform)");
        assertTrue(WorldGameplayEventHandler.canAttemptWildSoulBeastSpawn(false, 0, false),
                "Wild mobs must be allowed to materialize wild pets");

        // Floor 10 Bagua formation demons & player-summoned minions MUST be blocked
        assertFalse(WorldGameplayEventHandler.canAttemptWildSoulBeastSpawn(true, 10, false),
                "Floor 10 Bagua demons must NOT spawn wild pets");
        assertFalse(WorldGameplayEventHandler.canAttemptWildSoulBeastSpawn(false, 0, true),
                "Player-summoned minions must NEVER spawn wild pets");
        assertFalse(WorldGameplayEventHandler.canAttemptWildSoulBeastSpawn(true, 12, true),
                "Player summons inside tower must NEVER spawn wild pets");
    }

    @Test
    void bossSkillTargetFilterExcludesEnemyMonstersAndAllowsPlayersAndOwnedAllies() {
        // R10-HAL-02: Null & dead targets rejected
        assertFalse(BossSkillRegistry.isValidBossSkillTarget(null));
        assertFalse(BossSkillRegistry.isValidBossSkillTargetClass(false, true, false, false, false, false));

        // Enemy / Boss-summoned WeirdMonsterEntity (ownerUUID == null, e.g., fan, soul, zombies) MUST return false
        assertFalse(BossSkillRegistry.isValidBossSkillTargetClass(true, false, false, false, true, false),
                "Enemy/Boss-summoned WeirdMonsterEntity (ownerUUID == null) must NOT be damaged by Boss skills");

        // Wild WeirdPetEntity (ownerUUID == null) and NPCs/Utility entities MUST return false
        assertFalse(BossSkillRegistry.isValidBossSkillTargetClass(true, false, false, true, false, false));
        assertFalse(BossSkillRegistry.isValidBossSkillTargetClass(true, false, false, false, false, false));

        // Survival/Adventure player, owned WeirdPetEntity, and player-summoned WeirdMonsterEntity MUST return true
        assertTrue(BossSkillRegistry.isValidBossSkillTargetClass(true, true, false, false, false, false));
        assertFalse(BossSkillRegistry.isValidBossSkillTargetClass(true, true, true, false, false, false),
                "Creative/Spectator players must be excluded");
        assertTrue(BossSkillRegistry.isValidBossSkillTargetClass(true, false, false, true, false, true));
        assertTrue(BossSkillRegistry.isValidBossSkillTargetClass(true, false, false, false, true, true));
    }

    @Test
    void fanSixVariantTexturesMapToFan1ThroughFan6() {
        // R10-HAL-03: 6 cursed fans map variants 0..5 -> fan_1.png .. fan_6.png
        for (int v = 0; v < 6; v++) {
            assertEquals("fan_" + (v + 1) + ".png", EntityAnimationProfiles.resolveFanTexture(v));
        }
        assertEquals("fan_1.png", EntityAnimationProfiles.resolveFanTexture(-1));
        assertEquals("fan_6.png", EntityAnimationProfiles.resolveFanTexture(99));
    }
}
