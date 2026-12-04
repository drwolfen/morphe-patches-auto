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
    }
}
