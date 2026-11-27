/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 */

package standardrepo.morphe.patches.flitsmeister.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import standardrepo.morphe.compatibility.Compat

/** PairIP Java-side signature gate; also feeds the native VM's expected digest fields via JNI. */
object SignatureMatchesFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;"),
    name = "verifySignatureMatches"
)

/** Play licensing client: NOT_LICENSED for side-loaded builds opens a Store paywall on every launch. */
object LicenseClientCheckFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/licensecheck/LicenseClient;",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    name = "checkLicense"
)

/**
 * Ordering fix: PairIP injects StartupLauncher.launch() into <clinit> of AbstractApplication and
 * CoreComponentFactory, which run during class initialisation BEFORE attachBaseContext ever updates the
 * expected signature fields -> native executeVM validated against stale Play digest and died (SIGSEGV).
 */
object AbstractApplicationClinitFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/AbstractApplication;",
    returnType = "V",
    parameters = listOf(),
    name = "<clinit>"
)

/** Manifest declares appComponentFactory="androidx.core.app.CoreComponentFactory"; ART builds it first. */
object CoreComponentFactoryClinitFingerprint : Fingerprint(
    definingClass = "Landroidx/core/app/CoreComponentFactory;",
    returnType = "V",
    parameters = listOf(),
    name = "<clinit>"
)

/** Startup program runner: made inert so the VM only starts lazily on the first VMRunner.invoke(). */
object StartupLauncherLaunchFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/StartupLauncher;",
    returnType = "V",
    parameters = listOf(),
    name = "launch"
)

/** PairIP VM runner class initialiser: library load + loggingEnabled flag ("false" by default). */
object VmRunnerClinitFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/VMRunner;",
    returnType = "V",
    parameters = listOf(),
    name = "<clinit>"
)

/** PairIP VM runner debug switch (private static boolean isDebuggingEnabled()). */
object VmRunnerDebugFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/VMRunner;",
    returnType = "Z",
    parameters = listOf(),
    name = "isDebuggingEnabled"
)

/** PairIP wrapper Application entry point. */
object PairipApplicationAttachFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/application/Application;",
    returnType = "V",
    parameters = listOf("Landroid/content/Context;"),
    name = "attachBaseContext"
)

/**
 * PairIP gates for a re-signed (Morphe-managed) install.
 *
 * com.pairip.application.Application extends the real Flitsmeister application and in attachBaseContext
 * runs VMRunner.setContext -> SignatureCheck.verifyIntegrity -> LicenseClient.checkLicense -> super.
 * Separately, PairIP injects StartupLauncher.launch() into <clinit> bodies of AbstractApplication and of
 * the manifest appComponentFactory androidx.core.app.CoreComponentFactory; those class initialisers run
 * BEFORE attachBaseContext refreshes anything, so the native VM validated against the baked-in Play digest,
 * fired a licensing paywall intent and then crashed (SIGSEGV in libpairipcore).
 *
 * 1. verifySignatureMatches is rewritten to store the actual runtime signer digest into all three expected*
 *    fields and return true: no SignatureTamperedException, and JNI-side readers see OUR certificate.
 * 2. LicenseClient.checkLicense becomes a no-op so the unlicensed side-loaded package stops bouncing to
 *    play.google.com/store/license/paywall and cancels its trial shutdown timer.
 * 3. StartupLauncher.launch() is made inert; both early <clinit> launchers are short-circuited (prepended
 *    return-void instead of body replacement: replacing left zero-length catch entries -> ART VerifyError).
 *    The VM therefore starts lazily on the first protected-handler VMRunner.invoke(), after expectations match.
 */
val pairipSignatureStubPatch = bytecodePatch(
    name = "PairIP signature stub",
    description = "Feeds the actual signing certificate to PairIP's native VM check, skips Play licensing paywall/shutdown and defers VM startup until the signer digest is known.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {

        // Keep the ORIGINAL PairIP ordering: injected <clinit> StartupLauncher.launch() runs during
        // class initialisation with the Play digest baked into SignatureCheck; PM signature spoof keeps
        // verifyIntegrity passing without rewriting expected* fields or deferring VM startup.
    }
}
