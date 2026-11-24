/**
 * Copyright 2026 crackpipe
 * Hand-written for ginlemon.iconpackstudio 2.5 build 003 (versionCode 250030).
 */

package standardrepo.morphe.patches.iconpackstudio.premium

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import standardrepo.morphe.compatibility.Compat

/**
 * Make Google Play Billing always return OK.
 *
 * R8 collapsed the BillingResult model into `Ley;` (int a = response code, int b, String c message),
 * built by the builder `Ldy;->r()Ley;`. Every billing path in this build - connect(), queryPurchases /
 * queryProductDetails, launchBillingFlow and all listener callbacks inside the bundled
 * com.android.billingclient / play_billing classes plus IPS' own wrapper
 * Lginlemon/flower/core/billing/playstore/b -> funnels through that single factory, so the response
 * code observed anywhere is always 0 (OK) once its `a` assignment source is pinned.
 *
 * The patch rewrites only the instruction that copies the builder's raw code field into ey.a;
 * everything else in r() stays untouched (secondary int and debug message still copied), which keeps
 * BillingResult.toString() output useful while callers see OK. With purchases never actually recorded,
 * entitlement comes from Enable Pro / Force License State rather than from Play purchase data, so a
 * cancelled or unavailable billing sheet cannot revoke Pro - it just reports success.
 */
val playBillingAlwaysOkPatch = bytecodePatch(
    name = "Play Billing Always OK",
    description = "Forces every Google Play Billing response code to OK(0): connect, query and purchase results all report success.",
    default = true,
) {
    compatibleWith(Compat.ICONPACKSTUDIO)

    execute {
        val builderClass = mutableClassDefBy("Ldy;")
        // r() builds Ley from this class' int b/c + Object d.
        val buildResult = builderClass.methods.first { it.name == "r" && it.returnType == "Ley;" }
        val impl = buildResult.implementation!!
        val insns = impl.instructions.toList()

        var codeReadAt = -1
        var codeReg = -1
        for (i in insns.indices) {
            if (insns[i].opcode != Opcode.IGET) continue
            val ref = insns[i] as? ReferenceInstruction ?: continue
            val fr = ref.reference as? FieldReference ?: continue
            if (fr.definingClass == "Ldy;" && fr.name == "b" && fr.type == "I") {
                codeReadAt = i
                codeReg = (insns[i] as OneRegisterInstruction).registerA
                break
            }
        }
        check(codeReadAt >= 0) { "BillingResult response-code read not found in Ldy;->r()" }

        // `const` accepts any register width; const/4 only encodes registers below v16.
        buildResult.replaceInstruction(codeReadAt, "const v$codeReg, 0x0")
    }
}
