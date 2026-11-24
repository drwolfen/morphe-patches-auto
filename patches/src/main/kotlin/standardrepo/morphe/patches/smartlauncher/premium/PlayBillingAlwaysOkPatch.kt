/**
 * Copyright 2026 crackpipe
 * Hand-written for ginlemon.flowerfree 6.6 build 026 (versionCode 660260).
 */

package standardrepo.morphe.patches.smartlauncher.premium

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import standardrepo.morphe.compatibility.Compat

/**
 * Make Google Play Billing always return OK in Smart Launcher.
 *
 * R8 collapsed `BillingResult` into `Lw31;` (int a = response code, int b = internal reason,
 * String c = debug message). It is built by the single builder `Lv31;->c()`, which copies its own
 * raw code field `e` into `w31.a`. Every path in this build funnels through that factory:
 * connect (`sk5.s(BillingResult)` -> "Can't connect to Billing server"), purchases-updated callback
 * (`zf2.d(...)`), product-details/query wrappers and the bundled Play Billing ResultReceiver helpers
 * (zzbo/zzbt) all construct their result with `w31.a()` + `.c()`, so pinning the copy source makes the
 * response code observed by every listener 0 (OK).
 *
 * The patch rewrites only that one instruction; the secondary int and debug message are still copied,
 * keeping logs readable while callers see success. Entitlement itself comes from Enable Pro /
 * Force Pro License State, so a cancelled or unavailable billing sheet cannot re-lock Pro - it just
 * reports OK.
 */
val playBillingAlwaysOkPatch = bytecodePatch(
    name = "Play Billing Always OK",
    description = "Forces every Google Play Billing response code to OK(0): connect, query and purchase results all report success.",
    default = true,
) {
    compatibleWith(Compat.SMARTLAUNCHER)

    execute {
        val builderClass = mutableClassDefBy("Lv31;")
        // c() builds Lw31 from this class' int e/i + Object D.
        val buildResult = builderClass.methods.first { it.name == "c" && it.returnType == "Lw31;" }
        val impl = buildResult.implementation!!
        val insns = impl.instructions.toList()

        var codeReadAt = -1
        var codeReg = -1
        for (i in insns.indices) {
            if (insns[i].opcode != Opcode.IGET) continue
            val ref = insns[i] as? ReferenceInstruction ?: continue
            val fr = ref.reference as? FieldReference ?: continue
            if (fr.definingClass == "Lv31;" && fr.name == "e" && fr.type == "I") {
                codeReadAt = i
                codeReg = (insns[i] as OneRegisterInstruction).registerA
                break
            }
        }
        check(codeReadAt >= 0) { "BillingResult response-code read not found in Lv31;->c()" }

        // `const` accepts any register width; const/4 only encodes registers below v16.
        buildResult.replaceInstruction(codeReadAt, "const v$codeReg, 0x0")
    }
}
