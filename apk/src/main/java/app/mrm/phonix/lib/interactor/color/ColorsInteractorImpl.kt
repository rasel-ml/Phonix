package app.mrm.phonix.lib.interactor.color

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import app.mrm.phonix.R
import app.mrm.phonix.lib.util.baseobservable.BaseObservable
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ColorsInteractorImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : BaseObservable<ColorsInteractor.Listener>(), ColorsInteractor {

    private fun getThemedContext(): Context {
        val configuration = Configuration(context.resources.configuration)
        configuration.uiMode = when (AppCompatDelegate.getDefaultNightMode()) {
            AppCompatDelegate.MODE_NIGHT_NO -> Configuration.UI_MODE_NIGHT_NO
            AppCompatDelegate.MODE_NIGHT_YES -> Configuration.UI_MODE_NIGHT_YES
            else -> configuration.uiMode
        }
        return context.createConfigurationContext(configuration)
    }

    override fun getColor(colorRes: Int) = ContextCompat.getColor(getThemedContext(), colorRes)

    /** resolved in the app theme and in the theme mode the user picked (not only the system's) */
    override fun getAttrColor(colorRes: Int): Int {
        val themed = ContextThemeWrapper(getThemedContext(), R.style.PhonixTheme)
        return TypedValue().also { themed.theme.resolveAttribute(colorRes, it, true) }.data
    }
}