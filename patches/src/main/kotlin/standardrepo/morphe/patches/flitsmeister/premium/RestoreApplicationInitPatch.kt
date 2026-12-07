/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 */

package standardrepo.morphe.patches.flitsmeister.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import standardrepo.morphe.compatibility.Compat

/** PairIP replaces FlitsmeisterApplication.onCreate with a bare VM dispatch, so the translated body never
 *  installs anything that later components assume exists. */
object ApplicationOnCreateInitFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/FlitsmeisterApplication;",
    returnType = "V",
    parameters = listOf(),
    name = "onCreate"
)

/**
 * Rebuilds the startup work that PairIP's virtualised Application.onCreate used to perform.
 *
 * The stock onCreate is `Object.invoke("fDy7C2NTPeonWVPe", [this])` only: no Hilt configuration manager,
 * no Parse SDK, no default Firebase app and no Rive native runtime. Consequences before this patch:
 *  - LauncherActivity crashes with "lateinit property configurationManager has not been initialized"
 *    (b65.j never ran);
 *  - LauncherActivity NPEs in ParseUser.getCurrentUser() because d8e.b never initialised ParsePlugins;
 *  - Onboarding/Main ViewModels die with "Default FirebaseApp is not initialized" via hf8.c;
 *  - MainActivity's Compose RiveAnimationView dies with UnsatisfiedLinkError
 *    FileAssetLoader.constructor because librive-android.so was never loaded / JNI natives unregistered.
 *
 * w70 is the only Lmh4 implementation (Hilt factory singleton) and b65.j(Context, mh4) its sole writer,
 * so constructing it directly is equivalent to what Dagger did inside the VM payload.
 */
val restoreApplicationInitPatch = bytecodePatch(
    name = "Restore application init",
    description = "Rebuilds FlitsmeisterApplication.onCreate startup that PairIP virtualisation left empty: Hilt configuration manager, Parse SDK, default Firebase app and Rive native runtime.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        // CRACKPIPE_FM_VM_ALIVE=1 keeps the original VM body meaningful; do not duplicate its work.
        if (System.getenv("CRACKPIPE_FM_VM_ALIVE") != null) return@execute

        ApplicationOnCreateInitFingerprint.method.apply {
            addInstructions(
                0,
                """
                new-instance v1, Lw70;
                invoke-direct {v1, v5}, Lw70;-><init>(Landroid/content/Context;)V
                invoke-static {v5, v1}, Lb65;->j(Landroid/content/Context;Lmh4;)V
                invoke-static {v5}, Ld8e;->b(Lnl/flitsmeister/FlitsmeisterApplication;)V
                invoke-static {v5}, Lhf8;->f(Landroid/content/Context;)Lhf8;
                move-result-object v0
                sget-object v1, Lapp/rive/runtime/kotlin/core/Rive;->INSTANCE:Lapp/rive/runtime/kotlin/core/Rive;
                const/4 v2, 0x2
                const/4 v3, 0x0
                invoke-static {v1, v5, v3, v2, v3}, Lapp/rive/runtime/kotlin/core/Rive;->init${'$'}default(Lapp/rive/runtime/kotlin/core/Rive;Landroid/content/Context;Lapp/rive/runtime/kotlin/core/RendererType;ILjava/lang/Object;)V
                """.trimIndent()
            )
        }
    }
}
