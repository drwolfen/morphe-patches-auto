/**
 * Copyright 2026 crackpipe
 */
package standardrepo.morphe.patches.investing.fixes

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import standardrepo.morphe.compatibility.Compat

/**
 * Remove the "Subscription is Active" screen shown at every app start.
 *
 * The screen is composed by the tab content host `Lb41.e`: it calls `Lqpp.b()Z` and composes the
 * subscription screen (`Lb41.p`) when that returns true, otherwise the normal tab content
 * (`Lb41.q`). `Lqpp` is the per-screen subscription state holder; `b()` ORs the two boolean state
 * flows in `Larg.d`/`Larg.e` that the server subscription state sets. Making `Lqpp.b()` return
 * false keeps every tab on its normal content and the screen never renders.
 *
 * Also keeps guest startup off the fake-signup navigation command: `Lxh4` picks `Lvd8`
 * (`FakeSignUpNavigationCommand`) for a subscribed guest and `Lfm8` for the normal startup
 * destination; that field reference is rewritten to `Lfm8` in the emitter, so startup lands on
 * the normal destination. Do NOT rewrite it inside the nav host handler `Lte0`: its first marker
 * comparison must stay `Lvd8`, otherwise the action now carrying `Lfm8` matches that earlier,
 * higher-priority branch and emits `FakeSignUpNavigationCommand(post_anon_sub)` again — which is
 * exactly what renders the "Subscription is Active" screen at every launch. With the comparison
 * left intact the `Lfm8` action falls through to the normal-startup command. In-app "Create
 * account" entries keep working via their own (unrewritten) handler branches.
 * `Ly5o.b` (`subscription_active`) is pinned to true so the subscription UI variant
 * is used consistently.
 */
val hideSubscriptionActiveScreenPatch = bytecodePatch(
    name = "Remove: Subscription is Active screen",
    description = "Removes the Subscription is Active screen shown at startup and enters the app directly.",
) {
    compatibleWith(Compat.INVESTING)

    execute {
        // Hard gate: the screen never composes.
        val qpp = mutableClassDefByOrNull("Lqpp;") ?: error("SUB: no Lqpp state holder")
        val show = qpp.methods.firstOrNull {
            it.name == "b" && it.returnType == "Z" && it.parameterTypes.isEmpty() && it.implementation != null
        } ?: error("SUB: no Lqpp.b()Z")
        show.returnEarly(false)

        // Guest startup emits the normal destination command instead of FakeSignUp.
        // Rewrite ONLY the emitter (`Lxh4`); `Lte0`'s first marker comparison must keep seeing
        // `Lvd8`, else it intercepts the rewritten `Lfm8` action and re-emits FakeSignUp.
        val target = ImmutableFieldReference("Lfm8;", "a", "Lfm8;")
        for (clsName in listOf("Lxh4;")) {
            val cls = mutableClassDefByOrNull(clsName) ?: continue
            for (m in cls.methods) {
                val impl = m.implementation ?: continue
                for (i in impl.instructions.indices) {
                    val ins = impl.instructions[i]
                    if (ins.opcode == Opcode.SGET_OBJECT &&
                        (ins as? ReferenceInstruction)?.reference?.toString() == "Lvd8;->a:Lvd8;"
                    ) {
                        val reg = (ins as? OneRegisterInstruction)?.registerA ?: continue
                        m.replaceInstruction(i, BuilderInstruction21c(Opcode.SGET_OBJECT, reg, target))
                    }
                }
            }
        }

        // subscription_active -> true (v2 holds the ctor's b parameter and is dead after its iput).
        val y5o = mutableClassDefByOrNull("Ly5o;")
        if (y5o != null) {
            for (m in y5o.methods) {
                if (m.name != "<init>") continue
                val impl = m.implementation ?: continue
                for (i in impl.instructions.indices) {
                    val ins = impl.instructions[i]
                    if (ins.opcode == Opcode.IPUT_BOOLEAN &&
                        (ins as? ReferenceInstruction)?.reference?.toString() == "Ly5o;->b:Z"
                    ) {
                        m.addInstructions(i, "const/4 v2, 0x1")
                        break
                    }
                }
            }
        }
        // The tab host still composes the subscription surface from b41.e whenever qpp.b() is
        // true at runtime; nop that call site so the surface can never be composed there.
        val b41 = mutableClassDefByOrNull("Lb41;")
        val host = b41?.methods?.firstOrNull { it.name == "e" && it.implementation != null }
        val log = java.io.File(System.getProperty("java.io.tmpdir") ?: ".", "site.log")
        var nops = 0
        for (cn in listOf("Lb41;", "Le22;", "Lng0;", "Luv4;")) {
            val cls = mutableClassDefByOrNull(cn) ?: continue
            for (m in cls.methods) {
                val impl = m.implementation ?: continue
                for (i in impl.instructions.indices.reversed()) {
                    val r = (impl.instructions[i] as? ReferenceInstruction)?.reference?.toString()
                    if (r != null && (r.startsWith("Lb41;->p") || r.startsWith("Lu31;->e") || (cn == "Le22;" && r.startsWith("Lu35;->r")))) {
                        m.replaceInstruction(i, "nop")
                        nops++
                    }
                    if (cn == "Le22;" && m.name == "invoke") {
                        val op = impl.instructions[i].opcode
                        val rr = (impl.instructions[i] as? ReferenceInstruction)?.reference?.toString()
                        if ((op == Opcode.INVOKE_STATIC || op == Opcode.INVOKE_STATIC_RANGE) && rr != null && !rr.startsWith("Lceh;")) {
                            m.replaceInstruction(i, "nop")
                            nops++
                        }
                    }
                }
            }
        }
        log.appendText("SURNOP nops=$nops\n")
    }
}
