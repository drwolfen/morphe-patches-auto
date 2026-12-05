/**
 * Copyright 2026 crackpipe
 * Auto-generated for wsj.reader_sp v15.14.0.44975 - do not edit by hand.
 */

package standardrepo.morphe.patches.reader_sp.premium

import app.morphe.patcher.Fingerprint

object AFLoggerFingerprint : Fingerprint(
    definingClass = "Lcom/appsflyer/internal/AFf1cSDK;",
    returnType = "Z",
    name = "AFLogger"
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

object AFLoggerFingerprintAFf1bSDK : Fingerprint(
    definingClass = "Lcom/appsflyer/internal/AFf1bSDK;",
    returnType = "Ljava/util/Map;",
    name = "AFLogger"
)
