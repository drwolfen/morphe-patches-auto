/**
 * Copyright 2026 crackpipe
 * Hand-written for com.imdb.mobile v9.3.7.109370600 — Enable IMDb Pro.
 *
 * AppVersionHolder.Companion.isPro() gates the APK's Pro-variant behaviour:
 * it selects destination_pro_search in BottomNavigationExtensions, swaps the ad
 * data service to proIMDbAdsZukoDataService and drives the pro* navigation graph.
 * The consumer build ships APP_VARIANT_TYPE = CONSUMER, so isPro -> true with a
 * consistent isConsumer -> false enables those Pro paths without lying twice.
 *
 * AuthenticatedUserData / MapEnabledUserData / OldStyleUserData isPro() carry the
 * account-level membership flag; they are forced true for client-side surfaces
 * that read the user model instead of a server capability response.
 */

package standardrepo.morphe.patches.imdb.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import standardrepo.morphe.compatibility.Compat
import standardrepo.morphe.patches.imdb.fixes.fixDisplayThemePatch

object IsProVariantFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/application/AppVersionHolder\$Companion;",
    returnType = "Z",
    name = "isPro"
)

object IsConsumerVariantFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/application/AppVersionHolder\$Companion;",
    returnType = "Z",
    name = "isConsumer"
)

object AuthenticatedUserIsProFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/auth/AuthenticatedUserData;",
    returnType = "Z",
    name = "isPro"
)

object MapEnabledUserIsProFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/auth/MapEnabledUserData;",
    returnType = "Z",
    name = "isPro"
)

object OldStyleUserIsProFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/auth/OldStyleUserData;",
    returnType = "Z",
    name = "isPro"
)

val enablePremiumPatch = bytecodePatch(
    name = "Enable IMDb Pro",
    description = "Enables the IMDb Pro app-variant paths and account-level Pro membership flags."
) {
    compatibleWith(Compat.IMDB)
    dependsOn(fixDisplayThemePatch)

    execute {
        IsProVariantFingerprint.method.returnEarly(true)
        // Keep the variant predicates consistent: a real Pro build is not consumer.
        IsConsumerVariantFingerprint.method.apply {
            addInstructions(0, """
                const/4 v0, 0x0
                return v0
            """)
        }
        AuthenticatedUserIsProFingerprint.method.returnEarly(true)
        MapEnabledUserIsProFingerprint.method.returnEarly(true)
        OldStyleUserIsProFingerprint.method.returnEarly(true)
    }
}
