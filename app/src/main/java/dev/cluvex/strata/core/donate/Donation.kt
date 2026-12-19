package dev.cluvex.strata.core.donate

import androidx.annotation.StringRes
import dev.cluvex.strata.R

data class Wallet(
    val id: String,
    @StringRes val networkRes: Int,
    val address: String,
    val isLink: Boolean = false,
    @StringRes val descriptionRes: Int? = null,
    val qrContent: String? = null,
    val imageRes: Int? = null,
)

object Donation {
    val originalWallets = listOf(
        Wallet("tron", R.string.settings_support_network_tron, "TRxVSHcoADZnBfztFmFb2TQopusAwWYEVR"),
        Wallet("bnb", R.string.settings_support_network_bnb, "0x20c980AEF36Aa71D0A0e7bE382AeD20b73bC6D27"),
        Wallet("ton", R.string.settings_support_network_ton, "UQAH75bXaaRUhZMwiF0ZujOXFDDmvLSPASKoOsWF0HNasiaM"),
    )

    val forkWallets = listOf(
        Wallet(
            id = "alipay",
            networkRes = R.string.settings_support_fork_alipay,
            address = "",
            isLink = true,
            descriptionRes = R.string.settings_support_fork_note,
            qrContent = "https://qr.alipay.com/fkx194307kvvcomtlpvu67a"
        ),
        Wallet(
            id = "9008",
            networkRes = R.string.settings_support_fork_9008,
            address = "",
            isLink = true,
            descriptionRes = R.string.settings_support_fork_hp10,
            imageRes = R.drawable.donation_9008,
        ),
    )
}
