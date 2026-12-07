/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 *
 * PairIP virtualises part of BouncyCastle/Firebase startup: with the native VM deliberately kept inert,
 * com.google.firebase.provider.FirebaseInitProvider.onCreate walks hul.<clinit> -> a3a$a.f(16) ->
 * qhe.b -> x12.b, which throws a deliberate NullPointerException("at index 1") and kills the process
 * during installContentProviders before any activity starts. Analytics is not needed for the paid UI,
 * so onCreate returns true immediately (provider attaches successfully but does no work).
 */

package standardrepo.morphe.patches.flitsmeister.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import standardrepo.morphe.compatibility.Compat

object FirebaseInitProviderOnCreateFingerprint : Fingerprint(
    definingClass = "Lcom/google/firebase/provider/FirebaseInitProvider;",
    returnType = "Z",
    parameters = listOf(),
    name = "onCreate"
)

val skipFirebaseInitPatch = bytecodePatch(
    name = "Skip Firebase init",
    description = "Skips FirebaseInitProvider.onCreate, whose virtualised BouncyCastle bootstrap throws when the PairIP VM is inert.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        FirebaseInitProviderOnCreateFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )
    }
}
