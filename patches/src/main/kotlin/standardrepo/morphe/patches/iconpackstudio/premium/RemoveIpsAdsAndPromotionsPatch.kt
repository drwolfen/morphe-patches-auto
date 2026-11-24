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
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import standardrepo.morphe.compatibility.Compat

/**
 * Remove Icon Pack Studio's ads and promotions.
 *
 * IPS ships no third-party ad SDK (no AdMob/AppLovin classes in either dex). Its "ads" are the app's
 * own upsell surfaces, all driven by the Pro entitlement:
 *  - the GET PRO icon in the community-feed top bar (getProButton), hidden only while has_pro is false;
 *  - locked-PRO chips/badges on feed cards and the setup-details "proRequired / upgrade" hint area;
 *  - cloud-backup upsells in Settings;
 *  - an aggressive-mode paywall that WelcomeActivity launches automatically after onboarding when the
 *    Firebase Remote Config flag "aggressiveMode2" is true and no purchase exists.
 *
 * The entitlement surfaces disappear via Enable Pro (forced dependency below), so this patch removes
 * the one ad-like trigger that does NOT consult the license at all: the remote-config read that arms
 * the post-onboarding interstitial. Replacing its `move-result` with false keeps every other statement
 * of WelcomeActivity.m() intact - navigation to Home, the welcomeActivityShown pref write and the
 * Remote Config bootstrap all still run - while the paywall never auto-launches.
 */
val removeIpsAdsAndPromotionsPatch = bytecodePatch(
    name = "Remove Ads and Promotions",
    description = "Removes Icon Pack Studio's upsell surfaces (GET PRO button, locked badges) and stops the aggressive-mode onboarding paywall.",
    default = true,
) {
    compatibleWith(Compat.ICONPACKSTUDIO)
    dependsOn(enableIpsProPatch)

    execute {
        val welcome = mutableClassDefBy("Lginlemon/iconpackstudio/editor/welcomeActivity/WelcomeActivity;")
        // m()V: navigate to Home + write welcomeActivityShown pref + Remote Config fetch +
        // conditional aggressive paywall launch.
        val onBoard = welcome.methods.first { it.name == "m" && it.parameters.isEmpty() && it.returnType == "V" }
        val impl = onBoard.implementation!!
        val insns = impl.instructions.toList()

        var flagAt = -1
        for (i in insns.indices) {
            val ref = insns[i] as? ReferenceInstruction ?: continue
            if (ref.opcode != Opcode.CONST_STRING && ref.opcode != Opcode.CONST_STRING_JUMBO) continue
            if ((ref.reference as? StringReference)?.string == "aggressiveMode2") { flagAt = i; break }
        }
        check(flagAt >= 0) { "aggressiveMode2 Remote Config read not found" }

        var resultPos = -1
        var resultReg = -1
        for (j in flagAt + 1 until minOf(flagAt + 4, insns.size)) {
            val ref = insns[j] as? ReferenceInstruction ?: continue
            if (ref.opcode != Opcode.INVOKE_VIRTUAL) continue
            val mr = ref.reference as? MethodReference ?: continue
            if (!mr.name.equals("getBoolean") || !mr.definingClass.startsWith("Lcom/google/firebase/remoteconfig/FirebaseRemoteConfig")) continue
            for (k in j until minOf(j + 3, insns.size)) {
                if (insns[k].opcode == Opcode.MOVE_RESULT) {
                    resultPos = k
                    resultReg = (insns[k] as OneRegisterInstruction).registerA
                    break
                }
            }
        }
        check(resultPos >= 0) { "aggressiveMode2 getBoolean move-result not found" }

        // `const` accepts any register width; const/4 would fail on registers >= v16.
        onBoard.replaceInstruction(resultPos, "const v$resultReg, 0x0")
    }
}
