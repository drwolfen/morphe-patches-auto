/**
 * Copyright 2026 crackpipe
 * Hand-written for wsj.reader_sp v15.14.0.44975.
 */

package standardrepo.morphe.patches.reader_sp.premium

import app.morphe.patcher.Fingerprint

/** PaywallDecisionResponseJsonKt.toPaywallDecision(...) -> PaywallDecision */
object PaywallDecisionMapperFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/paywall/content_access/data/remote/PaywallDecisionResponseJsonKt;",
    name = "toPaywallDecision",
    returnType = "Lcom/dowjones/paywall/content_access/data/domain/PaywallDecision;",
    parameters = listOf("Lcom/dowjones/paywall/content_access/data/remote/PaywallDecisionResponseJson;")
)

/** DJAccessControlService.hasPrimaryAccess(): Z */
object HasPrimaryAccessFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/accesscontrol/DJAccessControlService;",
    name = "hasPrimaryAccess",
    returnType = "Z"
)

/** DJAccessControlService.isRegistrationGated(): Z */
object IsRegistrationGatedFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/accesscontrol/DJAccessControlService;",
    name = "isRegistrationGated",
    returnType = "Z"
)

/** ArticleNavDestination$Companion.from(ArticleLinkData): ArticleNavDestination */
object ArticleNavDestinationFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/router/data/ArticleNavDestination\$Companion;",
    name = "from",
    returnType = "Lcom/dowjones/router/data/ArticleNavDestination;",
    parameters = listOf("Lcom/dowjones/query/fragment/ArticleLinkData;")
)

/** ArticleNavDestination$Companion.from(ArticleByUrlQuery$ArticleByUrl): ArticleNavDestination */
object FromArticleByUrlFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/router/data/ArticleNavDestination\$Companion;",
    name = "from",
    returnType = "Lcom/dowjones/router/data/ArticleNavDestination;",
    parameters = listOf("Lcom/dowjones/query/ArticleByUrlQuery\$ArticleByUrl;")
)

/** DJRouter.navigate(ArticleScreenFlow, ArticleNavigationParams, String?, Boolean?, Boolean?) */
object DJRouterNavigateFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/router/DJRouter;",
    name = "navigate",
    returnType = "V",
    parameters = listOf(
        "Lcom/dowjones/model/api/article/ArticleScreenFlow;",
        "Lcom/dowjones/router/data/ArticleNavigationParams;",
        "Ljava/lang/String;",
        "Ljava/lang/Boolean;",
        "Ljava/lang/Boolean;"
    )
)
