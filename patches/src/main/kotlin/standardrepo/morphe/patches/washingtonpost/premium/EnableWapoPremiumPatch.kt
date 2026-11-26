/**
 * Copyright 2026 crackpipe
 * Hand-written for com.washingtonpost.android 7.20.1 (3247) build 2279.
 */

package standardrepo.morphe.patches.washingtonpost.premium

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import standardrepo.morphe.compatibility.Compat

/**
 * Enable premium access (subscriber articles, ePaper edition, audio).
 *
 * 7.20.1 re-obfuscated the whole access stack:
 * - Ljgn; = AccessService wrapper around WapoAccessService ("AccessCandidate(accessLevel=").
 *   g()Ljava/lang/String; sorts every candidate and returns the best level string;
 *   j()Z is the billing-backed subscriber predicate; o()Z is the Play-store subscription check.
 * - Lvef; J0()Z aggregates those three plus the anonymous/free checks into one premium flag
 *   consumed by paywall decisions, ePaper and audio gates.
 *
 * Pinning all of them removes metered article walls without a login or Play Billing round trip.
 */
val enableWapoPremiumPatch = bytecodePatch(
    name = "Enable Premium",
    description = "Unlocks The Washington Post subscriber features: unlimited articles (metered paywall removed), ePaper edition access and subscriber-only surfaces.",
    default = true
) {
    compatibleWith(Compat.WASHINGTONPOST)

    execute {
        fun rewrite(body: String, clsName: String, methodName: String, returnType: String) {
            val holder = mutableClassDefBy(clsName)
            val m = holder.methods.firstOrNull { it.name == methodName && it.returnType == returnType }
                ?: error("$clsName->$methodName()$returnType not found")
            m.removeInstructions(0, m.implementation!!.instructions.count())
            m.addInstructions(0, body.trimIndent())
        }

        // Best access level -> ALLACCESS so every string-comparison gate passes.
        rewrite(
            """
                const-string v0, "ALLACCESS"
                return-object v0
            """,
            "Ljgn;", "g", "Ljava/lang/String;"
        )

        val jgn = mutableClassDefBy("Ljgn;")
        for (name in listOf("j", "o")) {
            val m = jgn.methods.firstOrNull { it.name == name && it.returnType == "Z" }
                ?: error("Ljgn;->$name()Z not found")
            m.returnEarly(true)
        }

        // FlagshipApplication premium-user predicate.
        val app = mutableClassDefBy("Lvef;")
        val premium = app.methods.firstOrNull { it.name == "J0" && it.returnType == "Z" }
            ?: error("Lvef;->J0()Z not found")
        premium.returnEarly(true)
    }
}
