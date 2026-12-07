/**
 * Copyright 2026 crackpipe
 *
 * FirebaseInitProvider is skipped because its Crashlytics component registrar walks the PairIP-broken
 * BouncyCastle initialiser, so no default FirebaseApp exists afterwards and every BaseActivity lifecycle
 * breadcrumb pf8.a().b(...) throws IllegalStateException from hf8.c (only some call sites catch it).
 * Make pf8 self-contained: a() returns an empty reporter instead of looking up the missing component,
 * and b/c/d/e become no-ops. No instruction-list surgery on guarded caller methods -> verifier-safe.
 */

package standardrepo.morphe.patches.flitsmeister.util

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import standardrepo.morphe.compatibility.Compat

private object Pf8GetFingerprint : Fingerprint(
    definingClass = "Lpf8;", returnType = "Lpf8;", parameters = emptyList(), name = "a"
)

private val pf8LogMethods = listOf(
    Fingerprint(definingClass = "Lpf8;", returnType = "V", parameters = listOf("Ljava/lang/String;"), name = "b"),
    Fingerprint(definingClass = "Lpf8;", returnType = "V", parameters = listOf("Ljava/lang/Throwable;"), name = "c"),
    Fingerprint(definingClass = "Lpf8;", returnType = "V", parameters = listOf("Ljava/lang/String;", "Ljava/lang/String;"), name = "d"),
    Fingerprint(definingClass = "Lpf8;", returnType = "V", parameters = listOf("Ljava/lang/String;", "Z"), name = "e")
)

private fun rewrite(m: MutableMethod, code: String) {
    m.removeInstructions(0, m.implementation!!.instructions.size)
    if (code.isNotEmpty()) m.addInstructions(0, code)
}

val skipFirebaseBreadcrumbPatch = bytecodePatch(
    name = "Stub Crashlytics reporter",
    description = "Makes pf8.a() build an empty crash reporter instead of throwing when FirebaseApp is missing; b/c/d/e logging calls become no-ops.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        rewrite(Pf8GetFingerprint.method, """
            new-instance v0, Lpf8;
            const/4 v1, 0x0
            invoke-direct {v0, v1}, Lpf8;-><init>(Ltb5;)V
            return-object v0
        """)
        for (fp in pf8LogMethods) rewrite(fp.method, "return-void")
    }
}
