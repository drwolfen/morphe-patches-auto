/**
 * Copyright 2026 crackpipe
 * Hand-written for com.washingtonpost.android 7.20.1 (3247) build 2279.
 */

package standardrepo.morphe.patches.washingtonpost.ads

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import standardrepo.morphe.compatibility.Compat

/**
 * Remove ads (banner holders, feed/in-article ad cells and video pre-rolls).
 *
 * The subscriber/non-subscriber distinction is a sealed Kotlin state:
 * - Lpk$A = subscriber/ads suppressed ("Ad free"), singleton field `a`;
 * - Lpk$B = non-subscriber/ads shown, singleton field `a`.
 *
 * Three anchor points make every consumer see the suppressed variant without touching each
 * holder class individually:
 * 1. Lyh;->b()Lpk; returns the ads-mode repository accessor used by FlagshipApplication.
 *    shouldSuppressAds(), VerticalVideosActivity/MainActivity checks and article Compose view models.
 * 2. Lqk;<init> (AdsPolicyRepository) seeds its StateFlow with Pk$B; switch those seeds to Pk$A so
 *    observers that collect before any upstream emission still start suppressed.
 * 3. Lqk$b$b;->a maps the combined subscriber booleans onto Pk$A/Pk$B; pin it to Pk$A.
 *
 * The metering/paywall service also writes its own ad-free flag through nef.j(); forcing that
 * publisher true keeps "Ad free" preferences and derived UI consistent after profile refreshes.
 */
val removeWapoAdsPatch = bytecodePatch(
    name = "Remove Ads",
    description = "Hides every Washington Post banner, in-feed/in-article ad slot and video pre-roll by forcing the app's subscriber (ad-suppressed) state.",
    default = true
) {
    compatibleWith(Compat.WASHINGTONPOST)

    execute {
        fun rewrite(body: String, clsName: String, methodName: String) {
            val holder = mutableClassDefBy(clsName)
            val m = holder.methods.firstOrNull { it.name == methodName }
                ?: error("$clsName->$methodName not found")
            m.removeInstructions(0, m.implementation!!.instructions.count())
            m.addInstructions(0, body.trimIndent())
        }

        // Synchronous ads-mode accessor used by all view holders and activities.
        rewrite(
            """
                sget-object v0, Lpk${'$'}a;->a:Lpk${'$'}a;
                return-object v0
            """,
            "Lyh;", "b"
        )

        // Reactive repository: start the adsMode StateFlow suppressed instead of non-subscriber.
        val repo = mutableClassDefBy("Lqk;")
        val ctor = repo.methods.firstOrNull { it.name == "<init>" }
            ?: error("Lqk;-><init> not found")
        var flipped = 0
        for ((idx, ins) in ctor.implementation!!.instructions.withIndex()) {
            val ref = (ins as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                ?.reference as? com.android.tools.smali.dexlib2.iface.reference.FieldReference
            if (ref != null && ref.definingClass == "Lpk\$b;" && ref.name == "a") {
                ctor.replaceInstruction(idx, "sget-object v7, Lpk\$a;->a:Lpk\$a;")
                flipped++
            }
        }
        check(flipped > 0) { "Lqk adsMode seed not found" }

        // Mapping function: combined boolean -> sealed ads state.
        rewrite(
            """
                sget-object v0, Lpk${'$'}a;->a:Lpk${'$'}a;
                return-object v0
            """,
            "Lqk\$b\$b;", "a"
        )

        // Upstream subscriber publisher used by settings and profile refresh paths.
        // Lfod is a Kotlin INTERFACE (MutableStateFlow); setValue must be invoked with
        // invoke-interface. A plain `invoke-virtual` here passes the gate but ART throws
        // IncompatibleClassChangeError ("Found interface fod, but class was expected")
        // on every cold start from nef.j -> nef.m -> startup coroutine.
        rewrite(
            """
                sget-object v0, Lnef;->d:Lfod;
                sget-object v1, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
                invoke-interface {v0, v1}, Lfod;->setValue(Ljava/lang/Object;)V
                return-void
            """,
            "Lnef;", "j"
        )
    }
}
