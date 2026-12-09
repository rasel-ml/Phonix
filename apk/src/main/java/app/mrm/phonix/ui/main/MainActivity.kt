package app.mrm.phonix.ui.main

import android.content.Intent
import android.view.MotionEvent
import androidx.activity.viewModels
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import app.mrm.phonix.lib.interactor.preferences.PreferencesInteractor.Companion.Page
import app.mrm.phonix.lib.interactor.prompt.PromptsInteractor
import app.mrm.phonix.lib.interactor.screen.ScreensInteractor
import app.mrm.phonix.lib.ui.base.BaseActivity
import app.mrm.phonix.lib.ui.contacts.ContactsViewState
import app.mrm.phonix.lib.ui.dialer.DialerViewState
import app.mrm.phonix.lib.ui.recents.RecentsViewState
import app.mrm.phonix.R
import app.mrm.phonix.databinding.MainBinding
import app.mrm.phonix.di.factory.fragment.FragmentFactory
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import app.mrm.phonix.lib.di.factory.fragment.FragmentFactory as LibFragmentFactory

@AndroidEntryPoint
class MainActivity : BaseActivity<MainViewState>() {
    override val contentView by lazy { binding.root }
    override val viewState: MainViewState by viewModels()

    private val _dialerViewState: DialerViewState by viewModels()
    private val recentsViewState: RecentsViewState by viewModels()
    private val contactsViewState: ContactsViewState by viewModels()
    private val binding by lazy { MainBinding.inflate(layoutInflater) }
    private val _pages by lazy { MainPages.order(preferences) }
    private val _fragments by lazy {
        _pages.map { page ->
            when (page) {
                Page.CONTACTS -> _contactsFragment
                Page.RECENTS -> _recentsFragment
            }
        }
    }
    private val _recentsFragment by lazy { libFragmentFactory.getRecentsFragment() }
    private val _contactsFragment by lazy { libFragmentFactory.getContactsFragment() }

    @Inject lateinit var prompts: PromptsInteractor
    @Inject lateinit var screens: ScreensInteractor
    @Inject lateinit var fragmentFactory: FragmentFactory
    @Inject lateinit var libFragmentFactory: LibFragmentFactory


    override fun onSetup() {
        screens.disableKeyboard()

        binding.apply {
            mainTabs.viewPager = mainViewPager
            mainTabs.setHeadersResList(_pages.map { it.titleRes }.toTypedArray())

            mainMenuButton.setOnClickListener {
                viewState.onMenuClick()
            }

            mainDialpadButton.setOnClickListener {
                viewState.onDialpadFabClick()
            }

            mainSearchBar.setOnTextChangedListener { st ->
                contactsViewState.onFilterChanged(st)
                recentsViewState.onFilterChanged(st)
            }

            mainSearchBar.editText?.setOnFocusChangeListener { _, hasFocus ->
                viewState.onSearchFocusChange(hasFocus)
            }

            mainViewPager.adapter = object : FragmentStateAdapter(this@MainActivity) {
                override fun getItemCount() = _fragments.size
                override fun createFragment(position: Int) = _fragments[position]
            }

            mainViewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    viewState.onPageSelected(position)
                }
            })
        }

        viewState.apply {
            searchText.observe(this@MainActivity) {
                binding.mainSearchBar.text = it
            }

            searchHint.observe(this@MainActivity) {
                binding.mainSearchBar.hint = it.toString()
            }

            currentPageIndex.observe(this@MainActivity) {
                binding.mainViewPager.currentItem = it
            }

            isSearching.observe(this@MainActivity) {
                if (it) binding.root.transitionToState(R.id.constraint_set_main_collapsed)
            }

            showMenuEvent.observe(this@MainActivity) { ev ->
                ev.ifNew?.let { prompts.showFragment(fragmentFactory.getSettingsFragment()) }
            }

            showDialerEvent.observe(this@MainActivity) { ev ->
                ev.ifNew?.let {
                    prompts.showFragment(libFragmentFactory.getDialerFragment())
                    _dialerViewState.onTextChanged(it)
                }
            }
        }

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_DIAL, Intent.ACTION_VIEW -> viewState.onViewIntent(intent)
            Intent.ACTION_CALL_BUTTON -> viewState.onDialpadFabClick()
        }
    }


    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        screens.ignoreEditTextFocus(event)
        return super.dispatchTouchEvent(event)
    }
}