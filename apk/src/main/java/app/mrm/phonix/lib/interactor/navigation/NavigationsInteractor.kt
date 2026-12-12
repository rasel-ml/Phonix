package app.mrm.phonix.lib.interactor.navigation

import app.mrm.phonix.lib.interactor.base.BaseInteractor
import app.mrm.phonix.lib.ui.base.BaseActivity

interface NavigationsInteractor : BaseInteractor<NavigationsInteractor.Listener> {
    interface Listener

    fun donate()
    fun goToAppGithub()
    fun manageBlockedNumber()
    fun goToLauncherActivity()
    fun sendSMS(number: String?)
    fun openWhatsapp(number: String?)
    /** Opens the dialer with [number] typed in, without calling it. */
    fun dialNumber(number: String)
    /** Opens the email app with a new message to [address]. */
    fun sendEmail(address: String)
    fun addContact(number: String)
    fun viewContact(contactId: Long)
    fun editContact(contactId: Long)
    fun goToActivity(activityClass: Class<out BaseActivity<*>>)
}