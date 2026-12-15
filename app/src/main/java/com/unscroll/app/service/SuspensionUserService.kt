package com.unscroll.app.service

import android.os.Binder
import androidx.annotation.Keep
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/** Runs as Shizuku's shell/root UID, never as an exported Android service. */
@Keep
class SuspensionUserService : ISuspensionService.Stub() {
    override fun setSuspended(packageName: String,suspended: Boolean,userId: Int): Boolean {
        // Restrict this endpoint to the requesting app's own Android profile.
        require(userId==Binder.getCallingUid()/100_000)
        val args=suspensionCommand(packageName,suspended,userId)
        val process=ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        try {
            if(!process.waitFor(5,TimeUnit.SECONDS)) {
                process.destroyForcibly()
                error("Android package suspension timed out")
            }
            val output=process.inputStream.bufferedReader().use { it.readText() }
            return suspensionSucceeded(process.exitValue(),output,packageName,suspended)
        } finally { process.destroy() }
    }
    override fun destroy() { exitProcess(0) }
}
