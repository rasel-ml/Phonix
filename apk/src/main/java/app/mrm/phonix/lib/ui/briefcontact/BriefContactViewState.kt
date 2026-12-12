package app.mrm.phonix.lib.ui.briefcontact

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import app.mrm.phonix.lib.data.model.ContactAccount
import app.mrm.phonix.lib.data.model.ContactInfoItem
import app.mrm.phonix.lib.data.model.PhoneAccount
import app.mrm.phonix.lib.data.repository.phones.PhonesRepository
import app.mrm.phonix.lib.interactor.contacts.ContactDetailsReader
import app.mrm.phonix.lib.interactor.contacts.ContactsInteractor
import app.mrm.phonix.lib.interactor.navigation.NavigationsInteractor
import app.mrm.phonix.lib.ui.base.BaseViewState
import app.mrm.phonix.R
import app.mrm.phonix.lib.interactor.permission.PermissionsInteractor
import app.mrm.phonix.lib.util.LiveEvent
import app.mrm.phonix.lib.util.MutableLiveEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BriefContactViewState @Inject constructor(
    private val contacts: ContactsInteractor,
    private val phonesRepository: PhonesRepository,
    private val detailsReader: ContactDetailsReader,
    private val navigations: NavigationsInteractor,
    private val permissions: PermissionsInteractor,
    private val clipboardManager: ClipboardManager,
) : BaseViewState() {
    private var contact: ContactAccount? = null

    private val _contactId = MutableLiveData<Long>()
    private val _contactImage = MutableLiveData<android.net.Uri>()
    private val _isFavorite = MutableLiveData<Boolean>()
    private val _contactName = MutableLiveData<String?>()
    private val _phones = MutableLiveData<List<PhoneAccount>>(emptyList())
    private val _showHistoryEvent = MutableLiveEvent()
    private val _confirmDeleteEvent = MutableLiveEvent()
    private val _details = MutableLiveData<List<ContactInfoItem>>(emptyList())

    val contactId = _contactId as LiveData<Long>
    val contactImage = _contactImage as LiveData<android.net.Uri>
    val isFavorite = _isFavorite as LiveData<Boolean>
    val contactName = _contactName as LiveData<String?>
    val phones = _phones as LiveData<List<PhoneAccount>>
    val details = _details as LiveData<List<ContactInfoItem>>
    val showHistoryEvent = _showHistoryEvent as LiveEvent
    val confirmDeleteEvent = _confirmDeleteEvent as LiveEvent


    fun onContactId(contactId: Long) {
        _contactId.value = contactId
        viewModelScope.launch {
            contacts.getContact(contactId).collect {
                contact = it
                _contactName.value = it?.name
                _isFavorite.value = it?.starred == true
                it?.photoUri?.let { uri ->
                    _contactImage.value = android.net.Uri.parse(uri)
                }
                // emails, addresses... can change together with the contact
                _details.value = detailsReader.read(contactId)
            }
        }
        viewModelScope.launch {
            phonesRepository.getPhones(contactId, null).collect { _phones.value = it }
        }
    }

    fun onSmsClick(number: String) {
        navigations.sendSMS(number)
    }

    fun onEditClick() {
        contactId.value?.let(navigations::editContact)
    }

    /** Stars or unstars the contact. The popup stays open and the star changes right away. */
    fun onFavoriteClick() {
        val id = contactId.value ?: return
        val newValue = _isFavorite.value != true
        _isFavorite.value = newValue
        viewModelScope.launch(Dispatchers.IO) {
            try {
                contacts.toggleContactFavorite(id, newValue)
            } catch (e: SecurityException) {
                launch(Dispatchers.Main) {
                    _isFavorite.value = !newValue
                    onError(R.string.error_no_permissions_edit_contacts)
                }
            }
        }
    }

    fun onDeleteClick() {
        _confirmDeleteEvent.call()
    }

    fun onDeleteConfirmed() {
        permissions.runWithPermissions(arrayOf(Manifest.permission.WRITE_CONTACTS), {
            contactId.value?.let(contacts::deleteContact)
            onFinish()
        }, {
            onError(R.string.error_no_permissions_edit_contacts)
        })
    }

    fun onHistoryClick() {
        _showHistoryEvent.call()
    }

    fun onCopy(value: String) {
        clipboardManager.setPrimaryClip(ClipData.newPlainText("Contact detail", value))
        onMessage(R.string.copied_to_clipboard)
    }

    /** Long press on a number: the dialer opens with it typed in, nothing is called. */
    fun onDialNumber(number: String) {
        navigations.dialNumber(number)
        onFinish()
    }

    fun onEmailClick(address: String) {
        navigations.sendEmail(address)
    }
}
