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
}
