package com.unscroll.app.service

import org.junit.Assert.*
import org.junit.Test

class SuspensionCommandTest {
    @Test fun suspensionChangesOnlyTheNamedPackageInTheGivenProfile() {
        assertEquals(listOf("/system/bin/cmd","package","suspend","--user","11","test.social"),suspensionCommand("test.social",true,11))
        assertEquals("unsuspend",suspensionCommand("test.social",false,0)[2])
    }
    @Test fun invalidArgumentsCannotBecomeShellCommandsOrCrossProfileWildcards() {
        listOf("","--user","test.app;reboot","test.app\nother","$(reboot)","com.unscroll.app").forEach {
            assertTrue(runCatching { suspensionCommand(it,true,0) }.isFailure)
        }
        assertTrue(runCatching { suspensionCommand("test.app",true,-1) }.isFailure)
    }
    @Test fun commandExitZeroAloneDoesNotProveSuspension() {
        assertFalse(suspensionSucceeded(0,"Package test.app new suspended state: false","test.app",true))
        assertFalse(suspensionSucceeded(1,"Package test.app new suspended state: true","test.app",true))
        assertFalse(suspensionSucceeded(0,"Package other.app new suspended state: true","test.app",true))
        assertTrue(suspensionSucceeded(0,"Package test.app new suspended state: true\n","test.app",true))
        assertTrue(suspensionSucceeded(0,"Package test.app new suspended state: false","test.app",false))
    }
}
