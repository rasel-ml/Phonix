package app.mrm.phonix.lib.interactor.contacts

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Nickname
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.ContactsContract.Data
import app.mrm.phonix.lib.data.model.ContactInfoItem
import app.mrm.phonix.lib.data.model.ContactInfoItem.Kind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Reads everything a contact has besides its phone numbers (those have their own repository). */
@Singleton
class ContactDetailsReader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mimeTypes = arrayOf(
        Email.CONTENT_ITEM_TYPE,
        Organization.CONTENT_ITEM_TYPE,
        StructuredPostal.CONTENT_ITEM_TYPE,
        Website.CONTENT_ITEM_TYPE,
        Nickname.CONTENT_ITEM_TYPE,
        Event.CONTENT_ITEM_TYPE,
        Note.CONTENT_ITEM_TYPE,
    )

    suspend fun read(contactId: Long): List<ContactInfoItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<ContactInfoItem>()
        try {
            context.contentResolver.query(
                Data.CONTENT_URI,
                arrayOf(Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA3, Data.DATA4),
                "${Data.CONTACT_ID} = ? AND ${Data.MIMETYPE} IN (${mimeTypes.joinToString { "?" }})",
                arrayOf(contactId.toString()) + mimeTypes,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val mime = cursor.getString(0)
                    val data1 = cursor.getString(1)?.trim().orEmpty()
                    val type = cursor.getInt(2)
                    val customLabel = cursor.getString(3)
                    val data4 = cursor.getString(4)?.trim().orEmpty()
                    val res = context.resources

                    val item = when (mime) {
                        Email.CONTENT_ITEM_TYPE -> ContactInfoItem(
                            Kind.EMAIL, data1, Email.getTypeLabel(res, type, customLabel).toString()
                        )
                        StructuredPostal.CONTENT_ITEM_TYPE -> ContactInfoItem(
                            Kind.ADDRESS, data1,
                            StructuredPostal.getTypeLabel(res, type, customLabel).toString()
                        )
                        Event.CONTENT_ITEM_TYPE -> ContactInfoItem(
                            Kind.EVENT, data1, Event.getTypeLabel(res, type, customLabel).toString()
                        )
                        // company in DATA1, job title in DATA4
                        Organization.CONTENT_ITEM_TYPE -> ContactInfoItem(
                            Kind.ORGANIZATION,
                            listOf(data1, data4).filter { it.isNotBlank() }.joinToString(" • ")
                        )
                        Website.CONTENT_ITEM_TYPE -> ContactInfoItem(Kind.WEBSITE, data1)
                        Nickname.CONTENT_ITEM_TYPE -> ContactInfoItem(Kind.NICKNAME, data1)
                        Note.CONTENT_ITEM_TYPE -> ContactInfoItem(Kind.NOTE, data1)
                        else -> null
                    }
                    if (item != null && item.value.isNotBlank()) items += item
                }
            }
        } catch (e: SecurityException) {
            // no permission to read the contacts: there is nothing to show
        }
        // the same detail is often stored once per linked account
        items.distinct().sortedBy { it.kind.ordinal }
    }
}
