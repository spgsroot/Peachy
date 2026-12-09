package ru.spgsroot.peachy.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface UpdateInstallEvent {
    data class Confirm(val sessionId: Int, val intent: Intent) : UpdateInstallEvent
    data object Succeeded : UpdateInstallEvent
    data class Failed(val status: Int, val message: String?, val error: UpdateError?) : UpdateInstallEvent
}

internal fun mapInstallFailure(status: Int): UpdateError? = when (status) {
    PackageInstaller.STATUS_FAILURE_ABORTED -> null
    PackageInstaller.STATUS_FAILURE_CONFLICT,
    PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> UpdateError.INCOMPATIBLE
    PackageInstaller.STATUS_FAILURE_INVALID -> UpdateError.INVALID_APK
    PackageInstaller.STATUS_FAILURE_STORAGE -> UpdateError.DOWNLOAD_FAILED
    else -> UpdateError.INSTALL_UNAVAILABLE
}

object UpdateInstallBus {
    private val _event = MutableStateFlow<UpdateInstallEvent?>(null)
    val event: StateFlow<UpdateInstallEvent?> = _event.asStateFlow()

    fun post(event: UpdateInstallEvent) {
        _event.value = event
    }

    fun consume(expected: UpdateInstallEvent) {
        _event.compareAndSet(expected, null)
    }

    fun clear() {
        _event.value = null
    }
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_STATUS) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (confirm != null) {
                    UpdateInstallBus.post(UpdateInstallEvent.Confirm(sessionId, confirm))
                } else {
                    Log.w(TAG, "PackageInstaller requested confirmation without EXTRA_INTENT (status=$status, msg=$message)")
                    UpdateInstallBus.post(UpdateInstallEvent.Failed(status, message, UpdateError.INSTALL_UNAVAILABLE))
                }
            }
            PackageInstaller.STATUS_SUCCESS -> UpdateInstallBus.post(UpdateInstallEvent.Succeeded)
            else -> {
                Log.w(TAG, "APK install failed: status=$status message=$message")
                UpdateInstallBus.post(UpdateInstallEvent.Failed(status, message, mapInstallFailure(status)))
            }
        }
    }

    companion object {
        private const val TAG = "UpdateInstallReceiver"
        const val ACTION_INSTALL_STATUS = "ru.spgsroot.peachy.action.UPDATE_INSTALL_STATUS"
    }
}
