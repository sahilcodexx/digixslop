package com.unscroll.app.service

import com.unscroll.app.data.validPackage

internal fun suspensionCommand(packageName: String,suspended: Boolean,userId: Int): List<String> {
    require(validPackage(packageName) && packageName!="com.unscroll.app")
    require(userId>=0)
    return listOf("/system/bin/cmd","package",if(suspended) "suspend" else "unsuspend","--user",userId.toString(),packageName)
}

/** The shell command can return zero even when Android refuses a protected package. */
internal fun suspensionSucceeded(exitCode: Int,output: String,packageName: String,suspended: Boolean)=
    exitCode==0 && output.lineSequence().any { it.trim()=="Package $packageName new suspended state: $suspended" }
