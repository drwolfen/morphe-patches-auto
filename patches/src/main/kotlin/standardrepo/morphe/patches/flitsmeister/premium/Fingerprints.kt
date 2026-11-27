/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 */

package standardrepo.morphe.patches.flitsmeister.premium

import app.morphe.patcher.Fingerprint

/** SubscriptionStatusProvider (tse) implementation; b/c/d are the pro-tier predicates. */
object ProStatusBFingerprint : Fingerprint(
    definingClass = "Ltf6;",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
    name = "b"
)

object ProStatusCFingerprint : Fingerprint(
    definingClass = "Ltf6;",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
    name = "c"
)

object ProStatusDFingerprint : Fingerprint(
    definingClass = "Ltf6;",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
    name = "d"
)
