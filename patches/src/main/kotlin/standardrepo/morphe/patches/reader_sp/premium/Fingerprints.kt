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

/** PaywallDecisionRequestKt.toRequestJson(PaywallDecisionRequest, String, String, Z) */
object PaywallRequestJsonFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/paywall/content_access/data/domain/PaywallDecisionRequestKt;",
    name = "toRequestJson",
    returnType = "Lcom/dowjones/paywall/content_access/data/remote/PaywallDecisionRequestJson;"
)

/** ApolloClientHiltModule.provideApolloClient(...) — disables auto persisted queries (POST bodies). */
object ApolloClientProviderFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/network/di/ApolloClientHiltModule;",
    name = "provideApolloClient",
    returnType = "Lcom/apollographql/apollo/ApolloClient;"
)

/** DJAccessTokenInterceptor.access$addAuthHeader(interceptor, ApolloRequest.Builder, String) */
object AccessTokenAddHeaderFingerprint : Fingerprint(
    definingClass = "Lcom/dowjones/network/interceptor/DJAccessTokenInterceptor;",
    name = "access\$addAuthHeader",
    returnType = "V"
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
