/**
 * Copyright 2026 crackpipe
 *
 * Post-RePairip gates: after the ispointer RePairip translator replaces the virtualised bodies with real
 * Java bytecode, com.pairip.application.Application still runs SignatureCheck + LicenseClient on every
 * launch, so a side-loaded install bounces to play.google.com/store/license/paywall ("Get this app from
 * Play"). Neutralise both checks in-place; everything else keeps the translated implementation.
 */

package standardrepo.morphe.patches.flitsmeister.util

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstructions
import app.morphe.patcher.patch.bytecodePatch
import standardrepo.morphe.compatibility.Compat

object RpLicenseClientCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    name = "checkLicense"
)

object RpSignatureMatchesFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;"),
    name = "verifySignatureMatches"
)

val rpLicenseBypassPatch = bytecodePatch(
    name = "RePairip license bypass",
    description = "No-ops LicenseClient.checkLicense and makes SignatureCheck.verifySignatureMatches accept the repacked certificate.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        RpLicenseClientCheckFingerprint.method.replaceInstructions(0, "return-void")
        RpSignatureMatchesFingerprint.method.replaceInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )
    }
}
