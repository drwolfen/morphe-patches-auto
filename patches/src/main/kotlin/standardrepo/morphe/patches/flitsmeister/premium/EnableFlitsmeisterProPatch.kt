/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 */

package standardrepo.morphe.patches.flitsmeister.premium

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableFieldReference
import standardrepo.morphe.compatibility.Compat

/**
 * See PairipGatesPatch.kt for the signature/license gates.
 */

/**
 * Enable Pro.
 *
 * Flitsmeister exposes one subscription-status provider, `tse` (default methods b/c/d), whose only
 * implementation is Ltf6;:
 * - b() -> prefs tb0.K(pref_fm_pro_active) || tb0.M(superhero) || i58.I0(pref_pro_subscription_active)
 *          (super.b(context) = default c||d);
 * - c() -> b() || tier == AccountSubscription.TIER_PLUS;
 * - d() -> DataStore boolean pref_pro_v4_enabled (Pro v4 entitlements).
 *
 * Every Pro surface (speed-camera alerts, faster-route/Plus routing, trip logging, Dash,
 * sound packs, pro pins/icons) is gated through this object via Hilt injection
 * (`(use).v()`), so pinning all three predicates true unlocks the whole tier set without a
 * Play Billing round-trip or Parse account subscription.
 */
val enableFlitsmeisterProPatch = bytecodePatch(
    name = "Enable Pro",
    description = "Unlocks Flitsmeister Pro / Plus (V4 entitlements): speed-camera and incident alerts, faster routes, trip logging, Dash, pro pins/icons and sound packs.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)
    dependsOn(pairipSignatureStubPatch)

    execute {
        for (fp in listOf(ProStatusBFingerprint, ProStatusCFingerprint, ProStatusDFingerprint)) {
            fp.method.returnEarly(true)
        }

        // Root seed: the Compose subscription flows read a static singleton `Lole` seeded with
        // Boolean.FALSE at class init; until the first prefs listener/z() refresh fires every Pro
        // surface still renders its "Upgrade to PRO" gate and the settings switch looks disabled.
        // Repoint that single FALSE sget-object (same instruction length) at the adjacent TRUE
        // constant so isPro/isProPlus start true even before any refresh runs.
        val ole = mutableClassDefByOrNull("Lole;") ?: error("PRO: no Lole status singleton")
        var flipped = 0
        for (m in ole.methods.filter { it.name == "<clinit>" }) {
            val impl = m.implementation ?: continue
            for (i in impl.instructions.indices) {
                val ins = impl.instructions[i]
                if (ins.opcode != Opcode.SGET_OBJECT) continue
                val ref = (ins as? ReferenceInstruction)?.reference?.toString() ?: continue
                if (ref != "Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;") continue
                val reg = (ins as OneRegisterInstruction).registerA
                m.replaceInstruction(
                    i,
                    BuilderInstruction21c(
                        Opcode.SGET_OBJECT, reg,
                        ImmutableFieldReference("Ljava/lang/Boolean;", "TRUE", "Ljava/lang/Boolean;")
                    )
                )
                flipped++
            }
        }
        check(flipped >= 1) { "PRO: Lole.<clinit> Boolean.FALSE seed missing" }
    }
}
