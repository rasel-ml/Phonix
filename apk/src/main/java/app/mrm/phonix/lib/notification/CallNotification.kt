package app.mrm.phonix.lib.notification

import android.app.KeyguardManager
import android.app.Notification
import android.app.Service
import android.app.Notification.CATEGORY_CALL
import android.app.Notification.EXTRA_NOTIFICATION_ID
import android.app.NotificationManager.IMPORTANCE_LOW
import android.app.NotificationManager.IMPORTANCE_HIGH
import android.app.PendingIntent
import android.app.PendingIntent.FLAG_CANCEL_CURRENT
import android.app.PendingIntent.FLAG_IMMUTABLE
import android.content.Context
import android.content.Intent
import android.content.Intent.*
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.telecom.Call.Details.CAPABILITY_MUTE
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.graphics.drawable.IconCompat
import app.mrm.phonix.R
import app.mrm.phonix.lib.data.model.Call
import app.mrm.phonix.lib.data.model.Call.State.DISCONNECTED
import app.mrm.phonix.lib.data.model.Call.State.DISCONNECTING
import app.mrm.phonix.lib.data.model.PhoneLookupAccount
import app.mrm.phonix.lib.api.service.CallService
import app.mrm.phonix.lib.di.module.IoScope
import app.mrm.phonix.lib.interactor.callaudio.CallAudiosInteractor
import app.mrm.phonix.lib.interactor.calls.CallsInteractor
import app.mrm.phonix.lib.interactor.color.ColorsInteractor
import app.mrm.phonix.lib.interactor.phoneaccounts.PhonesInteractor
import app.mrm.phonix.lib.interactor.preferences.PreferencesInteractor
import app.mrm.phonix.lib.interactor.preferences.PreferencesInteractor.Companion.IncomingCallMode
import app.mrm.phonix.lib.interactor.string.StringsInteractor
import app.mrm.phonix.lib.receiver.CallBroadcastReceiver
import app.mrm.phonix.lib.receiver.CallBroadcastReceiver.Companion.ACTION_ANSWER
import app.mrm.phonix.lib.receiver.CallBroadcastReceiver.Companion.ACTION_HANGUP
import app.mrm.phonix.lib.receiver.CallBroadcastReceiver.Companion.ACTION_MUTE
import app.mrm.phonix.lib.receiver.CallBroadcastReceiver.Companion.ACTION_SPEAKER
import app.mrm.phonix.lib.receiver.CallBroadcastReceiver.Companion.ACTION_UNMUTE
import app.mrm.phonix.lib.receiver.CallBroadcastReceiver.Companion.ACTION_UNSPEAKER
import app.mrm.phonix.lib.ui.call.CallActivity
import app.mrm.phonix.lib.util.createPlaceholderAvatar
import app.mrm.phonix.lib.util.initials
import app.mrm.phonix.lib.util.toCircle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Singleton

