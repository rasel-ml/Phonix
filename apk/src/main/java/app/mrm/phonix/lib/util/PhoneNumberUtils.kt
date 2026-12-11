package app.mrm.phonix.lib.util


import java.net.URLDecoder

object PhoneNumberUtils {
    /** the characters a dialed number is made of */
    fun isDialChar(char: Char) = char in '0'..'9' || char == '+' || char == '*' || char == '#'

    /**
     * Where a cursor in the *displayed* text is in the bare number: the number of dialed
     * characters before it. The display may contain separators (spaces, dashes) the number doesn't.
     */
    fun rawIndexOf(displayed: CharSequence, position: Int): Int =
        displayed.take(position.coerceIn(0, displayed.length)).count(::isDialChar)

    /** The inverse of [rawIndexOf]: the display position right after the [rawIndex]-th character. */
    fun displayIndexOf(displayed: CharSequence, rawIndex: Int): Int {
        if (rawIndex <= 0) return 0
        var seen = 0
        displayed.forEachIndexed { index, char ->
            if (isDialChar(char) && ++seen == rawIndex) return index + 1
        }
        return displayed.length
    }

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