/**
 * Copyright 2026 crackpipe — ported from hxreborn/morphe-patches (GPL-3.0-only).
 */

package standardrepo.morphe.patches.duolingo.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.InstructionLocation.MatchAfterImmediately
import app.morphe.patcher.InstructionLocation.MatchAfterWithin
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.fieldAccess
import app.morphe.patcher.instanceOf
import app.morphe.patcher.opcode
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.getReference
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import standardrepo.morphe.compatibility.Compat

private const val EMAIL_LOGIN_REQUEST = "Lcom/duolingo/data/signuplogin/LoginRequest\$EmailLoginRequest;"
private const val SIGNAL_WINDOW = 4

/** serialize(Encoder, EmailLoginRequest): signal read followed by the Play Integrity token. */
internal object EmailLoginRequestSerializeFingerprint : Fingerprint(
    name = "serialize",
    returnType = "V",
    parameters = listOf("Lkotlinx/serialization/encoding/Encoder;", "Ljava/lang/Object;"),
    filters = listOf(
        fieldAccess(definingClass = EMAIL_LOGIN_REQUEST, opcode = Opcode.IGET_OBJECT),
        opcode(Opcode.SGET_OBJECT, MatchAfterImmediately()),
        instanceOf("Lcom/duolingo/core/integrity/SecuritySignal\$PlayIntegrityToken;", MatchAfterWithin(SIGNAL_WINDOW)),
    ),
)

/** The constructor that writes the given signal field (IPUT_BOOLEAN or IPUT_OBJECT). */
internal fun constructorWritingFingerprint(field: FieldReference) = Fingerprint(
    definingClass = field.definingClass,
    name = "<init>",
    filters = listOf(fieldAccess(reference = field, opcodes = listOf(Opcode.IPUT_BOOLEAN, Opcode.IPUT_OBJECT))),
)

val disableLoginIntegrityPatch = bytecodePatch(
    name = "Disable login integrity",
    description = "Replaces the Play Integrity signal on email login with the empty signal, so re-signed builds can sign in.",
) {
    compatibleWith(Compat.DUOLINGO)

    execute {
        val (signalRead, emptySignalRead, _) = EmailLoginRequestSerializeFingerprint.instructionMatches
        val signalField = signalRead.instruction.getReference<FieldReference>()!!
        val emptySignal = emptySignalRead.instruction.getReference<FieldReference>()!!

        constructorWritingFingerprint(signalField).let { fingerprint ->
            val writeIndex = fingerprint.instructionMatches.single().index
            val register = fingerprint.method.getInstruction<TwoRegisterInstruction>(writeIndex).registerA
            fingerprint.method.addInstruction(writeIndex, "sget-object v$register, $emptySignal")
        }
    }
}