@Singleton
@RequiresApi(Build.VERSION_CODES.O)
class CallNotification @Inject constructor(
    private val calls: CallsInteractor,
    private val colors: ColorsInteractor,
    private val phones: PhonesInteractor,
    private val powerManager: PowerManager,
    private val keyguardManager: KeyguardManager,
    private val strings: StringsInteractor,
    @IoScope private val ioScope: CoroutineScope,
    private val callAudios: CallAudiosInteractor,
    private val preferences: PreferencesInteractor,
    @ApplicationContext private val context: Context,
    private val notificationManager: NotificationManagerCompat
) : CallsInteractor.Listener, CallAudiosInteractor.Listener {

    private var _call: Call? = null

    /** bumped on every update and on detach, so a slow (outdated) update never gets posted */
    private val _sequence = AtomicInteger(0)

    @Volatile
    private var _isAttached = false

    /** the pop-up is only used while a call is ringing and the user chose pop-up notifications */
    private val _isPopUp
        get() = _call?.isIncoming == true && preferences.incomingCallMode == IncomingCallMode.POP_UP

    /**
     * In full screen mode the call screen is started by the service. That is not allowed while the
     * phone is locked or asleep, so then the notification has to carry a full screen intent.
     */
    private val _needsFullScreenIntent
        get() = _call?.isIncoming == true &&
                preferences.incomingCallMode == IncomingCallMode.FULL_SCREEN &&
                (keyguardManager.isKeyguardLocked || !powerManager.isInteractive)

    private val _channel
        get() = if (_isPopUp || _needsFullScreenIntent) _channelIncoming else _channelOngoing

    private val _channelOngoing by lazy {
        // earlier versions used a channel with a default importance (it could make a sound)
        notificationManager.deleteNotificationChannel(CHANNEL_ID_LEGACY_ONGOING)
        NotificationChannelCompat.Builder(CHANNEL_ID_ONGOING_CALL, IMPORTANCE_LOW)
            .setName(strings.getString(R.string.call_notification_channel_name))
            .setDescription(strings.getString(R.string.call_notification_channel_description))
            .build()
            .also(notificationManager::createNotificationChannel)
    }

    // heads-up channel for ringing calls; the ringtone itself is played by the system, so this
    // channel stays silent
    private val _channelIncoming by lazy {
        NotificationChannelCompat.Builder(CHANNEL_ID_INCOMING_CALL, IMPORTANCE_HIGH)
            .setName(strings.getString(R.string.call_notification_channel_incoming_name))
            .setDescription(strings.getString(R.string.call_notification_channel_incoming_description))
            .setSound(null, null)
            .setVibrationEnabled(false)
            .setShowBadge(false)
            .build()
            .also(notificationManager::createNotificationChannel)
    }

    private val _contentPendingIntent by lazy {
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, CallActivity::class.java).apply {
                flags = FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_CLEAR_TASK
            },
            FLAG_IMMUTABLE
        )
    }

    // shown over the lock screen (or when the screen is off) while the call is ringing
    private val _fullScreenPendingIntent by lazy {
        PendingIntent.getActivity(
            context,
            1,
            Intent(context, CallActivity::class.java).apply {
                flags = FLAG_ACTIVITY_NEW_TASK or FLAG_ACTIVITY_SINGLE_TOP
            },
            FLAG_IMMUTABLE
        )
    }

    private val _answerIntent by lazy { getCallPendingIntent(ACTION_ANSWER, 0) }
    private val _hangupIntent by lazy { getCallPendingIntent(ACTION_HANGUP, 1) }

    private val _muteAction by lazy {
        NotificationCompat.Action(
            R.drawable.mic,
            strings.getString(R.string.call_action_mute),
            getCallPendingIntent(ACTION_MUTE, 2)
        )
    }

    private val _unmuteAction by lazy {
        NotificationCompat.Action(
            R.drawable.mic_off,
            strings.getString(R.string.call_action_unmute),
            getCallPendingIntent(ACTION_UNMUTE, 3)
        )
    }

    private val _speakerAction by lazy {
        NotificationCompat.Action(
            R.drawable.volume_down,
            strings.getString(R.string.call_action_speaker),
            getCallPendingIntent(ACTION_SPEAKER, 4)
        )
    }

    private val _unspeakerAction by lazy {
        NotificationCompat.Action(
            R.drawable.volume_up,
            strings.getString(R.string.call_action_speaker_off),
            getCallPendingIntent(ACTION_UNSPEAKER, 5)
        )
    }


    override fun onNoCalls() {
        detach()
    }

    override fun onCallChanged(call: Call) {
    }

    override fun onMainCallChanged(call: Call) {
        _call = call
        refresh()
    }

    override fun onMuteChanged(isMuted: Boolean) {
        refresh()
    }

    override fun onAudioRouteChanged(audioRoute: CallAudiosInteractor.AudioRoute) {
        refresh()
    }


    private fun getCallIntent(callAction: String) =
        Intent(context, CallBroadcastReceiver::class.java).apply {
            action = callAction
            putExtra(EXTRA_NOTIFICATION_ID, ID)
        }

    private fun getCallPendingIntent(callAction: String, rc: Int) =
        PendingIntent.getBroadcast(
            context,
            rc,
            getCallIntent(callAction),
            FLAG_CANCEL_CURRENT or FLAG_IMMUTABLE
        )

    /** the avatar of the last caller, so that updates (mute, speaker...) don't decode it again */
    private var _avatarCache: Triple<String?, String?, Bitmap>? = null

    private fun loadAvatar(photoUri: String?, name: String?): Bitmap {
        _avatarCache?.takeIf { it.first == photoUri && it.second == name }?.let { return it.third }

        val avatar = photoUri?.takeIf { it.isNotBlank() }?.let(::decodePhoto)?.toCircle(AVATAR_SIZE_PX)
            ?: createPlaceholderAvatar(
                context,
                AVATAR_SIZE_PX,
                colors.getAttrColor(R.attr.colorSecondaryContainer),
                colors.getAttrColor(R.attr.colorOnSecondaryContainer),
                R.drawable.person,
                name?.takeIf { it.isNotBlank() }?.initials()
            )
        _avatarCache = Triple(photoUri, name, avatar)
        return avatar
    }

    private fun decodePhoto(photoUri: String): Bitmap? = try {
        val uri = Uri.parse(photoUri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= AVATAR_SIZE_PX &&
            bounds.outHeight / (sample * 2) >= AVATAR_SIZE_PX
        ) sample *= 2
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    } catch (e: Exception) {
        null // no access to the photo any more: the placeholder is used
    }

    private suspend fun buildNotification(call: Call, callback: (Notification) -> Unit) {
        val phoneAccount = phones.lookupAccount(call.number)
        val number = call.number?.takeIf { it.isNotBlank() }
        val name = phoneAccount?.displayString?.takeIf { it.isNotBlank() }
            ?: number
            ?: PhoneLookupAccount.PRIVATE.displayString
        // the number is shown under the name, unless the name already is the number
        val numberLine = number?.takeIf { it != name }
        val stateLine = strings.getString(call.state.stringRes)

        // the contact's photo, or a round avatar (initials / icon) when they have none
        val avatar = loadAvatar(phoneAccount?.photoUri, phoneAccount?.name)
        val person = Person.Builder()
            .setName(name)
            .setImportant(true)
            .setIcon(IconCompat.createWithBitmap(avatar))
            .build()
        val isPopUp = _isPopUp
        val needsFullScreenIntent = _needsFullScreenIntent
        val isEnding = call.state in arrayOf(DISCONNECTED, DISCONNECTING)

        val builder = NotificationCompat.Builder(context, _channel.id)
            .setWhen(0)
            .setOngoing(true)
            .setPriority(PRIORITY)
            .setOnlyAlertOnce(true)
            .setCategory(CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentTitle(name)
            .setLargeIcon(avatar)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(_contentPendingIntent)
            .setColor(colors.getAttrColor(R.attr.colorSecondary))
            .setContentText(listOfNotNull(stateLine, numberLine).joinToString(" · "))

        if (call.isIncoming) {
            // big green Answer + big red Decline buttons (same look as Google Phone / WhatsApp)
            builder.setStyle(
                NotificationCompat.CallStyle.forIncomingCall(person, _hangupIntent, _answerIntent)
            )
            if (isPopUp || needsFullScreenIntent) {
                builder.setFullScreenIntent(_fullScreenPendingIntent, true)
            }
        } else if (!isEnding) {
            builder.setStyle(NotificationCompat.CallStyle.forOngoingCall(person, _hangupIntent))
            callAudios.isMuted?.let { isMuted ->
                if (call.isCapable(CAPABILITY_MUTE)) {
                    builder.addAction(if (isMuted) _unmuteAction else _muteAction)
                }
            }

            callAudios.isSpeakerOn?.let { isSpeakerOn ->
                builder.addAction(if (isSpeakerOn) _unspeakerAction else _speakerAction)
            }
        }

        callback.invoke(builder.build())
    }


    fun attach() {
        _isAttached = true
        calls.registerListener(this)
        callAudios.registerListener(this)
    }

    @Synchronized
    fun detach() {
        _isAttached = false
        _sequence.incrementAndGet()
        _call = null
        calls.unregisterListener(this)
        callAudios.unregisterListener(this)
        // the notification is the service's foreground notification: drop that state first
        try {
            CallService.sInstance?.stopForeground(Service.STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
            // service already gone
        }
        notificationManager.cancel(ID)
    }

    fun show(call: Call) {
        val sequence = _sequence.incrementAndGet()
        ioScope.launch {
            buildNotification(call) { notification ->
                post(notification, sequence)
            }
        }
    }

    /**
     * Call styled notifications must belong to a foreground service (or have a full screen
     * intent), so the call service is moved to the foreground with this notification. The same
     * call is used to update it later.
     */
    @Synchronized
    private fun post(notification: Notification, sequence: Int) {
        // the call ended, or a newer update is on its way
        if (!_isAttached || sequence != _sequence.get()) return
        try {
            val service = CallService.sInstance
            if (service != null) {
                service.startForeground(ID, notification)
            } else {
                notificationManager.notify(ID, notification)
            }
        } catch (e: Exception) {
            try {
                notificationManager.notify(ID, notification)
            } catch (e2: Exception) {
                // nothing more we can do: the call screen itself still works
            }
        }
    }

    fun refresh() {
        _call?.let(::show)
    }


    companion object {
        const val ID = 420
        const val PRIORITY = NotificationCompat.PRIORITY_HIGH
        private const val AVATAR_SIZE_PX = 256
        const val CHANNEL_ID_ONGOING_CALL = "cnc_ongoing_call"
        private const val CHANNEL_ID_LEGACY_ONGOING = "cnc_priority_low"
        const val CHANNEL_ID_INCOMING_CALL = "cnc_incoming_call"
    }
}