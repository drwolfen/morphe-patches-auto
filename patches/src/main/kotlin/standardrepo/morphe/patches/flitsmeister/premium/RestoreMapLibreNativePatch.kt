/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 */

package standardrepo.morphe.patches.flitsmeister.premium

import app.morphe.patcher.patch.resourcePatch
import standardrepo.morphe.compatibility.Compat
import java.util.zip.GZIPInputStream

/**
 * PairIP virtualises MapLibre's bundled libmaplibre.so: the shipped ELF links libpairipcore.so and its
 * exported functions jump through PLT stubs that only resolve once the native VM has been started. On
 * Android 17 those unresolved lazy bindings are fatal inside library constructors (process closes right
 * after launch), while older kernels tolerate them.
 *
 * Replacing the instrumented ELF with the clean, uninstrumented build of the same MapLibre fork removes
 * every PairIP stub; no pairipcore dependency is left, so the map engine loads on both old and new ART.
 */
val restoreMapLibreNativePatch = resourcePatch(
    name = "Restore native MapLibre library",
    description = "Replaces the PairIP-instrumented libmaplibre.so (unresolved PLT stubs into libpairipcore) with a clean arm64 ELF, fixing the immediate crash right after launch.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        val entry = "lib/arm64-v8a/libmaplibre.so"
        val target = get(entry, false)
        require(target.isFile) { "$entry missing from APK" }

        val original = target.readBytes()
        fun ByteArray.containsAscii(s: String): Boolean {
            if (size < s.length) return false
            outer@ for (i in 0..size - s.length) {
                for (j in s.indices) if (this[i + j] != s[j].code.toByte()) continue@outer
                return true
            }
            return false
        }

        // Only the PairIP build links pairipcore; leave an already-clean library untouched.
        if (!original.containsAscii("libpairipcore.so")) {
            println("[restore-maplibre] $entry is not PairIP-instrumented, keeping it")
            return@execute
        }

        val stream = javaClass.getResourceAsStream("/assets/libmaplibre-arm64.so.gz")
            ?: error("bundled assets/libmaplibre-arm64.so.gz missing from patch bundle")
        val clean = GZIPInputStream(stream).use { it.readBytes() }
        require(clean.size >= 4 && clean[0].toInt() == 0x7f &&
                clean[1] == 'E'.code.toByte() && clean[2] == 'L'.code.toByte() &&
                clean[3] == 'F'.code.toByte()) { "bundled replacement is not an ELF file" }
        require(!clean.containsAscii("libpairipcore.so")) {
            "bundled replacement still references libpairipcore.so"
        }

        target.writeBytes(clean)
        println("[restore-maplibre] replaced $entry (${original.size} -> ${clean.size} bytes)")
    }
}
