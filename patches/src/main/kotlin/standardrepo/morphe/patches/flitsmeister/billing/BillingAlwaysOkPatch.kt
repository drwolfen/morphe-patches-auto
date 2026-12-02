/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 */

package standardrepo.morphe.patches.flitsmeister.billing

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import standardrepo.morphe.compatibility.Compat

/**
 * InAppPurchaseManager (a4a) billing callbacks.
 *
 * `com.android.billingclient.api.d` is BillingResult: field a = responseCode, c = debugMessage.
 * The manager reads that int directly in every path, so writing 0 into the result object before any
 * branch makes Play Store transactions report OK end-to-end without touching each comparison.
 */
object BillingSetupFingerprint : Fingerprint(
    definingClass = "La4a;",
    returnType = "V",
    parameters = listOf("Lcom/android/billingclient/api/d;"),
    name = "a"
)

object PurchasesUpdatedFingerprint : Fingerprint(
    definingClass = "La4a;",
    returnType = "V",
    parameters = listOf("Lcom/android/billingclient/api/d;", "Ljava/util/List;"),
    name = "c"
)

object SkuDetailsQueryFingerprint : Fingerprint(
    definingClass = "La4a;",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/util/ArrayList;", "Loq4;"),
    name = "i"
)

/**
 * Make every Play Store transaction succeed.
 *
 * 1. onBillingSetupFinished (a): force responseCode OK so the purchase client starts querying owned
 *    items even when a side-loaded signature makes Play report BILLING_UNAVAILABLE/SERVICE_DISCONNECTED.
 * 2. PurchasesUpdatedListener (c): force responseCode OK — success path g(list) runs for any result;
 *    failure logging/error callbacks are bypassed, ITEM_ALREADY_OWNED falls through to h() anyway.
 * 3. ProductDetails query coroutine (i): the branch on `d.a` returns an empty sentinel list for any
 *    non-OK code; rewriting that read to const 0 lets whatever Play returned (or an empty-but-OK
 *    response) reach the pricing UI instead of "ITEM_UNAVAILABLE".
 *
 * Note: entitlement itself is granted by EnableProPatch, so a purchase cannot regress Pro even when
 * the Parse backend rejects a side-loaded receipt.
 */
val billingAlwaysOkPatch = bytecodePatch(
    name = "Make purchases succeed",
    description = "Forces every Google Play Billing result to OK: setup, purchase callbacks and SKU/price queries never fail.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        fun forceResultCode(fp: Fingerprint, insertAtStart: Boolean) {
            val m = fp.method
            if (insertAtStart) {
                // regs: p0=this, explicit arguments occupy the last ins slots. BillingResult is the
                // first declared argument => registerCount - paramSlots + 1 (wide J/D args take 2).
                val impl = m.implementation!!
                val ref = m as com.android.tools.smali.dexlib2.iface.reference.MethodReference
                var paramSlots = 1 // receiver
                for (p in ref.parameterTypes) {
                    val t = p.toString()
                    paramSlots += if (t == "J" || t == "D") 2 else 1
                }
                val paramReg = impl.registerCount - paramSlots + 1
                m.addInstructions(
                    0,
                    """
                        const/4 v0, 0x0
                        iput v0, v$paramReg, Lcom/android/billingclient/api/d;->a:I
                    """.trimIndent()
                )
            } else {
                // Replace every direct read of BillingResult.responseCode with OK.
                for ((idx, ins) in m.implementation!!.instructions.withIndex()) {
                    val ref = (ins as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                    if (ref.definingClass == "Lcom/android/billingclient/api/d;" && ref.name == "a") {
                        val dest = (ins as OneRegisterInstruction).registerA
                        m.replaceInstruction(idx, "const/4 v$dest, 0x0")
                    }
                }
            }
        }

        forceResultCode(BillingSetupFingerprint, insertAtStart = true)
        forceResultCode(PurchasesUpdatedFingerprint, insertAtStart = true)
        forceResultCode(SkuDetailsQueryFingerprint, insertAtStart = false)
    }
}
