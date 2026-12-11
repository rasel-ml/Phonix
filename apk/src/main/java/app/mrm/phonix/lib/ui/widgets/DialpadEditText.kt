package app.mrm.phonix.lib.ui.widgets

import android.content.Context
import android.content.res.ColorStateList
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.Gravity
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.content.ContextCompat
import androidx.core.view.setPadding
import app.mrm.phonix.R
import app.mrm.phonix.lib.util.PhoneNumberUtils
import app.mrm.phonix.lib.util.getAttrColor

class DialpadEditText : AppCompatEditText {
    constructor(context: Context) : this(context, null)
    constructor(context: Context, attrs: AttributeSet? = null) : this(context, attrs, 0)
    constructor(context: Context, attrs: AttributeSet? = null, defStyleRes: Int) : super(
        context,
        attrs,
        defStyleRes
    ) {
        maxLines = 1
        isSingleLine = true
        clipToOutline = true
        gravity = Gravity.CENTER
        showSoftInputOnFocus = false
        textAlignment = TEXT_ALIGNMENT_CENTER
        inputType = InputType.TYPE_CLASS_PHONE
        background = ContextCompat.getDrawable(context, R.drawable.round_outline)
        filters = arrayOf(InputFilter { source, _, _, _, _, _ ->
            source.filter { char -> char.isDigit() || char in arrayOf('*', '#', '+') }
        })

        setPadding(resources.getDimension(R.dimen.default_spacing_small).toInt())
        canScrollHorizontally(LAYOUT_DIRECTION_RTL or LAYOUT_DIRECTION_LTR)
    }

    private var textContextMenuItemListener: TextContextMenuItemListener? = null

    fun addTextContextMenuItemListener(listener: TextContextMenuItemListener) {
       textContextMenuItemListener = listener
    }

    /** called when the user moves the cursor; the index is a position in the bare number */
    var onCursorChanged: ((Int) -> Unit)? = null

    private var _isRendering = false

    /**
     * Shows [number] with the cursor at [cursor] (a position in the bare number). The cursor is
     * kept where it was, it is not pushed to the end of the text.
     */
    fun render(number: String, cursor: Int) {
        _isRendering = true
        try {
            setText(number)
            // the text may have been reformatted (separators), so the position is translated
            setSelection(PhoneNumberUtils.displayIndexOf(text ?: "", cursor))
        } finally {
            _isRendering = false
        }
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        if (_isRendering || selStart != selEnd) return
        onCursorChanged?.invoke(PhoneNumberUtils.rawIndexOf(text ?: "", selStart))
    }

    override fun onTextContextMenuItem(id: Int): Boolean {
        if (id == android.R.id.paste) {
            textContextMenuItemListener?.onPaste()
            return true
        }
        return false
    }

    private fun getTextWatcher(onTextChangedListener: (String) -> Unit?) =
        object : TextWatcher {
            override fun afterTextChanged(p0: Editable?) {}
            override fun beforeTextChanged(p0: CharSequence?, p1: Int, p2: Int, p3: Int) {}
            override fun onTextChanged(p0: CharSequence?, p1: Int, p2: Int, p3: Int) {
                onTextChangedListener.invoke(p0.toString())
            }
        }
}

interface TextContextMenuItemListener {
    fun onPaste()
}