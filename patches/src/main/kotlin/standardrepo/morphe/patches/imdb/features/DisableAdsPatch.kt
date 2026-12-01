/**
 * Copyright 2026 crackpipe
 * Hand-written for com.imdb.mobile v9.3.7.109370600 — Disable Ads.
 *
 * Two independent ad pipelines feed the consumer app:
 *
 *  1. List inline ads (banner rows inside list pages): BaseListInlineAdsLoader.injectAds
 *     wraps the item flow and emits AdListItem placeholders at computed indices. Returning
 *     the source flow untouched removes every inline slot, including the ones whose Dagger
 *     wiring selects the ads-enabled BaseListInlineAdsInfo.
 *
 *  2. Page-framework ad widgets (home / title / name / search cards, both view- and
 *     compose-based via ComposeMultiSourceAdWidget extends MultiSourceAdWidget):
 *     MultiSourceAdWidget.populateAd() is the single funnel that renders GAM (Google),
 *     APS/Amazon or empty models into the HtmlCardView binding. Returning early keeps the
 *     card blank so the widget collapses instead of drawing a creative.
 */

package standardrepo.morphe.patches.imdb.features

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import standardrepo.morphe.compatibility.Compat

object BaseListInlineAdsInjectFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/listframework/BaseListInlineAdsLoader;",
    returnType = "Lkotlinx/coroutines/flow/Flow;",
    parameters = listOf("Lkotlinx/coroutines/flow/Flow;", "Lcom/imdb/mobile/listframework/ads/ListInlineAdsInfo;"),
    name = "injectAds"
)

object MultiSourceAdWidgetPopulateFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/pageframework/common/multisource/MultiSourceAdWidget;",
    returnType = "V",
    parameters = listOf("Lcom/imdb/mobile/redux/common/ads/multisource/MultiSourceAdCollectionModel;"),
    name = "populateAd"
)

val disableAdsPatch = bytecodePatch(
    name = "Disable Ads",
    description = "Removes inline list ads and page-framework ad cards (GAM / Amazon APS)."
) {
    compatibleWith(Compat.IMDB)

    execute {
        // injectAds(sourceFlow, inlineAdsInfo): hand the untouched flow back.
        BaseListInlineAdsInjectFingerprint.method.apply {
            removeInstructions(0, implementation!!.instructions.size)
            addInstructions(0, """
                return-object p1
            """)
        }
        MultiSourceAdWidgetPopulateFingerprint.method.returnEarly()
    }
}
