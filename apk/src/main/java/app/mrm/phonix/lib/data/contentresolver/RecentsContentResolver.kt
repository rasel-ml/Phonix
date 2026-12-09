package app.mrm.phonix.lib.data.contentresolver

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.CallLog
import app.mrm.phonix.lib.di.module.IoDispatcher
import app.mrm.phonix.lib.data.model.RecentAccount
import app.mrm.phonix.lib.util.SelectionBuilder
import kotlinx.coroutines.CoroutineDispatcher
import java.util.*

class RecentsContentResolver(
    private val recentId: Long? = null,
    contentResolver: ContentResolver,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) :
    BaseContentResolver<RecentAccount>(contentResolver, ioDispatcher) {

    override val uri: Uri = CallLog.Calls.CONTENT_URI
    override val filterUri: Uri? = null
    override val sortOrder: String = "${CallLog.Calls.DATE} DESC"
    override val projection: Array<String> = arrayOf(
        CallLog.Calls._ID,
        CallLog.Calls.NUMBER,
        CallLog.Calls.NUMBER_PRESENTATION,
        CallLog.Calls.DATE,
        CallLog.Calls.DURATION,
        CallLog.Calls.CACHED_NAME,
        CallLog.Calls.TYPE,
        CallLog.Calls.PHONE_ACCOUNT_ID,
        CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME
    )

    private val selectionBuilder: SelectionBuilder
        get() {
            val builder = SelectionBuilder().addSelection(CallLog.Calls._ID, recentId)
            filter?.takeIf { it.isNotEmpty() }?.let {
                val like = "%${escapeLike(it)}%"
                builder.addArgument(
                    "(${CallLog.Calls.CACHED_NAME} LIKE ? ESCAPE '\\' OR ${CallLog.Calls.NUMBER} LIKE ? ESCAPE '\\')",
                    like, like
                )
            }
            return builder
        }

    override val selection: String get() = selectionBuilder.build()

    override val selectionArgs: Array<String>? get() = selectionBuilder.args

    /** `%` and `_` typed by the user are plain characters, not wildcards */
    private fun escapeLike(text: String) =
        text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")


    @SuppressLint("Range")
    override fun convertCursorToItem(cursor: Cursor): RecentAccount {
        return RecentAccount(
            id = cursor.getLong(cursor.getColumnIndex(CallLog.Calls._ID)),
            type = cursor.getInt(cursor.getColumnIndex(CallLog.Calls.TYPE)),
            date = Date(cursor.getLong(cursor.getColumnIndex(CallLog.Calls.DATE))),
            number = cursor.getString(cursor.getColumnIndex(CallLog.Calls.NUMBER)) ?: "",
            duration = cursor.getLong(cursor.getColumnIndex(CallLog.Calls.DURATION)),
            cachedName = cursor.getString(cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)),
            phoneAccountId = cursor.getString(cursor.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)),
            phoneAccountComponent = cursor.getString(
                cursor.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME)
            )
        )
    }
}