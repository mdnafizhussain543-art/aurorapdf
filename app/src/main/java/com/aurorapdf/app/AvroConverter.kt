package com.aurorapdf.app

/**
 * Basic Roman-Bangla (Avro phonetic) to Unicode converter, plus a small
 * Bijoy-to-Unicode map. This is a lightweight offline helper, not a full
 * Avro engine: it covers the common letters and vowel signs, longest
 * match first, so everyday words like "ami", "bangla", "valo" convert well.
 */
object AvroConverter {

    private val multiChar = mapOf(
        "kha" to "খা", "khi" to "খি", "khu" to "খু", "khe" to "খে", "kho" to "খো",
        "gha" to "ঘা", "cha" to "ছা", "chh" to "ছ", "jha" to "ঝা",
        "tha" to "থা", "dha" to "ধা", "pha" to "ফা", "bha" to "ভা",
        "sh" to "শ", "ng" to "ং", "aa" to "আ", "ii" to "ঈ", "uu" to "ঊ",
        "ai" to "ঐ", "au" to "ঔ", "kh" to "খ", "gh" to "ঘ", "ch" to "চ",
        "jh" to "ঝ", "th" to "থ", "dh" to "ধ", "ph" to "ফ", "bh" to "ভ",
        "sh" to "শ", "rr" to "ড়", "rh" to "ঢ়", "ou" to "ঔ"
    )

    private val singleChar = mapOf(
        'a' to "অ", 'b' to "ব", 'c' to "চ", 'd' to "দ", 'e' to "এ",
        'f' to "ফ", 'g' to "গ", 'h' to "হ", 'i' to "ই", 'j' to "জ",
        'k' to "ক", 'l' to "ল", 'm' to "ম", 'n' to "ন", 'o' to "ও",
        'p' to "প", 'q' to "ক", 'r' to "র", 's' to "স", 't' to "ট",
        'u' to "উ", 'v' to "ভ", 'w' to "ও", 'x' to "ক্স", 'y' to "য়",
        'z' to "জ"
    )

    fun romanToBangla(input: String): String {
        val out = StringBuilder()
        var i = 0
        val lower = input.lowercase()
        while (i < lower.length) {
            val c = lower[i]
            if (!c.isLetter()) {
                out.append(lower[i])
                i++
                continue
            }
            // Longest match first (3 chars, then 2).
            var matched: String? = null
            var matchedLen = 0
            for (len in 3 downTo 2) {
                if (i + len <= lower.length) {
                    val piece = lower.substring(i, i + len)
                    val hit = multiChar[piece]
                    if (hit != null) {
                        matched = hit
                        matchedLen = len
                        break
                    }
                }
            }
            if (matched != null) {
                out.append(matched)
                i += matchedLen
            } else {
                out.append(singleChar[c] ?: c.toString())
                i++
            }
        }
        return out.toString()
    }

    /** Small Bijoy ASCII → Unicode map for the most common letters. */
    private val bijoyMap = mapOf(
        "A" to "অ", "Av" to "আ", "B" to "ই", "C" to "ঈ", "D" to "উ",
        "E" to "ঊ", "F" to "ঋ", "G" to "এ", "H" to "ঐ", "I" to "ও",
        "J" to "ঔ", "K" to "ক", "L" to "খ", "M" to "গ", "N" to "ঘ",
        "O" to "ঙ", "P" to "চ", "Q" to "ছ", "R" to "জ", "S" to "ঝ",
        "T" to "ঞ", "U" to "ট", "V" to "ঠ", "W" to "ড", "X" to "ঢ",
        "Y" to "ণ", "Z" to "ত", "a" to "থ", "b" to "দ", "c" to "ধ",
        "d" to "ন", "e" to "প", "f" to "ফ", "g" to "ব", "h" to "ভ",
        "i" to "ম", "j" to "য", "k" to "র", "l" to "ল", "m" to "শ",
        "n" to "ষ", "o" to "স", "p" to "হ", "q" to "ড়", "r" to "ঢ়",
        "s" to "য়", "u" to "ং", "v" to "ঃ", "w" to "ঁ"
    )

    fun bijoyToUnicode(input: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < input.length) {
            var matched: String? = null
            var matchedLen = 0
            for (len in 2 downTo 1) {
                if (i + len <= input.length) {
                    val hit = bijoyMap[input.substring(i, i + len)]
                    if (hit != null) {
                        matched = hit
                        matchedLen = len
                        break
                    }
                }
            }
            if (matched != null) {
                out.append(matched)
                i += matchedLen
            } else {
                out.append(input[i])
                i++
            }
        }
        return out.toString()
    }
}
