package com.chill.box.core
import org.junit.Test
import org.junit.Assert.*

class CloudPolicyTest {
    @Test fun unlinkedPhoneCannotUpload() {
        assertFalse(mayAutoSave(null,"cloud","new"))
        assertFalse(mayAutoSave(null,null,"new"))
    }
    @Test fun differentAccountOrNewerPhoneWins() {
        assertFalse(mayAutoSave("a old",null,"new"))
        assertFalse(mayAutoSave("a old","b","new"))
    }
    @Test fun onlyChangedProgressAdvances() {
        assertFalse(mayAutoSave("a old","a","old"))
        assertTrue(mayAutoSave("a old","a","new"))
    }
    @Test fun currentBackupsIncludeJourneyAndRewardKeys() {
        for (key in listOf("earned_reward_offline_challenge_ARROWS","score_milestone_TETRIS_CLASSIC",
            "last_solo_game","last_solo_mode")) {
            assertFalse(isCloudSetting(key,1))
            assertTrue(isCloudSetting(key,2))
        }
        assertTrue(isCloudSetting("chillbox_stars",1))
        assertFalse(isCloudSetting("unrelated_setting",2))
    }

}
