package app.mrm.phonix.lib.interactor.permission

import android.Manifest.permission.*
import android.content.Context
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.content.pm.PackageManager
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.core.app.ActivityCompat
import app.mrm.phonix.lib.ui.permissions.DefaultDialerRequestActivity
import app.mrm.phonix.lib.ui.permissions.PermissionRequestActivity
import app.mrm.phonix.lib.ui.permissions.PermissionRequestActivity.Companion.PERMISSIONS_ARGUMENT_KEY
import app.mrm.phonix.lib.ui.permissions.PermissionRequestActivity.Companion.PermissionResult
import app.mrm.phonix.lib.ui.permissions.PermissionRequestActivity.Companion.REQUEST_CODE_ARGUMENT_KEY
import app.mrm.phonix.lib.util.baseobservable.BaseObservable
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class PermissionsInteractorImpl @Inject constructor(
    private val telecomManager: TelecomManager,
    @ApplicationContext private val context: Context
) :
    BaseObservable<PermissionsInteractor.Listener>(),
    PermissionsInteractor {

    override val isDefaultDialer: Boolean
        get() = context.packageName == telecomManager.defaultDialerPackage

    private val _onPermissionsResultListeners =
        ConcurrentHashMap<Int, (List<PermissionResult>) -> Unit>(1)

    private val _onDefaultDialerResultListeners = CopyOnWriteArrayList<(Boolean) -> Unit>()
    private val _requestCodeCounter = AtomicInteger(0)

    /** a different code for every request (1..255), so requests in flight don't mix up */
    private fun nextRequestCode() = _requestCodeCounter.incrementAndGet() % 255 + 1

    override fun entryPermissionResult(
        responses: List<PermissionResult>,
        requestCode: Int
    ) {
        _onPermissionsResultListeners.remove(requestCode)?.invoke(responses)
    }


    override fun entryDefaultDialerResult(granted: Boolean) {
        val listeners = _onDefaultDialerResultListeners.toList()
        _onDefaultDialerResultListeners.clear()
        listeners.forEach { it.invoke(granted) }
    }

    override fun hasSelfPermission(permission: String) =
        ActivityCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    override fun hasSelfPermissions(permissions: Array<String>) =
        permissions.all { hasSelfPermission(it) }

    override fun checkDefaultDialer(callback: (Boolean) -> Unit) {
        if (isDefaultDialer) {
            callback.invoke(true)
        } else {
            _onDefaultDialerResultListeners.add(callback)
            val intent = Intent(context, DefaultDialerRequestActivity::class.java)
                .addFlags(FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    override fun checkPermissions(
        vararg permissions: String,
        callback: (List<PermissionResult>) -> Unit
    ) {
        requestPermissions(permissions, callback)
    }

    /** @return the request code, which identifies the request until its result arrives */
    private fun requestPermissions(
        permissions: Array<out String>,
        callback: (List<PermissionResult>) -> Unit
    ): Int {
        val requestCode = nextRequestCode()
        // register before the screen opens, so the result can't arrive first
        _onPermissionsResultListeners[requestCode] = callback
        val intent = Intent(context, PermissionRequestActivity::class.java)
            .putExtra(PERMISSIONS_ARGUMENT_KEY, permissions)
            .putExtra(REQUEST_CODE_ARGUMENT_KEY, requestCode)
            .addFlags(FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return requestCode
    }

    /**
     * An interrupted request (the dialog dismissed) comes back with no results at all, which must
     * not count as granted, so the real state is checked.
     */
    private fun allGranted(permissions: Array<out String>) =
        permissions.all(this::hasSelfPermission)

    override suspend fun checkPermissions(vararg permissions: String): Boolean =
        suspendCancellableCoroutine { continuation ->
            val requestCode = requestPermissions(permissions) {
                continuation.resume(allGranted(permissions))
            }
            continuation.invokeOnCancellation { _onPermissionsResultListeners.remove(requestCode) }
        }

    override suspend fun checkPermission(permission: String): Boolean =
        checkPermissions(permission)

    override fun runWithPermissions(
        permissions: Array<String>,
        grantedCallback: () -> Unit,
        deniedCallback: (() -> Unit)?
    ) {
        if (permissions.all(this::hasSelfPermission)) {
            grantedCallback.invoke()
        } else {
            checkPermissions(*permissions) {
                if (allGranted(permissions)) {
                    grantedCallback.invoke()
                } else {
                    deniedCallback?.invoke()
                }
            }
        }
    }

    override fun runWithPermissions(vararg permissions: String, callback: (Boolean) -> Unit) {
        runWithPermissions(
            arrayOf(*permissions),
            { callback.invoke(true) },
            { callback.invoke(false) }
        )
    }

    override fun runWithDefaultDialer(errorMessageRes: Int?, callback: () -> Unit) {
        checkDefaultDialer {
            if (it) {
                callback.invoke()
            } else {
                errorMessageRes?.let { it1 ->
                    Toast.makeText(
                        context,
                        it1, Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    override fun runWithDefaultDialer(
        errorMessageRes: Int?,
        grantedCallback: () -> Unit,
        notGrantedCallback: (() -> Unit)?
    ) {
        checkDefaultDialer {
            if (it) {
                grantedCallback.invoke()
            } else {
                errorMessageRes?.let { it1 ->
                    Toast.makeText(
                        context,
                        it1, Toast.LENGTH_SHORT
                    ).show()
                }
                notGrantedCallback?.invoke()
            }
        }
    }

    override fun runWithReadCallLogPermissions(callback: (Boolean) -> Unit) {
        runWithPermissions(
            arrayOf(READ_CALL_LOG),
            grantedCallback = { callback.invoke(true) },
            deniedCallback = { callback.invoke(false) }
        )
    }

    override fun runWithReadContactsPermissions(callback: (Boolean) -> Unit) {
        runWithPermissions(
            arrayOf(READ_CONTACTS),
            grantedCallback = { callback.invoke(true) },
            deniedCallback = { callback.invoke(false) }
        )
    }

    override fun runWithWriteContactsPermissions(callback: (Boolean) -> Unit) {
        runWithPermissions(
            arrayOf(WRITE_CONTACTS),
            grantedCallback = { callback.invoke(true) },
            deniedCallback = { callback.invoke(false) }
        )
    }

    override fun runWithWriteCallLogPermissions(callback: (Boolean) -> Unit) {
        runWithPermissions(
            arrayOf(WRITE_CALL_LOG),
            grantedCallback = { callback.invoke(true) },
            deniedCallback = { callback.invoke(false) }
        )
    }

    override fun runWithWriteCallPhonePermissions(callback: (Boolean) -> Unit) {
        runWithPermissions(
            arrayOf(CALL_PHONE),
            grantedCallback = { callback.invoke(true) },
            deniedCallback = { callback.invoke(false) }
        )
    }

    override fun runWithWriteReadPhoneStatePermissions(callback: (Boolean) -> Unit) {
        runWithPermissions(
            arrayOf(READ_PHONE_STATE),
            grantedCallback = { callback.invoke(true) },
            deniedCallback = { callback.invoke(false) }
        )
    }
}