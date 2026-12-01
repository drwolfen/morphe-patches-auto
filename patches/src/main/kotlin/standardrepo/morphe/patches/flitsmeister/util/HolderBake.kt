/**
 * Copyright 2026 crackpipe
 *
 * PairIP "holder" baking for nl.flitsmeister: the .IAP program normally assigns every injected static
 * String holder (classes with String fields but no <clinit>). With the VM gutted those reads are null,
 * so rewrite each `sget-object` read to a const-string. Values that flow into platform APIs get semantic
 * defaults; reflective field lookups use an existing member name of the const-class owner.
 */
package standardrepo.morphe.patches.flitsmeister.util

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

fun BytecodePatchContext.bakeFlitsmeisterHolders(knownHolderValues: Map<String, String>) {
    val holders = HashSet<String>()
    classDefForEach { cd ->
        if (cd.methods.none { it.name == "<clinit>" } &&
            cd.fields.any { it.type == "Ljava/lang/String;" }
        ) holders.add(cd.type)
    }

    // kind flags per holder field: 0=system service name, 1=SQL column, 2=URL, 3=database name, 4=SQL text
    val kind = HashMap<String, IntArray>()
    val algo = HashMap<String, String>()
    classDefForEach { cd ->
        for (m in cd.methods) {
            val ins = m.implementation?.instructions?.toList() ?: continue
            for ((idx, i) in ins.withIndex()) {
                if (i.opcode.name != "sget-object") continue
                val ref = (i as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                if (ref.definingClass !in holders || ref.type != "Ljava/lang/String;") continue
                val hkey = ref.definingClass + "#" + ref.name
                val k = kind.getOrPut(hkey) { IntArray(7) }
                for (j in idx + 1..minOf(idx + 12, ins.size - 1)) {
                    val nx = ins[j]
                    if (!nx.opcode.name.startsWith("invoke")) continue
                    val mr = (nx as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                    when {
                        mr.name == "getSystemService" -> k[0]++
                        mr.name.startsWith("getColumnIndex") -> k[1]++
                        mr.name == "forName" && mr.definingClass == "Ljava/nio/charset/Charset;" -> k[5]++
                        mr.name == "getInstance" -> when (mr.definingClass) {
                            "Ljavax/net/ssl/SSLContext;" -> { algo[hkey] = "TLS"; k[6]++ }
                            "Ljava/security/MessageDigest;" -> { algo[hkey] = "SHA-256"; k[6]++ }
                            "Ljava/security/Signature;" -> { algo[hkey] = "SHA256withRSA"; k[6]++ }
                            "Ljava/security/KeyFactory;" -> { algo[hkey] = "EC"; k[6]++ }
                            "Ljava/security/KeyPairGenerator;" -> { algo[hkey] = "EC"; k[6]++ }
                            "Ljavax/crypto/Cipher;" -> { algo[hkey] = "AES/GCM/NoPadding"; k[6]++ }
                            "Ljava/lang/SecureRandom;" -> { algo[hkey] = "SHA1PRNG"; k[6]++ }
                        }
                        mr.name == "parse" -> k[2]++
                        mr.name == "<init>" && mr.definingClass.contains("SQLite") -> k[3]++
                        mr.name in setOf("execSQL", "compileStatement", "rawQuery", "query") -> k[4]++
                    }
                }
            }
        }
    }

    // Reflective field-name lookups: const-class X ... sget holder [Atomic*FieldUpdater.newUpdater |
    // Class.getDeclaredField]. Candidate = an existing member of X, preferring synthetic volatile fields.
    val reflect = HashMap<String, String>()
    classDefForEach { cd ->
        for (m in cd.methods) {
            val ins = m.implementation?.instructions?.toList() ?: continue
            for ((idx, i) in ins.withIndex()) {
                if (i.opcode.name != "sget-object") continue
                val ref = (i as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                if (ref.definingClass !in holders || ref.type != "Ljava/lang/String;") continue
                val key = ref.definingClass + "#" + ref.name
                if (reflect.containsKey(key)) continue
                var cls = ""
                // Follow the register back to a const-class within 40 insns, ignoring reloaded values.
                for (j in idx - 1 downTo maxOf(0, idx - 60)) {
                    val c = ins[j] as? ReferenceInstruction ?: continue
                    if (c.opcode.name == "const-class") { cls = (c.reference as? TypeReference)?.type ?: ""; break }
                }
                if (cls.isEmpty()) continue
                // Only meaningful when the value is consumed by a reflection API shortly after.
                var reflected = false
                for (j in idx + 1..minOf(idx + 4, ins.size - 1)) {
                    val n = ins[j] as? ReferenceInstruction ?: continue
                    if (!n.opcode.name.startsWith("invoke")) continue
                    val mr = n.reference as? MethodReference ?: continue
                    if (mr.name == "getDeclaredField" || mr.name == "newUpdater") { reflected = true; break }
                }
                if (!reflected) continue
                val owner = mutableClassDefByOrNull(cls) ?: continue
                val inst = owner.fields.filter { (it.accessFlags and 0x8) == 0 }
                var pick = owner.fields.firstOrNull { it.name.contains("\$volatile") }?.name ?: ""
                if (inst.none { it.name == pick }) {
                    pick = owner.fields.firstOrNull { it.name.contains("\$") || it.name.contains("state") }?.name ?: ""
                }
                reflect[key] = pick.ifEmpty { "" }
            }
        }
    }

    val serviceNames = mapOf(
        "Landroid/view/WindowManager;" to "window",
        "Landroid/view/LayoutInflater;" to "layout_inflater",
        "Landroid/net/ConnectivityManager;" to "connectivity",
        "Landroid/net/wifi/WifiManager;" to "wifi",
        "Landroid/telephony/TelephonyManager;" to "phone",
        "Landroid/location/LocationManager;" to "location",
        "Landroid/media/AudioManager;" to "audio",
        "Landroid/app/NotificationManager;" to "notification",
        "Landroid/os/Vibrator;" to "vibrator",
        "Landroid/hardware/SensorManager;" to "sensor",
        "Landroid/app/ActivityManager;" to "activity",
        "Landroid/app/KeyguardManager;" to "keyguard",
        "Landroid/os/PowerManager;" to "power"
    )

    classDefForEach { cd ->
        for (m in cd.methods) {
            val ins = m.implementation?.instructions?.toList() ?: continue
            if (ins.none { it.opcode.name == "sget-object" }) continue
            val target = mutableClassDefByOrNull(cd.type)?.methods?.firstOrNull {
                it.name == m.name && it.returnType == m.returnType && it.parameterTypes == m.parameterTypes
            } ?: continue
            for ((idx, i) in ins.withIndex()) {
                if (i.opcode.name != "sget-object") continue
                val ref = (i as? ReferenceInstruction)?.reference as? FieldReference ?: continue
                if (ref.definingClass !in holders || ref.type != "Ljava/lang/String;") continue
                val key = ref.definingClass + "#" + ref.name
                val k = kind[key] ?: IntArray(7)
                var cast = ""
                for (j in idx + 1..minOf(idx + 20, ins.size - 1)) {
                    val nx = ins[j]
                    if (!nx.opcode.name.startsWith("invoke")) continue
                    val mr = (nx as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                    if (mr.name == "getSystemService") {
                        for (q in j + 1..minOf(j + 6, ins.size - 1)) {
                            val c = ins[q] as? ReferenceInstruction ?: continue
                            if (c.opcode.name == "check-cast") cast = (c.reference as? TypeReference)?.type ?: ""
                        }
                        break
                    }
                }
                val value = knownHolderValues[key] ?: when {
                    reflect[key].orEmpty().isNotEmpty() -> reflect[key]!!
                    // Hilt lazy-map keys are the canonical ViewModel class names; PairIP hoists their
                    // static finals into holder fields, so without this every factory entry collides on "id".
                    ref.name == "lazyClassKeyName" && (
                        ref.definingClass.endsWith("_HiltModules_KeyModule_Provide_LazyMapKey;") ||
                            ref.definingClass.endsWith("_HiltModules_BindsModule_Binds_LazyMapKey;")
                        ) -> ref.definingClass.removePrefix("L").removeSuffix(";")
                        .replace("/", ".")
                        .removeSuffix("_HiltModules_KeyModule_Provide_LazyMapKey")
                        .removeSuffix("_HiltModules_BindsModule_Binds_LazyMapKey")
                    k[6] > 0 && algo.containsKey(key) -> algo[key]!!
                    k[5] > 0 -> "UTF-8"
                    cast.isNotEmpty() -> serviceNames[cast] ?: "window"
                    k[0] > 0 -> "window"
                    k[2] > 0 -> "https://example.com"
                    k[3] > 0 -> "app.db"
                    k[1] > 0 -> "id"
                    k[4] > 0 -> "SELECT 1"
                    else -> "id"
                }
                // Smali literals are single-line: escape line breaks/tabs too, or the inline compiler splits the instruction.
                val escaped = value
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t")
                val r = (i as OneRegisterInstruction).registerA
                target.replaceInstruction(idx, "const-string v$r, \"$escaped\"")
            }
        }
    }
}
