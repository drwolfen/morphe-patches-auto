/**
 * Copyright 2026 crackpipe
 * Auto-generated for com.imdb.mobile v9.3.7.109370600 - do not edit by hand.
 */

package standardrepo.morphe.patches.imdb.premium

import app.morphe.patcher.Fingerprint

object IsProFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/application/AppVersionHolder\$Companion;",
    returnType = "Z",
    name = "isPro"
)

object IsConsumerFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/application/AppVersionHolder\$Companion;",
    returnType = "Z",
    name = "isConsumer"
)

object IsPremiumFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/displayadsforapp/fragment/DisplayAdsForAppFragment\$CreativeInfo;",
    returnType = "Z",
    name = "isPremium"
)

object IsProFingerprintAuthenticatedUserData : Fingerprint(
    definingClass = "Lcom/imdb/mobile/auth/AuthenticatedUserData;",
    returnType = "Z",
    name = "isPro"
)

object IsProFingerprintMapEnabledUserData : Fingerprint(
    definingClass = "Lcom/imdb/mobile/auth/MapEnabledUserData;",
    returnType = "Z",
    name = "isPro"
)

object IsProFingerprintOldStyleUserData : Fingerprint(
    definingClass = "Lcom/imdb/mobile/auth/OldStyleUserData;",
    returnType = "Z",
    name = "isPro"
)

object IsProFingerprintNotificationTopic : Fingerprint(
    definingClass = "Lcom/imdb/mobile/notifications/NotificationTopic;",
    returnType = "Z",
    name = "isPro"
)

object AddFeedbackSectionlambda3Fingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/youtab/settings/AboutFragment;",
    returnType = "V",
    name = "addFeedbackSection\$lambda\$3"
)

object LaunchAlexaVoiceSettingsFingerprint : Fingerprint(
    definingClass = "Lcom/amazon/alexa/assistant/ui/conversation/view/ConversationNavHostKt;",
    returnType = "V",
    name = "launchAlexaVoiceSettings"
)

object HandleButtonActionFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/startup/StartupMessageDialog;",
    returnType = "V",
    name = "handleButtonAction"
)

object StartActivityForResultFingerprint : Fingerprint(
    definingClass = "Landroidx/activity/ComponentActivity;",
    returnType = "V",
    parameters = listOf("Landroid/content/Intent;", "I"),
    name = "startActivityForResult"
)

object StartActivityForResultFingerprintComponentActivity : Fingerprint(
    definingClass = "Landroidx/activity/ComponentActivity;",
    returnType = "V",
    parameters = listOf("Landroid/content/Intent;", "I", "Landroid/os/Bundle;"),
    name = "startActivityForResult"
)

object IsSubscribedFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/braze/BrazeCoordinator;",
    returnType = "Z",
    name = "isSubscribed"
)

object IsSubscribedFingerprintBrazeNotificationTopicsManager : Fingerprint(
    definingClass = "Lcom/imdb/mobile/braze/BrazeNotificationTopicsManager;",
    returnType = "Z",
    name = "isSubscribed"
)

object IsSubscribedFingerprintPinpointCoordinator : Fingerprint(
    definingClass = "Lcom/imdb/mobile/notifications/PinpointCoordinator;",
    returnType = "Z",
    name = "isSubscribed"
)

object IsProdFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/braze/BrazeDynamicConfig;",
    returnType = "Z",
    name = "isProd"
)

object IsProCardUrlFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/pro/ProUrlConst;",
    returnType = "Z",
    name = "isProCardUrl"
)

object IsPremiumGradeFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/redux/common/ads/InlineAdModel;",
    returnType = "Z",
    name = "isPremiumGrade"
)
