package standardrepo.morphe.patches.duolingo.premium

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.bytecodePatch
import standardrepo.morphe.compatibility.Compat

val unlimitedRampUpPatch = bytecodePatch(
    name = "Unlimited Ramp-Up",
    description = "Holds the lesson ramp-up countdown at one hour.",
    default = true
) {
    compatibleWith(Compat.DUOLINGO)

    execute {
        listOf(RampupTimerPausedFingerprint, RampupTimerTickFingerprint).forEach { fingerprint ->
            fingerprint.method.addInstruction(0, "const/16 p1, 0xe10")
        }
    }
}
