package app.mrm.phonix.lib.ui.briefcontact

import android.animation.ValueAnimator
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.View.LAYOUT_DIRECTION_LTR
import android.view.View.LAYOUT_DIRECTION_RTL
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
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
    // the existing call handler (it asks for the call permissions)
    private val phonesViewState: PhonesViewState by activityViewModels()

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

        setupRing()
        setupActionBar()

        viewState.apply {
            isFavorite.observe(this@BriefContactFragment) {
                binding.briefContactIconFav.isVisible = it
                binding.briefContactButtonFavorite.apply {
                    setImageResource(if (it) R.drawable.star else R.drawable.star_border)
                    contentDescription = getString(
                        if (it) R.string.action_unset_favorite else R.string.action_set_favorite
                    )
                }
            }

            contactName.observe(this@BriefContactFragment) {
                binding.briefContactTextName.text = it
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

        viewState.apply {
            showHistoryEvent.observe(this@BriefContactFragment) {
                it.ifNew?.let {
                    prompts.showFragment(
                        fragmentFactory.getRecentsHistoryFragment(contactName.value)
                    )
                }
            }

            confirmDeleteEvent.observe(this@BriefContactFragment) {
                it.ifNew?.let {
                    dialogs.askForValidation(R.string.explain_delete_contact) { bl ->
                        if (bl) onDeleteConfirmed()
                    }
                }
            }
        }

        binding.briefContactTextName.setOnClickListener {
            binding.briefContactTextName.text?.toString()?.takeIf { it.isNotBlank() }
                ?.let(viewState::onCopy)
        }

        // phones and details load asynchronously: keep the initial height in step with them
        binding.briefContactContent.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateVisibleHeight()
        }
        animateActionBarIn()
    }

    /** A round ring drawn completely inside its square view, so it can't be clipped or squashed. */
    private fun setupRing() {
        binding.briefContactRing.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(android.graphics.Color.TRANSPARENT)
            setStroke(
                (RING_WIDTH_DP * resources.displayMetrics.density).toInt(),
                baseActivity.getAttrColor(R.attr.colorPrimary)
            )
        }
    }

    private fun setupActionBar() {
        binding.apply {
            briefContactButtonFavorite.setOnClickListener { viewState.onFavoriteClick() }
            briefContactButtonEdit.setOnClickListener { viewState.onEditClick() }
            briefContactButtonDelete.setOnClickListener { viewState.onDeleteClick() }
            briefContactButtonHistory.setOnClickListener { viewState.onHistoryClick() }

            // the scroll area leaves this much room below itself for the bar (updated once it is measured)
            briefContactScroll.reservedHeight =
                (ACTION_BAR_ESTIMATE_DP * resources.displayMetrics.density).toInt()
            briefContactActionBar.addOnLayoutChangeListener { v, _, top, _, bottom, _, _, _, _ ->
                briefContactScroll.reservedHeight = bottom - top
            }
        }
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
            // tap copies, long press opens the dialer with the number typed in
            row.setOnClickListener { viewState.onCopy(phone.number) }
            row.setOnLongClickListener {
                viewState.onDialNumber(phone.number)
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
            row.setOnClickListener { viewState.onCopy(detail.value) }
            row.findViewById<View>(R.id.detail_action).apply {
                isVisible = detail.kind == ContactInfoItem.Kind.EMAIL
                setOnClickListener { viewState.onEmailClick(detail.value) }
            }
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

    /** Fades the bar in with the popup; it never moves, so it can't end up half out of view. */
    private fun animateActionBarIn() {
        val bar = binding.briefContactActionBar
        if (!ValueAnimator.areAnimatorsEnabled()) return
        bar.alpha = 0f
        bar.animate()
            .alpha(1f)
            .setDuration(ACTION_BAR_ANIMATION_MILLIS)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }


    companion object {
        const val ARG_CONTACT_ID = "contact_id"
        private const val MAX_VISIBLE_PHONES = 5
        private const val MAX_SCREEN_FRACTION = 0.75f
        private const val ACTION_BAR_ESTIMATE_DP = 100
        private const val RING_WIDTH_DP = 4
        private const val ACTION_BAR_ANIMATION_MILLIS = 250L

        fun newInstance(contactId: Long) = BriefContactFragment().apply {
            arguments = Bundle().apply {
                putLong(ARG_CONTACT_ID, contactId)
            }
        }
    }
}
