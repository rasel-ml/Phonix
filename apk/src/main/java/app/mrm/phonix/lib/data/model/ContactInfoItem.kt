package app.mrm.phonix.lib.data.model

/** One extra detail of a contact besides its phone numbers: an email, an address, a company... */
data class ContactInfoItem(
    val kind: Kind,
    val value: String,
    val label: String? = null
) {
    /** The declaration order is the order the details are shown in. */
    enum class Kind { ORGANIZATION, EMAIL, ADDRESS, WEBSITE, NICKNAME, EVENT, NOTE }
}
