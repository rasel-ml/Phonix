package app.mrm.phonix.lib.ui.dialpad

import android.content.ClipboardManager
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import app.mrm.phonix.lib.interactor.audio.AudiosInteractor
import app.mrm.phonix.lib.interactor.permission.PermissionsInteractor
import app.mrm.phonix.lib.interactor.preferences.PreferencesInteractor
import app.mrm.phonix.lib.ui.permissioned.PermissionedViewState
import app.mrm.phonix.lib.util.PhoneNumberUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
open class DialpadViewState @Inject constructor(
    permissions: PermissionsInteractor,
    private val audios: AudiosInteractor,
    private val preferences: PreferencesInteractor,
    private val clipboardManager: ClipboardManager,
) :
    PermissionedViewState(permissions) {

    private val _char = MutableLiveData<Char>()
    protected val _text = MutableLiveData("")

    val char = _char as LiveData<Char>
    val text = _text as LiveData<String>

    private var _cursor = 0

    /** where the cursor is in [text], 0..text.length */
    val cursor get() = _cursor

    /** Replaces the whole number; the cursor goes to the end. */
    fun onTextChanged(text: String) = onInputChanged(text, text.length)

    /** Sets the number and where the cursor is in it. */
    open fun onInputChanged(text: String, cursor: Int) {
        _cursor = cursor.coerceIn(0, text.length)
        _text.value = text
    }

    /** The user moved the cursor (a tap or a drag of the cursor handle). */
    fun onCursorChanged(cursor: Int) {
        _cursor = cursor.coerceIn(0, text.value.orEmpty().length)
    }

    /** Types [chars] at the cursor, which then moves behind them. */
    protected fun insertAtCursor(chars: String) {
        val current = text.value.orEmpty()
        val at = _cursor.coerceIn(0, current.length)
        onInputChanged(current.substring(0, at) + chars + current.substring(at), at + chars.length)
    }

    /** Deletes the character before the cursor; at the very start there is nothing to delete. */
    protected fun deleteBeforeCursor() {
        val current = text.value.orEmpty()
        val at = _cursor.coerceIn(0, current.length)
        if (at == 0) return
        onInputChanged(current.removeRange(at - 1, at), at - 1)
    }

    open fun onCharClick(char: Char) {
        _char.value = char
        if (preferences.isDialpadTones) audios.playToneByChar(char)
        if (preferences.isDialpadVibrate) audios.vibrate(AudiosInteractor.SHORT_VIBRATE_LENGTH)
        insertAtCursor(char.toString())
    }

    open fun onLongKeyClick(char: Char) = true

    open fun onTextPasted() {
        val item = clipboardManager.primaryClip?.getItemAt(0)
        val pasted = item?.text?.toString().orEmpty().filter(PhoneNumberUtils::isDialChar)
        insertAtCursor(pasted)
    }
}

