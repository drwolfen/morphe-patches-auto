package standardrepo.morphe.patches.duolingo.premium

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import standardrepo.morphe.compatibility.Compat

val enableVideoCallPatch = bytecodePatch(
    name = "Enable Video Calling",
    description = "Enables Duolingo video call (Max) features and unlocks the video-call path levels.",
    default = true
) {
    compatibleWith(Compat.DUOLINGO)

    execute {
        IsImmersiveFingerprint.method.returnEarly(true)
        HasVideoCallFingerprint.method.returnEarly(true)

        // NewPathPopupInputs drives every per-level popup on the path screen.
        // The server still reports this account as a free user, so it keeps
        // shouldShowRetieredViews=true ("Probeer gratis met Super" copy) and
        // hasVideoCallAccess=false (UpgradeToCall paywall instead of START).
        // Force both gdo<Boolean> fields in the ctor: b=FALSE, d=TRUE. Video-call
        // levels then render as normal startable Max levels even though a real call
        // may still be refused server-side.
        NewPathPopupInputsInitFingerprint.method.apply {
            val impl = implementation!!
            val lastReturn = impl.instructions.indexOfLast { it.opcode == Opcode.RETURN_VOID }
            // <init> has 13 registers (this + 12 params) and no locals; v11/v12 are dead here.
            addInstructions(lastReturn, """
                new-instance v11, Lfdo;
                sget-object v12, Ljava/lang/Boolean;->TRUE:Ljava/lang/Boolean;
                invoke-direct {v11, v12}, Lfdo;-><init>(Ljava/lang/Object;)V
                iput-object v11, v0, Lrrs;->d:Lgdo;
                new-instance v11, Lfdo;
                sget-object v12, Ljava/lang/Boolean;->FALSE:Ljava/lang/Boolean;
                invoke-direct {v11, v12}, Lfdo;-><init>(Ljava/lang/Object;)V
                iput-object v11, v0, Lrrs;->b:Lgdo;
            """)
        }

        // Tapping a video-call path level runs Ln5m;->a(...): it asks the server
        // SubscriptionFeatureGroup whether VIDEO_CALL_IN_PATH is included and,
        // when present (always for free accounts), launches the purchase promo
        // coroutine that shows VideoCallSuperPromoFragment ("Oefen oordeelvrije
        // gesprekken..." / PROBEER VOOR EUR 0.00). The group flag is a static
        // snapshot, so client-side tier patches cannot flip it. Force the Set
        // lookup to "absent" by zeroing its result; the method then falls into
        // the entitlement branch and starts VideoCallActivity directly instead
        // of the paywall.
        VideoCallPathHandlerFingerprint.method.apply {
            val impl = implementation!!
            val insns = impl.instructions.toList()
            for (i in 0 until insns.size - 2) {
                val call = insns[i] as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction ?: continue
                if (!call.reference.toString().contains("Ljava/util/Set;->contains")) continue
                val result = insns[i + 1] as? com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction ?: continue
                var condIndex = -1
                for (j in i + 2 until minOf(i + 6, insns.size)) {
                    val cand = insns[j]
                    if (cand.opcode == Opcode.IF_EQZ || cand.opcode == Opcode.IF_NEZ) {
                        if ((cand as? com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction)?.registerA == result.registerA) {
                            condIndex = j
                        }
                        break
                    }
                }
                if (condIndex < 0) continue
                addInstructions(condIndex, "const/4 v${result.registerA}, 0x0")
                break
            }
        }
    }
}
