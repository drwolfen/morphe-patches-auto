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
 *
 * Never stub (nop) the compiler-generated Compose SAM bodies such as `Le22;->invoke`: those ARE
 * the content lambdas. Removing their calls leaves selection state updating while composition
 * stops emitting, so taps on tickers/news/Warren-Buffett rows appear dead until a tab switch forces
 * recomposition. The `Lqpp.b()` gate alone suppresses the screen; leave invoke bodies untouched.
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
    }
}
