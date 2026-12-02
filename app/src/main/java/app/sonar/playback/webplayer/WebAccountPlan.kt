/* SPDX-License-Identifier: GPL-3.0-only */
package app.sonar.playback.webplayer

import org.json.JSONObject

/**
 * The account's plan as the Spotify web player reports it (accountAttributes: `data.me.account` with
 * `product` and `attributes.ads`). Adapted from the web-player work this engine is ported from.
 * Returns true for a paid plan with ads off, false for FREE/OPEN or a plan that still gets ads, and
 * null when the answer does not say (a paid product with unknown ads is not guessed).
 */
internal object WebAccountPlan {
    const val QUERY_HASH = "d48062d0df0a256ff78ed9e232b83d238dcd710b371efd304b0e178b62595582"

    fun premiumFromAnswer(answer: String?): Boolean? {
        val account = runCatching {
            JSONObject(answer ?: return null).getJSONObject("data").getJSONObject("me").getJSONObject("account")
        }.getOrNull() ?: return null
        val product = account.optString("product").trim().lowercase().ifEmpty { return null }
        if (product == "free" || product == "open") return false
        val ads = account.optJSONObject("attributes")?.takeIf { it.has("ads") && !it.isNull("ads") }
            ?.optBoolean("ads") ?: return null
        return !ads
    }
}
