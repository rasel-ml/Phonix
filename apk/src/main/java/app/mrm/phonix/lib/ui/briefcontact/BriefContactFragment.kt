package app.mrm.phonix.lib.ui.briefcontact

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.View.LAYOUT_DIRECTION_LTR
import android.view.View.LAYOUT_DIRECTION_RTL
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import app.mrm.phonix.R
import app.mrm.phonix.databinding.BriefContactBinding
import app.mrm.phonix.lib.data.model.ContactInfoItem
import app.mrm.phonix.lib.data.model.PhoneAccount
import android.provider.ContactsContract.CommonDataKinds.Phone
import app.mrm.phonix.lib.interactor.dialog.DialogsInteractor
import app.mrm.phonix.lib.interactor.prompt.PromptsInteractor
import app.mrm.phonix.lib.interactor.telecom.CallStarter
import app.mrm.phonix.lib.ui.base.BaseFragment
import app.mrm.phonix.lib.ui.briefcontact.menu.BriefContactMenuViewState
import app.mrm.phonix.lib.ui.phones.PhonesViewState
import app.mrm.phonix.lib.ui.widgets.MaxHeightNestedScrollView
import app.mrm.phonix.lib.util.createPlaceholderAvatar
import app.mrm.phonix.lib.util.getAttrColor
import app.mrm.phonix.lib.util.isRTL
import com.squareup.picasso.Picasso
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
open class BriefContactFragment @Inject constructor() : BaseFragment<BriefContactViewState>() {
    override val contentView by lazy { binding.root }
    override val viewState: BriefContactViewState by viewModels()

    protected val binding by lazy { BriefContactBinding.inflate(layoutInflater) }
    // The call, copy and favorite / delete / history handlers already live in these two.
    private val phonesViewState: PhonesViewState by activityViewModels()
    private val menuViewState: BriefContactMenuViewState by activityViewModels()

    @Inject lateinit var prompts: PromptsInteractor
    @Inject lateinit var dialogs: DialogsInteractor
    @Inject lateinit var callStarter: CallStarter


