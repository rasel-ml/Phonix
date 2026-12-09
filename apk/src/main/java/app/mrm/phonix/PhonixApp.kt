package app.mrm.phonix

import android.app.Application
import androidx.preference.PreferenceManager
import app.mrm.phonix.lib.interactor.preferences.PreferencesInteractor
import app.mrm.phonix.lib.interactor.theme.ThemesInteractor
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
open class PhonixApp : Application() {
    @Inject lateinit var themes: ThemesInteractor
    @Inject lateinit var preferences: PreferencesInteractor

    override fun onCreate() {
        super.onCreate()
        preferences.setDefaultValues()
        PreferenceManager.setDefaultValues(this, R.xml.preferences_phonix, false)
        themes.applyThemeMode(preferences.themeMode)
    }
}
