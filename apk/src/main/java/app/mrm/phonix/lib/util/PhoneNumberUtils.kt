package app.mrm.phonix.lib.util


import java.net.URLDecoder

object PhoneNumberUtils {
    /**
     * The number in a `tel:` link. Percent-escapes are decoded, but a plain `+` is kept as is
     * (it is the international prefix, not an encoded space).
     */
    fun numberFromDialData(dataString: String?): String =
        URLDecoder.decode((dataString ?: "").replace("+", "%2B"), "UTF-8")
            .substringAfter("tel:")
            .trim()

    fun isMmi(number: String) =
        (number.startsWith("**04") || number.startsWith("**05")) && number.endsWith("#")

    fun isUri(number: String?) =
        number != null && (number.contains("@") || number.contains("%40"))

    fun isSecretCode(number: String) =
        number.length > 8 && number.startsWith("*#*#") && number.endsWith("#*#*")
}