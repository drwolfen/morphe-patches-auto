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

    execute {
        InitFingerprint.method.apply {
            val impl = implementation!!
            var rc: java.lang.reflect.Field? = null
            var cls: Class<*>? = impl.javaClass
            while (cls != null && rc == null) {
                try { rc = cls.getDeclaredField("registerCount") } catch (_: NoSuchFieldException) {}
                cls = cls.superclass
            }
            if (rc == null) {
                for (fld in impl.javaClass.declaredFields) {
                    if (fld.type == Int::class.javaPrimitiveType && fld.getInt(impl) == impl.registerCount) {
                        rc = fld; break
                    }
                }
            }
            val rcf = rc!!
            val oldRegs = impl.registerCount
            rcf.isAccessible = true
            rcf.setInt(impl, oldRegs + 4)
            addInstructions(implementation!!.instructions.size - 1, """
                const/4 v0, 0x1
                iput-boolean v0, p1, Lcom/duolingo/data/user/User;->U0:Z
                iput-boolean v0, p1, Lcom/duolingo/data/user/User;->y:Z
                iput-boolean v0, p1, Lcom/duolingo/data/user/User;->T0:Z
                sget-object v0, Lcom/duolingo/data/user/SubscriberLevel;->GOLD:Lcom/duolingo/data/user/SubscriberLevel;
                iput-object v0, p1, Lcom/duolingo/data/user/User;->E0:Lcom/duolingo/data/user/SubscriberLevel;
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
        InvokeFingerprint.method.returnEarly(null as Void?)
        OnClickFingerprint.method.returnEarly()
        IsSubscriptionTabFamilyPlanFingerprint.method.returnEarly(true)
        StartActivityForResultFingerprint.method.apply {
            val impl = implementation!!
            var rc: java.lang.reflect.Field? = null
            var cls: Class<*>? = impl.javaClass
            while (cls != null && rc == null) {
                try { rc = cls.getDeclaredField("registerCount") } catch (_: NoSuchFieldException) {}
                cls = cls.superclass
            }
            if (rc == null) {
                for (fld in impl.javaClass.declaredFields) {
                    if (fld.type == Int::class.javaPrimitiveType && fld.getInt(impl) == impl.registerCount) {
                        rc = fld; break
                    }
                }
            }
            val rcf = rc!!
            val oldRegs = impl.registerCount
            rcf.isAccessible = true
            rcf.setInt(impl, oldRegs + 8)
            removeInstructions(0, impl.instructions.size)
            addInstructions(0, """
                const-string v2, "crackpipe"
                invoke-virtual {v8}, Landroid/app/Activity;->getClass()Ljava/lang/Class;
                move-result-object v0
                invoke-virtual {v0}, Ljava/lang/Class;->getName()Ljava/lang/String;
                move-result-object v0
                invoke-static {v0}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;
                move-result-object v0
                invoke-static {v2, v0}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                invoke-virtual {v9}, Landroid/content/Intent;->getAction()Ljava/lang/String;
                move-result-object v0
                invoke-static {v0}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;
                move-result-object v0
                invoke-static {v2, v0}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                invoke-virtual {v9}, Landroid/content/Intent;->getDataString()Ljava/lang/String;
                move-result-object v0
                invoke-static {v0}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;
                move-result-object v0
                invoke-static {v2, v0}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                if-eqz v0, :pkg
                const-string v1, "play.google.com"
                invoke-virtual {v0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-nez v1, :m1
                goto :skip
                :m1
                const-string v1, "market://"
                invoke-virtual {v0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-nez v1, :m2
                goto :skip
                :m2
                const-string v1, "com.android.vending"
                invoke-virtual {v0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-eqz v1, :pkg
                goto :skip
                :pkg
                invoke-virtual {v9}, Landroid/content/Intent;->getPackage()Ljava/lang/String;
                move-result-object v0
                if-eqz v0, :comp
                const-string v1, "com.android.vending"
                invoke-virtual {v0, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v1
                if-eqz v1, :comp
                goto :skip
                :comp
                invoke-virtual {v9}, Landroid/content/Intent;->getComponent()Landroid/content/ComponentName;
                move-result-object v0
                if-eqz v0, :orig
                invoke-virtual {v0}, Landroid/content/ComponentName;->getPackageName()Ljava/lang/String;
                move-result-object v0
                const-string v1, "com.android.vending"
                invoke-virtual {v0, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v1
                if-eqz v1, :orig
                goto :skip
                :orig
                const-string v3, "PASSED"
                invoke-static {v2, v3}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                invoke-super {v8, v9, v10}, Landroid/app/Activity;->startActivityForResult(Landroid/content/Intent; I)V
                return-void
                :skip
                const-string v3, "SWALLOWED"
                invoke-static {v2, v3}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                return-void
            """)
        }
        StartActivityForResultFingerprintComponentActivity.method.apply {
            val impl = implementation!!
            var rc: java.lang.reflect.Field? = null
            var cls: Class<*>? = impl.javaClass
            while (cls != null && rc == null) {
                try { rc = cls.getDeclaredField("registerCount") } catch (_: NoSuchFieldException) {}
                cls = cls.superclass
            }
            if (rc == null) {
                for (fld in impl.javaClass.declaredFields) {
                    if (fld.type == Int::class.javaPrimitiveType && fld.getInt(impl) == impl.registerCount) {
                        rc = fld; break
                    }
                }
            }
            val rcf = rc!!
            val oldRegs = impl.registerCount
            rcf.isAccessible = true
            rcf.setInt(impl, oldRegs + 8)
            removeInstructions(0, impl.instructions.size)
            addInstructions(0, """
                const-string v2, "crackpipe"
                invoke-virtual {v8}, Landroid/app/Activity;->getClass()Ljava/lang/Class;
                move-result-object v0
                invoke-virtual {v0}, Ljava/lang/Class;->getName()Ljava/lang/String;
                move-result-object v0
                invoke-static {v0}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;
                move-result-object v0
                invoke-static {v2, v0}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                invoke-virtual {v9}, Landroid/content/Intent;->getAction()Ljava/lang/String;
                move-result-object v0
                invoke-static {v0}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;
                move-result-object v0
                invoke-static {v2, v0}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                invoke-virtual {v9}, Landroid/content/Intent;->getDataString()Ljava/lang/String;
                move-result-object v0
                invoke-static {v0}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;
                move-result-object v0
                invoke-static {v2, v0}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                if-eqz v0, :pkg
                const-string v1, "play.google.com"
                invoke-virtual {v0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-nez v1, :m1
                goto :skip
                :m1
                const-string v1, "market://"
                invoke-virtual {v0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-nez v1, :m2
                goto :skip
                :m2
                const-string v1, "com.android.vending"
                invoke-virtual {v0, v1}, Ljava/lang/String;->contains(Ljava/lang/CharSequence;)Z
                move-result v1
                if-eqz v1, :pkg
                goto :skip
                :pkg
                invoke-virtual {v9}, Landroid/content/Intent;->getPackage()Ljava/lang/String;
                move-result-object v0
                if-eqz v0, :comp
                const-string v1, "com.android.vending"
                invoke-virtual {v0, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v1
                if-eqz v1, :comp
                goto :skip
                :comp
                invoke-virtual {v9}, Landroid/content/Intent;->getComponent()Landroid/content/ComponentName;
                move-result-object v0
                if-eqz v0, :orig
                invoke-virtual {v0}, Landroid/content/ComponentName;->getPackageName()Ljava/lang/String;
                move-result-object v0
                const-string v1, "com.android.vending"
                invoke-virtual {v0, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
                move-result v1
                if-eqz v1, :orig
                goto :skip
                :orig
                const-string v3, "PASSED"
                invoke-static {v2, v3}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                invoke-super {v8, v9, v10, v11}, Landroid/app/Activity;->startActivityForResult(Landroid/content/Intent; I Landroid/os/Bundle;)V
                return-void
                :skip
                const-string v3, "SWALLOWED"
                invoke-static {v2, v3}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I
                return-void
            """)
        }
        OnClickFingerprintLa43.method.addInstructions(427, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(363, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(350, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(338, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(326, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(316, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(304, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(294, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(240, """
            return-void
            """)
        OnClickFingerprintLa43.method.addInstructions(173, """
            return-void
            """)
        InvokeFingerprintLi5.method.addInstructions(260, """
            sget-object v12, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
            return-object v12
            """)
        InvokeFingerprintLi5.method.addInstructions(21, """
            sget-object v12, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
            return-object v12
            """)
        InvokeFingerprintLqhn.method.addInstructions(46, """
            sget-object v78, Lkotlin/Unit;->INSTANCE:Lkotlin/Unit;
            return-object v78
            """)
        IsPromoFingerprint.method.returnEarly(true)
        IsGoldSubscriptionFingerprint.method.returnEarly(true)
        GetStoreIdFromSystemFingerprint.method.returnEarly(null as Void?)
    }
}
