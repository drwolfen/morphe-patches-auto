/**
 * Copyright 2026 crackpipe
 * Hand-written for com.imdb.mobile v9.3.7.109370600 — Enable IMDb Pro.
 *
 * AppVersionHolder.Companion.isPro() gates the APK's Pro-variant behaviour: it
 * selects destination_pro_search in BottomNavigationExtensions, swaps the ad data
 * service to proIMDbAdsZukoDataService and drives the pro* navigation graph, whose
 * destinations are pro.imdb.com web pages behind a sign-in wall (the patched build
 * has no IMDb account session). It is therefore LEFT AT THE CONSUMER VALUE so title,
 * name and search clicks keep using native screens instead of bouncing to an
 * unauthenticated browser/WebView.
 *
 * AuthenticatedUserData / MapEnabledUserData / OldStyleUserData isPro() carry the
 * account-level membership flag; they are forced true for client-side surfaces that
 * read the user model instead of a server capability response. Those flags do not
 * change navigation, so they stay on.
 */

package standardrepo.morphe.patches.imdb.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import standardrepo.morphe.compatibility.Compat
import standardrepo.morphe.patches.imdb.fixes.fixDisplayThemePatch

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
    description = "Forces the account-level Pro membership flags while keeping consumer navigation (native title/name screens, no pro.imdb.com sign-in wall)."
) {
    compatibleWith(Compat.IMDB)
    dependsOn(fixDisplayThemePatch)

    execute {
        AuthenticatedUserIsProFingerprint.method.returnEarly(true)
        MapEnabledUserIsProFingerprint.method.returnEarly(true)
        OldStyleUserIsProFingerprint.method.returnEarly(true)
    }
}
