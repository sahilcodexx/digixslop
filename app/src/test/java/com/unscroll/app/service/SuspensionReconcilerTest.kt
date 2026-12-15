package com.unscroll.app.service

import org.junit.Assert.*
import org.junit.Test

class SuspensionReconcilerTest {
    private var journal=emptySet<String>()
    private val suspended=mutableSetOf<String>()
    private val refused=mutableSetOf<String>()
    private val calls=mutableListOf<Pair<String,Boolean>>()
    private fun reconciler()=SuspensionReconciler({journal},{journal=it},{it in suspended}) { pkg,value ->
        // Every suspension must be recoverable before Android is called.
        if(value) assertTrue(pkg in journal)
        calls.add(pkg to value)
        if(pkg in refused) false else {
            if(value) suspended.add(pkg) else suspended.remove(pkg)
            true
        }
    }
    @Test fun suspensionSurvivesRecreationAndReleasesAfterRuleRemoval() {
        reconciler().reconcile(setOf("social"))
        assertEquals(setOf("social"),journal)
        reconciler().reconcile(emptySet())
        assertTrue(journal.isEmpty()); assertTrue(suspended.isEmpty())
        assertEquals(listOf("social" to true,"social" to false),calls)
    }
    @Test fun preExistingSuspensionsAreNeverAdoptedOrReleased() {
        suspended.add("wellbeing")
        val result=reconciler().reconcile(setOf("wellbeing"))
        assertEquals(setOf("wellbeing"),result.external)
        reconciler().reconcile(emptySet())
        assertTrue(journal.isEmpty()); assertEquals(setOf("wellbeing"),suspended)
        assertTrue(calls.isEmpty())
    }
    @Test fun failedReleaseRemainsJournaledForRetry() {
        reconciler().reconcile(setOf("social")); refused.add("social")
        assertEquals(setOf("social"),reconciler().reconcile(emptySet()).failed)
        assertEquals(setOf("social"),journal)
        refused.clear(); reconciler().reconcile(emptySet())
        assertTrue(journal.isEmpty())
    }
    @Test fun exemptPackageIsNotClaimedAndCanRetry() {
        refused.add("dialer")
        assertEquals(setOf("dialer"),reconciler().reconcile(setOf("dialer")).failed)
        assertTrue(journal.isEmpty()); assertTrue(suspended.isEmpty())
    }
    @Test fun uninstalledOrExternallyUnsuspendedPackageCanReleaseOrReapply() {
        reconciler().reconcile(setOf("social")); suspended.clear()
        reconciler().reconcile(setOf("social"))
        assertEquals(setOf("social"),suspended)
        suspended.clear(); reconciler().reconcile(emptySet())
        assertTrue(journal.isEmpty())
    }
    @Test fun successfulSuspensionIsNotRepeatedOnEveryForegroundEvent() {
        repeat(4) { reconciler().reconcile(setOf("social")) }
        assertEquals(listOf("social" to true),calls)
    }
    @Test fun interruptedPlatformCallRetainsRecoveryJournal() {
        val worker=SuspensionReconciler({journal},{journal=it},{false}) { _,_ -> error("binder interrupted") }
        assertTrue(runCatching { worker.reconcile(setOf("social")) }.isFailure)
        assertEquals(setOf("social"),journal)
    }
}
