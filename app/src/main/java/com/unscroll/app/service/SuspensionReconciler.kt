package com.unscroll.app.service

/** Journal before each platform mutation so a restart can release an interrupted suspension. */
internal class SuspensionReconciler(
    private val readOwned: () -> Set<String>,
    private val writeOwned: (Set<String>) -> Unit,
    private val isSuspended: (String) -> Boolean,
    private val change: (String, Boolean) -> Boolean,
) {
    data class Result(val failed: Set<String>, val external: Set<String>)

    fun reconcile(desired: Set<String>): Result {
        val owned=readOwned().toMutableSet()
        val failed=mutableSetOf<String>()
        val external=mutableSetOf<String>()
        for(pkg in (owned-desired).sorted()) {
            if(!isSuspended(pkg) || change(pkg,false)) {
                owned.remove(pkg)
                writeOwned(owned.toSet())
            } else failed.add(pkg)
        }
        for(pkg in desired.sorted()) {
            if(isSuspended(pkg)) {
                if(pkg !in owned) external.add(pkg)
                continue
            }
            owned.add(pkg)
            writeOwned(owned.toSet())
            if(!change(pkg,true)) {
                owned.remove(pkg)
                writeOwned(owned.toSet())
                failed.add(pkg)
            }
        }
        return Result(failed,external)
    }
}