    override fun onSetup() {
        // shown until (and unless) the contact's photo is loaded
        binding.briefContactImage.setImageBitmap(
            createPlaceholderAvatar(
                baseActivity,
                resources.getDimensionPixelSize(R.dimen.image_size_big),
                baseActivity.getAttrColor(R.attr.colorSecondaryContainer),
                baseActivity.getAttrColor(R.attr.colorOnSecondaryContainer),
                R.drawable.person
            )
        )

        setupActionBar()

        viewState.apply {
            isFavorite.observe(this@BriefContactFragment) {
                menuViewState.onIsFavorite(it)
                binding.briefContactIconFav.isVisible = it
                bindAction(
                    binding.briefContactActionFavorite.root,
                    if (it) R.drawable.star else R.drawable.star_border,
                    if (it) R.string.action_unset_favorite else R.string.action_set_favorite,
                )
            }

            contactName.observe(this@BriefContactFragment) {
                binding.briefContactTextName.text = it
                it?.let(menuViewState::onContactName)
                binding.briefContactHeader.layoutDirection =
                    if (it?.isRTL() == true) LAYOUT_DIRECTION_RTL else LAYOUT_DIRECTION_LTR
            }

            contactImage.observe(this@BriefContactFragment) {
                Picasso.with(baseActivity).load(it).into(binding.briefContactImage)
            }

            phones.observe(this@BriefContactFragment, ::showPhones)
            details.observe(this@BriefContactFragment, ::showDetails)

            onContactId(args.getLong(ARG_CONTACT_ID))
        }

        phonesViewState.callEvent.observe(this@BriefContactFragment) {
            it.ifNew?.let(callStarter::call)
        }

        menuViewState.apply {
            finishEvent.observe(this@BriefContactFragment) {
                viewState.onFinish()
            }

            showHistoryEvent.observe(this@BriefContactFragment) {
                it.ifNew?.let {
                    prompts.showFragment(
                        fragmentFactory.getRecentsHistoryFragment(menuViewState.contactName.value)
                    )
                }
            }

            confirmDeleteEvent.observe(this@BriefContactFragment) {
                it.ifNew?.let {
                    dialogs.askForValidation(R.string.explain_delete_contact) { bl ->
                        if (bl) menuViewState.onDelete()
                    }
                }
            }

            onContactId(args.getLong(ARG_CONTACT_ID))
        }

        // phones and details load asynchronously: keep the initial height in step with them
        binding.briefContactContent.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateVisibleHeight()
        }
        animateActionBarIn()
    }

    private fun setupActionBar() {
        binding.apply {
            bindAction(briefContactActionEdit.root, R.drawable.edit, R.string.content_description_edit)
            bindAction(briefContactActionDelete.root, R.drawable.delete, R.string.action_delete_contact)
            bindAction(briefContactActionHistory.root, R.drawable.history, R.string.action_show_history)

            briefContactActionFavorite.root.setOnClickListener {
                menuViewState.onSetFavorite(viewState.isFavorite.value != true)
            }
            briefContactActionEdit.root.setOnClickListener { viewState.onEditClick() }
            briefContactActionDelete.root.setOnClickListener {
                menuViewState.onMenuItemClick(R.id.menu_brief_contact_delete)
            }
            briefContactActionHistory.root.setOnClickListener { menuViewState.onShowHistory() }
        }
    }

    private fun bindAction(action: View, @DrawableRes icon: Int, @StringRes label: Int) {
        action.findViewById<ImageView>(R.id.action_icon).setImageResource(icon)
        action.findViewById<TextView>(R.id.action_label).setText(label)
        action.contentDescription = getString(label)
    }

    private fun showPhones(phones: List<PhoneAccount>) {
        val container = binding.briefContactPhones
        container.removeAllViews()
        phones.forEach { phone ->
            val row = LayoutInflater.from(container.context)
                .inflate(R.layout.brief_contact_phone, container, false)
            row.findViewById<TextView>(R.id.phone_number).text = phone.number
            row.findViewById<TextView>(R.id.phone_label).text =
                Phone.getTypeLabel(resources, phone.type, phone.label)
            row.findViewById<View>(R.id.phone_call).setOnClickListener {
                phonesViewState.onItemRightClick(phone)
            }
            row.findViewById<View>(R.id.phone_sms).setOnClickListener {
                viewState.onSmsClick(phone.number)
            }
            row.setOnLongClickListener {
                phonesViewState.onItemLongClick(phone)
                true
            }
            container.addView(row)
        }
    }

    private fun showDetails(details: List<ContactInfoItem>) {
        val container = binding.briefContactDetails
        container.removeAllViews()
        details.forEach { detail ->
            val row = LayoutInflater.from(container.context)
                .inflate(R.layout.brief_contact_detail, container, false)
            row.findViewById<ImageView>(R.id.detail_icon).setImageResource(iconOf(detail.kind))
            row.findViewById<TextView>(R.id.detail_value).text = detail.value
            row.findViewById<TextView>(R.id.detail_label).apply {
                text = detail.label
                isVisible = !detail.label.isNullOrBlank()
            }
            container.addView(row)
        }
    }

    @DrawableRes
    private fun iconOf(kind: ContactInfoItem.Kind) = when (kind) {
        ContactInfoItem.Kind.ORGANIZATION -> R.drawable.corporate_fare
        ContactInfoItem.Kind.EMAIL -> R.drawable.mail
        ContactInfoItem.Kind.ADDRESS -> R.drawable.location_on
        ContactInfoItem.Kind.WEBSITE -> R.drawable.link
        ContactInfoItem.Kind.NICKNAME -> R.drawable.person
        ContactInfoItem.Kind.EVENT -> R.drawable.event
        ContactInfoItem.Kind.NOTE -> R.drawable.notes
    }

    /**
     * The popup opens showing the photo, the name and (up to [MAX_VISIBLE_PHONES] of) the phone
     * numbers. Everything else, more numbers included, waits below and is reached by scrolling.
     */
    private fun updateVisibleHeight() {
        val scroll: MaxHeightNestedScrollView = binding.briefContactScroll
        val phones = binding.briefContactPhones
        val screenLimit = (resources.displayMetrics.heightPixels * MAX_SCREEN_FRACTION).toInt()
        val limit = if (phones.childCount == 0) {
            screenLimit
        } else {
            val lastShown = phones.getChildAt(minOf(phones.childCount, MAX_VISIBLE_PHONES) - 1)
            minOf(screenLimit, phones.top + lastShown.bottom + phones.paddingBottom)
        }
        scroll.maxVisibleHeight = limit
    }

    private fun animateActionBarIn() {
        val bar = binding.briefContactActionBar
        if (!ValueAnimator.areAnimatorsEnabled()) return
        bar.alpha = 0f
        bar.translationY = ACTION_BAR_SLIDE_DP * resources.displayMetrics.density
        bar.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(ACTION_BAR_ANIMATION_MILLIS)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }


    companion object {
        const val ARG_CONTACT_ID = "contact_id"
        private const val MAX_VISIBLE_PHONES = 5
        private const val MAX_SCREEN_FRACTION = 0.75f
        private const val ACTION_BAR_SLIDE_DP = 24
        private const val ACTION_BAR_ANIMATION_MILLIS = 250L

        fun newInstance(contactId: Long) = BriefContactFragment().apply {
            arguments = Bundle().apply {
                putLong(ARG_CONTACT_ID, contactId)
            }
        }
    }
}
