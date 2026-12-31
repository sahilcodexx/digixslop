package com.unscroll.app.service

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Process
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import rikka.shizuku.Shizuku

/** Only the Shizuku API is embedded. The helper must be started and authorized by the user. */
class ShizukuSuspension(context: Context,private val changed: ()->Unit) {
    data class Status(val running: Boolean=false,val authorized: Boolean=false,val message: String="Start Shizuku to enable native launcher suspension without device-owner setup.")
    private val mutableStatus=MutableStateFlow(Status())
    val status: StateFlow<Status> = mutableStatus.asStateFlow()
    private val args=Shizuku.UserServiceArgs(ComponentName(context,SuspensionUserService::class.java))
        .tag("unscroll_launcher_suspension").processNameSuffix("launcher_suspension").version(1).daemon(false).debuggable(false)
    @Volatile private var service: ISuspensionService?=null
    @Volatile private var waiting: CompletableDeferred<ISuspensionService>?=null
    private val connection=object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName,binder: IBinder) {
            service=ISuspensionService.Stub.asInterface(binder)
            waiting?.complete(service!!)
        }
        override fun onServiceDisconnected(name: ComponentName) {
            service=null
            waiting?.completeExceptionally(IllegalStateException("Shizuku service disconnected"))
            update()
        }
    }
    private val received=Shizuku.OnBinderReceivedListener { update() }
    private val died=Shizuku.OnBinderDeadListener {
        service=null
        waiting?.completeExceptionally(IllegalStateException("Shizuku stopped"))
        update()
    }
    private val permission=Shizuku.OnRequestPermissionResultListener { code,_ -> if(code==REQUEST_CODE) update() }

    fun start() {
        Shizuku.addBinderReceivedListenerSticky(received)
        Shizuku.addBinderDeadListener(died)
        Shizuku.addRequestPermissionResultListener(permission)
        update()
    }
    fun authorizedUid(): Int? = runCatching {
        if(!Shizuku.pingBinder() || Shizuku.isPreV11() || Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED) null
        else Shizuku.getUid().takeIf { it==0 || it==2000 }
    }.getOrNull()

    private fun update() {
        val running=Shizuku.pingBinder()
        val authorized=authorizedUid()!=null
        mutableStatus.value=Status(running,authorized,when {
            !running -> "Shizuku is stopped or not installed. Start it in Shizuku, then return here."
            !authorized -> "Shizuku is running. Authorize digixslop to suspend restricted apps."
            else -> "Shizuku is connected and authorized."
        })
        changed()
    }
    fun requestPermission() {
        runCatching {
            check(Shizuku.pingBinder() && !Shizuku.isPreV11()) { "Start a current version of Shizuku first." }
            if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED) {
                check(!Shizuku.shouldShowRequestPermissionRationale()) { "Allow digixslop in Shizuku → Authorized applications." }
                Shizuku.requestPermission(REQUEST_CODE)
            } else update()
        }.onFailure {
            mutableStatus.value=Status(Shizuku.pingBinder(),false,it.message ?: "Could not request Shizuku access.")
        }
    }
    suspend fun connect() {
        if(service?.asBinder()?.pingBinder()==true) return
        check(authorizedUid()!=null) { "Shizuku permission is unavailable" }
        val result=CompletableDeferred<ISuspensionService>()
        waiting=result
        try {
            withContext(Dispatchers.Main.immediate) { Shizuku.bindUserService(args,connection) }
            service=withTimeout(8_000) { result.await() }
        } catch(error: Exception) {
            service=null
            runCatching { Shizuku.unbindUserService(args,connection,true) }
            throw error
        } finally { waiting=null }
    }
    fun setSuspended(packageName: String,suspended: Boolean): Boolean {
        check(authorizedUid()!=null) { "Shizuku permission was removed" }
        return checkNotNull(service) { "Shizuku suspension service is not connected" }
            .setSuspended(packageName,suspended,Process.myUid()/100_000)
    }
    companion object { private const val REQUEST_CODE=7381 }
}
