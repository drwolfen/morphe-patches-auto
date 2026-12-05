/**
 * Copyright 2026 crackpipe
 * Hand-written for wsj.reader_sp v15.14.0.44975.
 */

package standardrepo.morphe.patches.reader_sp.premium

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import standardrepo.morphe.compatibility.Compat

/**
 * Enable subscriber access (unlimited articles, no article paywall).
 *
 * 15.14.0 splits the decision in two layers:
 * - PaywallDecisionResponseJsonKt.toPaywallDecision maps the GraphQL response to a domain
 *   `PaywallDecision(jwt: String, accessGranted: Z, paywall: Paywall,
 *    pianoAuthSyncJwt: String, abUuid: String)`. It computes `accessGranted` as "jwt non-empty"
 *   and moves it into constructor arg v2 right before invoke-direct/range {v0..v5}; both branches
 *   (ab-uuid null / present) converge on that move. Replacing only that one `move v2, v4` with
 *   `const/4 v2, 0x1` keeps every server-provided field intact (real jwt/piano/ab uuid are still
 *   forwarded to Piano + analytics), so downstream fetches that reuse the decision token keep
 *   working while the article roadblock sees a granted subscription.
 * - DJAccessControlService.hasPrimaryAccess() recomputes the same entitlement through the
 *   SUBSCRIPTION AccessType and gates markets/watchlist/ePaper-style surfaces;
 *   isRegistrationGated() draws the sign-in wall over them. Pin both to unlocked/false.
 */
val enablePremiumPatch = bytecodePatch(
    name = "Enable Super",
    description = "Unlocks The Wall Street Journal subscriber access: full articles without paywall, plus markets, watchlist and ePaper gating that reads the primary-access predicate."
) {
    compatibleWith(Compat.READER_SP)

    execute {
        // 1. Domain decision mapper -> force only the boolean arg, preserve all server fields.
        PaywallDecisionMapperFingerprint.method.apply {
            var patched = false
            for ((index, instruction) in implementation!!.instructions.withIndex()) {
                val two = instruction as? TwoRegisterInstruction ?: continue
                if (two.opcode == Opcode.MOVE && two.registerA == 2 && two.registerB == 4) {
                    replaceInstruction(index, "const/4 v2, 0x1")
                    patched = true
                    break
                }
            }
            check(patched) { "toPaywallDecision boolean move not found" }
        }

        // 2. Access-control predicates consumed by non-article surfaces.
        HasPrimaryAccessFingerprint.method.returnEarly(true)
        IsRegistrationGatedFingerprint.method.returnEarly(false)

        // 3. The GraphQL article body itself is server-gated for anonymous tokens
        //    ("anonymous access denied on article body for paid content"), so the native
        //    reader renders header + empty body. Route article taps into the in-app browser,
        //    pointed at the Wayback Machine's archived copy of the same URL: that snapshot
        //    carries the full SSR text while every paywall script stays inert.
        ArticleNavDestinationFingerprint.method.apply {
            addInstructions(
                0,
                """
                invoke-virtual {p1}, Lcom/dowjones/query/fragment/ArticleLinkData;->getSourceUrl()Ljava/lang/String;
                move-result-object v0
                if-eqz v0, :cp_orig
                invoke-virtual {v0}, Ljava/lang/String;->length()I
                move-result v1
                if-eqz v1, :cp_orig
                const-string v1, "https://web.archive.org/web/2026if_/"
                invoke-virtual {v1, v0}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                new-instance v0, Lcom/dowjones/router/data/ArticleNavDestination${'$'}InAppBrowser;
                invoke-direct {v0, v1}, Lcom/dowjones/router/data/ArticleNavDestination${'$'}InAppBrowser;-><init>(Ljava/lang/String;)V
                return-object v0
                :cp_orig
                """
            )
        }

        // Deep links / "article by URL" results resolve through a sibling overload that
        // carries the GraphQL Article object instead of an ArticleLinkData fragment.
        FromArticleByUrlFingerprint.method.apply {
            addInstructions(
                0,
                """
                invoke-virtual {p1}, Lcom/dowjones/query/ArticleByUrlQuery${'$'}ArticleByUrl;->getArticle()Lcom/dowjones/query/ArticleByUrlQuery${'$'}Article;
                move-result-object v0
                if-eqz v0, :cp_url_orig
                invoke-virtual {v0}, Lcom/dowjones/query/ArticleByUrlQuery${'$'}Article;->getSourceUrl()Ljava/lang/String;
                move-result-object v1
                if-eqz v1, :cp_url_orig
                invoke-virtual {v1}, Ljava/lang/String;->length()I
                move-result v2
                if-eqz v2, :cp_url_orig
                const-string v2, "https://web.archive.org/web/2026if_/"
                invoke-virtual {v2, v1}, Ljava/lang/String;->concat(Ljava/lang/String;)Ljava/lang/String;
                move-result-object v1
                new-instance v0, Lcom/dowjones/router/data/ArticleNavDestination${'$'}InAppBrowser;
                invoke-direct {v0, v1}, Lcom/dowjones/router/data/ArticleNavDestination${'$'}InAppBrowser;-><init>(Ljava/lang/String;)V
                return-object v0
                :cp_url_orig
                """
            )
        }

        // The main feed / deep-link navigation path builds ArticleNavDestination.NativeView
        // directly in DJRouter (never through Companion.from), so the two hooks above are not
        // enough: replace that construction with an InAppBrowser on the archived URL while
        // keeping the rest of navigate() (idType, product, nav call) untouched.
        DJRouterNavigateFingerprint.method.apply {
            removeInstructions(2, 4)
            addInstructions(
                2,
                """
                invoke-virtual {p1}, Lcom/dowjones/router/data/ArticleNavigationParams;->getSourceUrl()Ljava/lang/String;
                move-result-object v0
                const-string v3, "https://web.archive.org/web/2026if_/"
                new-instance v2, Ljava/lang/StringBuilder;
                invoke-direct {v2}, Ljava/lang/StringBuilder;-><init>()V
                invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
                invoke-virtual {v2, v0}, Ljava/lang/StringBuilder;->append(Ljava/lang/Object;)Ljava/lang/StringBuilder;
                invoke-virtual {v2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
                move-result-object v0
                new-instance v1, Lcom/dowjones/router/data/ArticleNavDestination${'$'}InAppBrowser;
                invoke-direct {v1, v0}, Lcom/dowjones/router/data/ArticleNavDestination${'$'}InAppBrowser;-><init>(Ljava/lang/String;)V
                """
            )
        }
    }
}
