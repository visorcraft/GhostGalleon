package com.visorcraft.ghostgalleon.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RehomePolicyTest {

    @Test
    fun relocatesWhenStartedOnASecondDisplay() {
        assertEquals(
            0,
            rehomeTarget(
                currentDisplayId = 1,
                defaultDisplayId = 0,
                alreadyAttempted = false,
                defaultDisplayPresent = true,
            ),
        )
    }

    @Test
    fun staysPutWhenAlreadyOnTheDefaultDisplay() {
        assertNull(rehomeTarget(currentDisplayId = 0, defaultDisplayId = 0, alreadyAttempted = false, defaultDisplayPresent = true))
    }

    @Test
    fun staysPutWhenTheDisplayIsUnknown() {
        assertNull(rehomeTarget(currentDisplayId = null, defaultDisplayId = 0, alreadyAttempted = false, defaultDisplayPresent = true))
    }

    @Test
    fun neverAttemptsASecondTime() {
        assertNull(rehomeTarget(currentDisplayId = 1, defaultDisplayId = 0, alreadyAttempted = true, defaultDisplayPresent = true))
    }

    @Test
    fun staysPutWhenTheDefaultDisplayIsNotPresent() {
        assertNull(rehomeTarget(currentDisplayId = 1, defaultDisplayId = 0, alreadyAttempted = false, defaultDisplayPresent = false))
    }

    @Test
    fun targetsWhicheverDisplayIsTheDefault() {
        assertEquals(
            3,
            rehomeTarget(
                currentDisplayId = 1,
                defaultDisplayId = 3,
                alreadyAttempted = false,
                defaultDisplayPresent = true,
            ),
        )
    }
}
