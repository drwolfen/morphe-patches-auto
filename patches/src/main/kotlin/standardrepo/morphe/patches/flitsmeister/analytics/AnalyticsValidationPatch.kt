/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 *
 * Insider analytics event validation needs static regexes installed by
 * AnalyticsEvent.Validation.configure(). That configuration coroutine races with the first events
 * posted right after onboarding, and since the native startup VM is stubbed out it may never run,
 * leaving Validation's Pattern fields null -> IllegalStateException on every `nn` event object.
 *
 * The name/map are already stored before validation runs; skipping validation keeps tracking intact
 * but tolerates a missing/partial configuration (worst case an invalid parameter gets sent).
 */

package standardrepo.morphe.patches.flitsmeister.analytics

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import standardrepo.morphe.compatibility.Compat

object AnalyticsEventInitFingerprint : Fingerprint(
    definingClass = "Lnn;",
    returnType = "V",
    parameters = listOf("Ljava/lang/String;", "Ljava/util/Map;"),
    name = "<init>"
)

val analyticsValidationPatch = bytecodePatch(
    name = "Skip event validation race",
    description = "Bypasses Insider AnalyticsEvent regex validation so events created before configure() do not crash.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        val m = AnalyticsEventInitFingerprint.method
        // Registers: regs=6, ins=3 -> p0=v3 (this), p1=v4 (name), p2=v5 (params).
        m.addInstructions(
            0,
            """
                invoke-direct {p0}, Lnn;-><init>()V
                invoke-virtual {p0, p1}, Lnn;->c(Ljava/lang/String;)V
                invoke-virtual {p0, p2}, Lnn;->d(Ljava/util/Map;)V
                return-void
            """.trimIndent()
        )
    }
}
