package com.avisame.ui

import com.avisame.ui.onboarding.Permissions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionsTest {
    @Test
    fun `xiaomi family is detected by manufacturer or brand`() {
        assertTrue(Permissions.isXiaomi("Xiaomi", "Redmi"))
        assertTrue(Permissions.isXiaomi("Xiaomi", "POCO"))
        assertTrue(Permissions.isXiaomi("  XIAOMI ", null))
        assertTrue(Permissions.isXiaomi("unknown", "redmi"))
        assertTrue(Permissions.isXiaomi("blackshark", "blackshark"))
        assertTrue(Permissions.isXiaomi("Black Shark", null))
    }

    @Test
    fun `other brands do not get the xiaomi step`() {
        assertFalse(Permissions.isXiaomi("samsung", "samsung"))
        assertFalse(Permissions.isXiaomi("Google", "google"))
        assertFalse(Permissions.isXiaomi(null, null))
    }
}
