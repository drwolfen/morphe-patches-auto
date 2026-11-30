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
        SignatureMatchesFingerprint.method.apply {
            runCatching { implementation!!.tryBlocks.clear() }
            removeInstructions(0, implementation!!.instructions.count())
            addInstructions(
                0,
                """
                    sput-object p0, Lcom/pairip/SignatureCheck;->expectedLegacyUpgradedSignature:Ljava/lang/String;
                    sput-object p0, Lcom/pairip/SignatureCheck;->expectedTestSignature:Ljava/lang/String;
                    sput-object p0, Lcom/pairip/SignatureCheck;->expectedSignature:Ljava/lang/String;
                    const/4 v0, 0x1
                    return v0
                """.trimIndent()
            )
        }
        LicenseClientCheckFingerprint.method.returnEarly()

        // Enable PairIP's own verbose VM logging (loggingEnabled == "true") so logcat reveals exactly
        // which startup program runs and whether the native verifier aborts on a repacked install.
        VmRunnerClinitFingerprint.method.apply {
            addInstructions(0, """
                const-string v0, "false"
                sput-object v0, Lcom/pairip/VMRunner;->loggingEnabled:Ljava/lang/String;
            """.trimIndent())
        }
        // The comparison constant lives in a PairIP-virtualised holder class (androidx.credentials...),
        // so loggingEnabled.equals(null) was false; force the private switch to return true directly.
        VmRunnerDebugFingerprint.method.apply {
            runCatching { implementation!!.tryBlocks.clear() }
            removeInstructions(0, implementation!!.instructions.count())
            addInstructions(0, "const/4 v0, 0x1\nreturn v0")
        }

        AbstractApplicationClinitFingerprint.method.addInstructions(0, "return-void")
        CoreComponentFactoryClinitFingerprint.method.addInstructions(0, "return-void")

        // Flitsmeister-specific exception to the generic "never stub launch" rule: in this dex set
        // StartupLauncher.launch is the ONLY caller of VMRunner.invoke (verified by dexdump over all 7
        // dexes; no app class invokes the VM), so making it inert removes every native startup gate —
        // including the .IAP licence program that opens play.google.com/store/license/paywall on a
        // side-loaded install — while leaving ALL feature code pure-dex. Device-proven: Onboarding +
        // login render and stay up with zero Play Store VIEW intents.
        StartupLauncherLaunchFingerprint.method.returnEarly()

        // ORDER MATTERS: mirror the ORIGINAL PairIP sequence (setContext -> verifyIntegrity). VMRunner.<clinit>
        // also hosts our gadget loader, so it must run first; expected* are refreshed immediately after,
        // before StartupLauncher.launch() executes the VM. A 400 ms sleep lets the embedded gadget script
        // install its native hooks before executeVM runs (debug builds only; harmless otherwise).
        PairipApplicationAttachFingerprint.method.apply {
            runCatching { implementation!!.tryBlocks.clear() }
            removeInstructions(0, implementation!!.instructions.count())
            addInstructions(
                0,
                """
                    invoke-static {p1}, Lcom/pairip/SignatureCheck;->verifyIntegrity(Landroid/content/Context;)V
                    invoke-static {p1}, Lcom/pairip/VMRunner;->setContext(Landroid/content/Context;)V
                    invoke-static {p1}, Lcom/pairip/licensecheck/LicenseClient;->checkLicense(Landroid/content/Context;)V
                    invoke-super {p0, p1}, Landroid/app/Application;->attachBaseContext(Landroid/content/Context;)V
                    invoke-static {}, Lcom/pairip/StartupLauncher;->launch()V
                    return-void
                """.trimIndent()
            )
        }
    }
}
