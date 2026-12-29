package com.music.bitchord

/**
 * Fork v11: the BitChord + community links shown at the foot of
 * Settings, as pills in one row: GitHub, Discord, Reddit. A null
 * URL would show its pill disabled as "Coming soon"; all three are
 * live now. No invented links.
 */
object ForkLinks {
    /** the fork's fork repo, live since v12. */
    val GITHUB: String? = "https://github.com/d-milkm4n/BitChord-Plus"

    /** The fork's Discord server. */
    val DISCORD: String? = "https://discord.gg/reuPGdHFR"

    /** The fork's Reddit community. */
    val REDDIT: String? = "https://www.reddit.com/r/BitChordPlus"

    /** the fork's PayPal donation link, shown at the foot of Settings. */
    const val PAYPAL = "https://www.paypal.me/DiegoRushh"

    /** The original project, untouched. */
    const val ORIGINAL_GITHUB = "https://github.com/TeamBitChord/BitChord"
    const val ORIGINAL_DEVELOPER = "https://github.com/kushagrasinghx"
    const val ORIGINAL_DISCORD = "https://discord.gg/pDdKfrdHY6"
    const val ORIGINAL_WEBSITE = "https://bitchord.kushagrasingh.in/"
    const val LICENSE = "https://github.com/TeamBitChord/BitChord/blob/main/LICENSE"
}
