package standardrepo.morphe.patches.duolingo.premium

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import standardrepo.morphe.compatibility.Compat

private const val BLACK_PAGE = 0xff000000L
private const val BLACK_SCRIM = 0xcc000000L

val amoledThemePatch = bytecodePatch(
    name = "AMOLED dark theme",
    description = "Turns the dark theme's page background pure black while keeping cards and accents readable.",
    default = false,
) {
    compatibleWith(Compat.DUOLINGO)
    dependsOn(disableLoginIntegrityPatch)

    execute {
        // Every palette <clinit> plus both runtime dark/day chooser sites; day colors stay untouched.
        val methods = buildList {
            add(DarkPaletteFingerprint.method)
            add(DarkScrimFingerprint.method)
            DarkOrLightPageFingerprint.matchAll(2..2).forEach { add(it.method) }
        }.distinct()

        for (method in methods) method.apply {
            val edits = implementation!!.instructions.mapIndexedNotNull { index, instruction ->
                val register = (instruction as? OneRegisterInstruction)?.registerA ?: return@mapIndexedNotNull null
                // Order matters: a plain `const` (Instruction31i) also satisfies WideLiteralInstruction,
                // so the int branch must win; its literal needs a signed Int to stay one register
                // (`const-wide` there is ART "Low-half Constant, expected Integer"). Long sites keep a
                // sign-extended /32 literal for the same reason.
                when {
                    instruction is NarrowLiteralInstruction -> {
                        val old = instruction.narrowLiteral.toLong() and 0xffffffffL
                        if (old == AMOLED_OPAQUE or AMOLED_STOCK_PAGE) {
                            index to "const v$register, ${BLACK_PAGE.toInt()}"
                        } else null
                    }

                    instruction is WideLiteralInstruction -> {
                        val old = instruction.wideLiteral and 0xffffffffL
                        when (old) {
                            AMOLED_OPAQUE or AMOLED_STOCK_PAGE -> index to "const-wide/32 v$register, ${BLACK_PAGE.toInt()}L"
                            AMOLED_STOCK_SCRIM -> index to "const-wide/32 v$register, ${BLACK_SCRIM.toInt()}L"
                            else -> null
                        }
                    }

                    else -> null
                }
            }.asReversed()
            for ((index, smali) in edits) replaceInstruction(index, smali)
        }
    }
}
