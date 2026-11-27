/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 */

package standardrepo.morphe.patches.flitsmeister.ads

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import standardrepo.morphe.compatibility.Compat

/** LBA ads gate: true = this user still sees route-based advertisements. */
object AdsGateFingerprint : Fingerprint(
    definingClass = "Ler8;",
    returnType = "Z",
    parameters = listOf("Landroid/content/Context;"),
    name = "a",
    isStatic = true
)

/**
 * Remove ads.
 *
 * Flitsmeister has no AdMob/banner SDK in dex (only AdvertisingIdClient for tracking); its ad
 * inventory is Location-Based Advertising served along the route as notifications and map cards:
 * - Ler8;->a(Context)Z is the single "should this user see commercial LBAs" predicate:
 *     pro/tse.b(context) ? pref_fm_pro_user_show_ads : true
 *   LBAConfig.isEnabled/isValidForNotifications gate every display path on it.
 *
 * Pinning it false removes all commercial promotions (LBA popups, notification ads, carwash/partner
 * cards routed through the same config). Informative and MONITORING-type LBAs are treated as traffic
 * content by design (`informative || MONITORING`) and stay visible — they are not advertisements.
 */
val removeFlitsmeisterAdsPatch = bytecodePatch(
    name = "Disable Ads",
    description = "Removes Flitsmeister's location-based advertisement notifications/cards for every user.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        // Equal-length in-place rewrite: keep instruction count identical so dex layout/offsets
        // (which PairIP's native VM hashes) do not shift.
        val m = AdsGateFingerprint.method
        val impl = m.implementation!!
        val n = impl.instructions.count()
        var reg = 0
        for (ins in impl.instructions) {
            if (ins is OneRegisterInstruction) { reg = ins.registerA; break }
        }
        for (i in 1 until n - 1) m.replaceInstruction(i, "nop")
        m.replaceInstruction(0, "const/4 v$reg, 0x0")
        m.replaceInstruction(n - 1, "return v$reg")
    }
}
