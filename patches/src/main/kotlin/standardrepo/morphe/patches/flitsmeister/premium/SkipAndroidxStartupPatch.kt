/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 *
 * androidx.startup.InitializationProvider runs every AppInitializer in turn. With the PairIP VM inert,
 * virtualised library initialisers fail on null protected constants: FirebaseInitProvider ->
 * hul.<clinit> NPE("at index 1"), then WorkManager's UnfinishedWorkListenerKt -> Logger.tagWithPrefix
 * NPE on a null tag prefix. None of those libraries is needed for the paid driving UI, so onCreate
 * returns false (no metadata discovered => no initialiser runs).
 */

package standardrepo.morphe.patches.flitsmeister.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import standardrepo.morphe.compatibility.Compat

object InitializationProviderOnCreateFingerprint : Fingerprint(
    definingClass = "Landroidx/startup/InitializationProvider;",
    returnType = "Z",
    parameters = listOf(),
    name = "onCreate"
)

val skipAndroidxStartupPatch = bytecodePatch(
    name = "Skip androidx startup initialisers",
    description = "Skips androidx.startup.InitializationProvider.onCreate so virtualised library initialisers (Firebase, WorkManager) cannot abort process start.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        InitializationProviderOnCreateFingerprint.method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )
    }
}
