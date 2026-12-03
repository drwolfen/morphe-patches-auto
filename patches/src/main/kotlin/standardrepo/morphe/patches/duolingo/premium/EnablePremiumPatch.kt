/**
 * Copyright 2026 crackpipe
 * Auto-generated for com.duolingo v6.106.7 — do not edit by hand.
 */

package standardrepo.morphe.patches.duolingo.premium

import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import standardrepo.morphe.compatibility.Compat

val enablePremiumPatch = bytecodePatch(
    name = "Enable Max",
    description = "Unlocks Duolingo Max: auto-discovered Super gates plus GOLD subscriber level, paid/plus flags and immersive (Max) subscription."
) {
    compatibleWith(Compat.DUOLINGO)
    dependsOn(disableLoginIntegrityPatch)

    execute {
        // LoggedIn(User) wrapper: `this` is dead after the original iput, so reuse v0 as scratch.
        // Bumping registerCount instead would leave the original invoke-direct on v0 undefined
        // (ART VerifyError "tried to get class from non-reference register v0").
        InitFingerprint.method.apply {
            val impl = implementation!!
            val userReg = impl.registerCount - 1
            addInstructions(impl.instructions.size - 1, """
                const/4 v0, 0x1
                iput-boolean v0, v$userReg, Lcom/duolingo/data/user/User;->U0:Z
                iput-boolean v0, v$userReg, Lcom/duolingo/data/user/User;->y:Z
                iput-boolean v0, v$userReg, Lcom/duolingo/data/user/User;->T0:Z
                sget-object v0, Lcom/duolingo/data/user/SubscriberLevel;->GOLD:Lcom/duolingo/data/user/SubscriberLevel;
                iput-object v0, v$userReg, Lcom/duolingo/data/user/User;->E0:Lcom/duolingo/data/user/SubscriberLevel;
            """)
        }
        for (fld in mutableClassDefBy("Lcom/duolingo/data/user/User;").fields) {
            if (fld.name in listOf("U0", "y", "E0", "T0")) {
                fld.accessFlags = fld.accessFlags and 0x10.inv()
            }
        }

        // Max tier: every real User constructor that writes E0 gets GOLD, reusing the iput's
        // own value register so no extra registers are needed.
        for (method in mutableClassDefBy("Lcom/duolingo/data/user/User;").methods) {
            if (method.name != "<init>") continue
            val impl = method.implementation ?: continue
            val sites = impl.instructions.mapIndexedNotNull { idx, insn ->
                if (insn.opcode == Opcode.IPUT_OBJECT && insn is BuilderInstruction22c &&
                    (insn.reference as? FieldReference)?.let {
                        it.name == "E0" && it.definingClass == "Lcom/duolingo/data/user/User;"
                    } == true
                ) idx to insn.registerA else null
            }
            for ((idx, reg) in sites.asReversed()) method.addInstructions(
                idx,
                "sget-object v$reg, Lcom/duolingo/data/user/SubscriberLevel;->GOLD:Lcom/duolingo/data/user/SubscriberLevel;"
            )
        }

        // Max must also satisfy Super-tier predicates comparing E0 against PREMIUM: alias the enum
        // constant to the GOLD instance inside <clinit>, so `== PREMIUM` and `== GOLD` both hold.
        val levelClass = mutableClassDefBy("Lcom/duolingo/data/user/SubscriberLevel;")
        val clinit = levelClass.methods.first { it.name == "<clinit>" }
        clinit.addInstructions(
            clinit.implementation!!.instructions.indexOfLast { it.opcode == Opcode.RETURN_VOID },
            "sget-object v0, Lcom/duolingo/data/user/SubscriberLevel;->GOLD:Lcom/duolingo/data/user/SubscriberLevel;\n" +
                "sput-object v0, Lcom/duolingo/data/user/SubscriberLevel;->PREMIUM:Lcom/duolingo/data/user/SubscriberLevel;"
        )

        // Immersive (Max) subscription tenure.
        SubscriptionTenureInitFingerprint.method.addInstructions(0, """
            const/4 p1, 0x3
            sget-object p3, Lcom/duolingo/data/user/SubscriptionItemType;->IMMERSIVE_GOLD:Lcom/duolingo/data/user/SubscriptionItemType;
        """)
        IsSubscriptionFingerprint.method.returnEarly(true)
        HasSubscriptionFingerprint.method.returnEarly(true)
        IsUnlockFingerprint.method.returnEarly(true)
        UcFingerprint.method.returnEarly(true)
        IsPromoFingerprint.method.returnEarly(true)
        IsGoldSubscriptionFingerprint.method.returnEarly(true)
    }
}