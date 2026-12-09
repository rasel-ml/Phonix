package app.mrm.phonix.lib.interactor.proximity

import android.os.PowerManager
import android.os.PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK
import app.mrm.phonix.lib.util.baseobservable.BaseObservable
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProximitiesInteractorImpl @Inject constructor(
    private val powerManager: PowerManager
) : BaseObservable<ProximitiesInteractor.Listener>(),
    ProximitiesInteractor {

    private val _wakeLock by lazy {
        if (powerManager.isWakeLockLevelSupported(PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            powerManager.newWakeLock(PROXIMITY_SCREEN_OFF_WAKE_LOCK, "phonix:screen_wake_lock")
                .apply { setReferenceCounted(false) }
        } else {
            null
        }
    }

    // The lock is released as soon as the call screen goes away. The timeout is only a safety net
    // for a missed release; it is far longer than any call, and acquire() renews it.
    override fun acquire() {
        _wakeLock?.acquire(SAFETY_TIMEOUT_MILLIS)
    }

    override fun release() {
        _wakeLock?.takeIf { it.isHeld }?.release()
    }

    private companion object {
        const val SAFETY_TIMEOUT_MILLIS = 4 * 60 * 60 * 1000L
    }
}