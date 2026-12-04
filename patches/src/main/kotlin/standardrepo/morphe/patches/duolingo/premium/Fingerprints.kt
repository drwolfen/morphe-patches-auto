/**
 * Copyright 2026 crackpipe
 * Auto-generated for com.duolingo v6.106.7 - do not edit by hand.
 */

package standardrepo.morphe.patches.duolingo.premium

import app.morphe.patcher.Fingerprint

object InitFingerprint : Fingerprint(
    definingClass = "Lhtb0;",
    returnType = "V",
    parameters = listOf("Lcom/duolingo/data/user/User;"),
    name = "<init>"
)

object ToStringFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/user/User;",
    returnType = "Ljava/lang/String;",
    name = "toString"
)

object InitFingerprintEnergyConfig : Fingerprint(
    definingClass = "Lcom/duolingo/core/energy/models/EnergyConfig;",
    returnType = "V",
    parameters = listOf("I", "I", "I", "J", "J", "J", "I", "J", "Ljava/lang/Integer;", "Z"),
    name = "<init>"
)

object InitFingerprintEnergyConfig_IntegerV : Fingerprint(
    definingClass = "Lcom/duolingo/core/energy/models/EnergyConfig;",
    returnType = "V",
    parameters = listOf("I", "I", "J", "J", "J", "I", "J", "Ljava/lang/Integer;"),
    name = "<init>"
)

object IsSubscriptionFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/core/shop/Inventory\$PowerUp;",
    returnType = "Z",
    name = "isSubscription"
)

object HasSubscriptionFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/user/SubscriberLevel;",
    returnType = "Z",
    name = "hasSubscription"
)

object IsUnlockFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/feature/newpath/ui/items/OvalAnimationScenario;",
    returnType = "Z",
    name = "isUnlock"
)

object UcFingerprint : Fingerprint(
    definingClass = "Lcom/bytedance/sdk/openadsdk/eu/uc/uc/qtm;",
    returnType = "Z",
    name = "uc"
)

object InvokeFingerprint : Fingerprint(
    definingClass = "Lrfy;",
    returnType = "Ljava/lang/Object;",
    name = "invoke"
)

object OnClickFingerprint : Fingerprint(
    definingClass = "Lwib0;",
    returnType = "V",
    name = "onClick"
)

object IsSubscriptionTabFamilyPlanFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/plus/promotions/PlusContext;",
    returnType = "Z",
    name = "isSubscriptionTabFamilyPlan"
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

object OnClickFingerprintLa43 : Fingerprint(
    definingClass = "La43;",
    returnType = "V",
    name = "onClick"
)

object InvokeFingerprintLi5 : Fingerprint(
    definingClass = "Li5;",
    returnType = "Ljava/lang/Object;",
    name = "invoke"
)

object InvokeFingerprintLqhn : Fingerprint(
    definingClass = "Lqhn;",
    returnType = "Ljava/lang/Object;",
    name = "invoke"
)

object IsPromoFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/core/sessionend/api/SessionEndMessageType;",
    returnType = "Z",
    name = "isPromo"
)

object IsGoldSubscriptionFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/core/shop/Inventory\$PowerUp;",
    returnType = "Z",
    name = "isGoldSubscription"
)

object GetStoreIdFromSystemFingerprint : Fingerprint(
    definingClass = "Lcom/adjust/sdk/StoreInfoUtil;",
    returnType = "Ljava/lang/String;",
    name = "getStoreIdFromSystem"
)

// --- curated anchors (stable semantic classes, obfuscation-proof) ---

object AdsConfigFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/ads/AdsConfig;",
    returnType = "Z",
    name = "b"
)
object ShopItemInitFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/core/shop/ShopItem;",
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;", "I", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/String;", "Ljava/lang/Long;"),
    name = "<init>"
)
object ShopItemPriceFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/core/shop/ShopItem;",
    returnType = "I",
    name = "e"
)
object ShopItemIAPItemPriceFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/core/shop/ShopItem\$IAPItem;",
    returnType = "I",
    name = "e"
)
object IsImmersiveFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/user/SubscriptionItemType;",
    returnType = "Z",
    name = "isImmersive"
)
object HasVideoCallFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/debug/monetization/AggressiveHookCoursePreset;",
    returnType = "Z",
    name = "getHasVideoCall"
)
object TimerBoostsInitFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/user/TimerBoosts;",
    returnType = "V",
    parameters = listOf("I", "I", "Z"),
    name = "<init>"
)
object TimerBoostsSyntheticInitFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/user/TimerBoosts;",
    returnType = "V",
    parameters = listOf("I", "I", "I", "Z"),
    name = "<init>"
)
object SubscriptionTenureInitFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/user/SubscriptionTenure;",
    returnType = "V",
    parameters = listOf("I", "Ljava/lang/Long;", "Lcom/duolingo/data/user/SubscriptionItemType;"),
    name = "<init>"
)

// --- RampUp timer (holds the lesson ramp-up countdown at one hour) ---

object RampupTimerPausedFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/session/state/RampupTimerState\$Paused;",
    returnType = "V",
    parameters = listOf("I", "Lcom/duolingo/data/session/state/RampupTimerState\$Paused\$Reason;"),
    name = "<init>"
)
object RampupTimerTickFingerprint : Fingerprint(
    definingClass = "Lcom/duolingo/data/session/state/RampupTimerState\$Tick;",
    returnType = "V",
    parameters = listOf("I"),
    name = "<init>"
)
// --- NewPathPopupInputs (per-level popup data used by the path screen) ---

object NewPathPopupInputsInitFingerprint : Fingerprint(
    definingClass = "Lrrs;",
    returnType = "V",
    name = "<init>"
)

// --- path video-call level tap handler (feature-gate + promo launcher) ---

object VideoCallPathHandlerFingerprint : Fingerprint(
    definingClass = "Ln5m;",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Lcom/duolingo/data/path/common/PathLevelClientData\$VideoCall;", "Lqbz;", "Lt89;"),
    name = "a"
)
