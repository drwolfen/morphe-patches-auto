/**
 * Copyright 2026 crackpipe
 * Hand-written for nl.flitsmeister 15.2.0 (1295).
 */

package standardrepo.morphe.patches.flitsmeister.premium

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import standardrepo.morphe.compatibility.Compat
import standardrepo.morphe.patches.flitsmeister.util.bakeFlitsmeisterHolders
import standardrepo.morphe.patches.flitsmeister.util.flitsmeisterHolderSeeds
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.HiddenApiRestriction
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.MethodImplementationBuilder
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22c
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21t
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction35c
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableTypeReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableStringReference
import com.android.tools.smali.dexlib2.immutable.ImmutableAnnotation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.iface.MethodImplementation

/** PairIP Java-side signature gate; also feeds the native VM's expected digest fields via JNI. */
object SignatureMatchesFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/SignatureCheck;",
    returnType = "Z",
    parameters = listOf("Ljava/lang/String;"),
    name = "verifySignatureMatches"
)

/**
 * Foreground service contract: the virtualised onStartCommand only dispatches to the VM, so with
 * VMRunner inert nothing ever posts the mandatory foreground notification and Android 14+ kills the
 * process after ~5 s (RemoteServiceException$ForegroundServiceDidNotStartInTimeException).
 */
object BaseServiceOnCreateFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/services/base/FlitsmeisterBaseService;",
    returnType = "V", parameters = listOf(), name = "onCreate"
)

/**
 * MapLibre's bundled libmaplibre.so faults in its own PLT (fault addr == .plt base 0xc143b0) during
 * System.loadLibrary on this 4K-page kernel. Skipping the dlopen lets the Java activity graph survive so
 * we can separate repack bugs from the native-library/kernel issue.
 */
object MapLibreLoaderFingerprint : Fingerprint(
    definingClass = "Lorg/maplibre/android/module/loader/LibraryLoaderProviderImpl${'$'}SystemLibraryLoader;",
    returnType = "V", parameters = listOf("Ljava/lang/String;"), name = "load"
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

/** PairIP program dispatcher. Stubbed once every holder read is baked, so no native program ever runs
 *  (the .IAP verifier segfaults on the repacked dex layout while lazily bootstrapping). */
object VmRunnerInvokeFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/VMRunner;",
    returnType = "Ljava/lang/Object;",
    parameters = listOf("Ljava/lang/String;", "[Ljava/lang/Object;"),
    name = "invoke"
)

/** The virtualised Application.onCreate body is a bare VM dispatch, so it never installs the global
 *  configuration manager that repositories read early in LauncherActivity. */
object FlitsmeisterApplicationOnCreateFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/FlitsmeisterApplication;",
    returnType = "V",
    parameters = listOf(),
    name = "onCreate"
)

/** PairIP VM runner debug switch (private static boolean isDebuggingEnabled()). */
object VmRunnerDebugFingerprint : Fingerprint(
    definingClass = "Lcom/pairip/VMRunner;",
    returnType = "Z",
    parameters = listOf(),
    name = "isDebuggingEnabled"
)

/**
 * Virtualised Activity lifecycle overrides keep only the VM dispatch, so they never call through to
 * their superclass. ART throws "Activity ... did not call through to super.onResume()" once one of them
 * becomes the resumed activity (e.g. FM_SIMPLE_BLUE inherits LauncherActivity.onResume). PairIP keeps a
 * companion `<method>$<hash>` holding just that invoke-super; replicate it at offset 0.
 */
object CitsParkingOnResumeFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/controllers/activities/citsParking/CitsParkingActivity;",
    returnType = "V", parameters = listOf(), name = "onResume"
)
object CropImageOnCreateFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/controllers/activities/cropimage/CropImageActivity;",
    returnType = "V", parameters = listOf("Landroid/os/Bundle;"), name = "onCreate"
)
object HudOnCreateFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/features/hud/views/activities/HUDActivity;",
    returnType = "V", parameters = listOf("Landroid/os/Bundle;"), name = "onCreate"
)
object MainOnCreateFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/fmx/activities/main/MainActivity;",
    returnType = "V", parameters = listOf("Landroid/os/Bundle;"), name = "onCreate"
)
object LauncherOnResumeFingerprint : Fingerprint(
    definingClass = "Lnl/flitsmeister/launcher/presentation/LauncherActivity;",
    returnType = "V", parameters = listOf(), name = "onResume"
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
/**
 * Override of Context.startActivity(Intent) for the PairIP wrapper Application.
 *
 * PairIP's native .IAP program fires its licensing paywall as a VIEW intent whose only dispatch is
 * ContextImpl.startActivity called on the APPLICATION context (logcat: flg=0x10000000, no Activity),
 * so hooks placed in Activities never see it. A virtual-method override added to exactly
 * com.pairip.application.Application intercepts that call because ART dispatches by signature slot,
 * regardless of which class the cached MethodID was resolved from.
 */
private fun startActivityGuardImplementation(registerCount: Int, thisReg: Int, intentReg: Int): MethodImplementation {
    val b = MethodImplementationBuilder(registerCount)
    val pkgLabel = b.getLabel("pkg")
    val superLabel = b.getLabel("supercall")

    // Intent data URL contains "play.google.com" -> swallow (return without starting anything).
    b.addInstruction(BuilderInstruction21c(Opcode.CONST_STRING, 0, ImmutableStringReference("play.google.com")))
    b.addInstruction(
        BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, intentReg, 0, 0, 0, 0,
            ImmutableMethodReference("Landroid/content/Intent;", "getDataString", emptyList(), "Ljava/lang/String;")))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 1, pkgLabel))
    b.addInstruction(
        BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, 1, 0, 0, 0, 0,
            ImmutableMethodReference("Ljava/lang/String;", "contains", listOf("Ljava/lang/CharSequence;"), "Z")))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 2))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_NEZ, 2, pkgLabel))
    b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))

    // Intent package equals "com.android.vending" -> swallow as well.
    b.addLabel("pkg")
    b.addInstruction(BuilderInstruction21c(Opcode.CONST_STRING, 0, ImmutableStringReference("com.android.vending")))
    b.addInstruction(
        BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 1, intentReg, 0, 0, 0, 0,
            ImmutableMethodReference("Landroid/content/Intent;", "getPackage", emptyList(), "Ljava/lang/String;")))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT_OBJECT, 1))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 1, superLabel))
    b.addInstruction(
        BuilderInstruction35c(Opcode.INVOKE_VIRTUAL, 2, 1, 0, 0, 0, 0,
            ImmutableMethodReference("Ljava/lang/String;", "equals", listOf("Ljava/lang/Object;"), "Z")))
    b.addInstruction(BuilderInstruction11x(Opcode.MOVE_RESULT, 2))
    b.addInstruction(BuilderInstruction21t(Opcode.IF_EQZ, 2, superLabel))
    b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))

    // Ordinary intent: hand it to the real Application implementation.
    b.addLabel("supercall")
    b.addInstruction(
        BuilderInstruction35c(Opcode.INVOKE_SUPER, 2, thisReg, intentReg, 0, 0, 0,
            ImmutableMethodReference("Landroid/app/Application;", "startActivity",
                listOf("Landroid/content/Intent;"), "V")))
    b.addInstruction(BuilderInstruction10x(Opcode.RETURN_VOID))
    return b.methodImplementation
}

val pairipSignatureStubPatch = bytecodePatch(
    name = "PairIP signature stub",
    description = "Feeds the actual signing certificate to PairIP's native VM check, skips Play licensing paywall/shutdown and defers VM startup until the signer digest is known.",
    default = true
) {
    compatibleWith(Compat.FLITSMEISTER)

    execute {
        // CRACKPIPE_FM_VM_ALIVE=1: experiment where the native .IAP program still initialises every
        // injected String holder (no bake), deferring VM start until after attachBaseContext's digest
        // refresh. Disables all rewrites that assume a gutted VM.
        val vmAlive = System.getenv("CRACKPIPE_FM_VM_ALIVE") != null
        // CRACKPIPE_FM_SKIP_PAIRIPCORE=1: seed the signer digest, then skip the Java-side dlopen of
        // libpairipcore. Instrumented libraries still pull it in through DT_NEEDED on first use; by then
        // SignatureCheck already holds our digest, so their JNI_OnLoad verification passes instead of
        // faulting in executeVM at pc 0x5e4dc.
        val skipPairipcore = System.getenv("CRACKPIPE_FM_SKIP_PAIRIPCORE") != null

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

        // Never load libpairipcore.so: its JNI_OnLoad runs the .IAP startup program itself, which fires
        // the Play "license/paywall?id=..." intent and SIGSEGVs on a re-signed APK before any Java stub.
        // With all String holders baked there is no native work left to do; keep only logging off.
        val traceVmRunner = System.getenv("CRACKPIPE_FM_TRACE") != null
        VmRunnerClinitFingerprint.method.apply {
            if (traceVmRunner) println(
                "[fm] VMRunner.<clinit> resolved insns=${implementation?.instructions?.count()} " +
                    "vmAlive=$vmAlive skipPairipcore=$skipPairipcore"
            )
            if (skipPairipcore && !vmAlive) {
                runCatching { implementation!!.tryBlocks.clear() }
                removeInstructions(0, implementation!!.instructions.count())
                addInstructions(0, """
                    const-string v0, "FGBKEaA0SQGCfWBasrq9EM3fuajCjK6TFMP3N2noiD0="
                    invoke-static {v0}, Lcom/pairip/SignatureCheck;->verifySignatureMatches(Ljava/lang/String;)Z
                    move-result v0
                    const-string v0, "false"
                    sput-object v0, Lcom/pairip/VMRunner;->loggingEnabled:Ljava/lang/String;
                    return-void
                """.trimIndent())
                return@apply
            }
            if (vmAlive) {
                // Native .IAP startup verifies the signer while JNI_OnLoad runs. Class initialisers are
                // reached BEFORE attachBaseContext refreshes anything, so seed all three expected fields
                // with our own re-sign cert digest first; otherwise native compares against the stale Play
                // value and SIGSEGVs/paywalls before any Java stub can run.
                addInstructions(0, """
                    const-string v0, "FGBKEaA0SQGCfWBasrq9EM3fuajCjK6TFMP3N2noiD0="
                    invoke-static {v0}, Lcom/pairip/SignatureCheck;->verifySignatureMatches(Ljava/lang/String;)Z
                    move-result v0
                    const-string v0, "false"
                    sput-object v0, Lcom/pairip/VMRunner;->loggingEnabled:Ljava/lang/String;
                """.trimIndent())
                return@apply
            }
            runCatching { implementation!!.tryBlocks.clear() }
            removeInstructions(0, implementation!!.instructions.count())
            addInstructions(0, """
                const-string v0, "false"
                sput-object v0, Lcom/pairip/VMRunner;->loggingEnabled:Ljava/lang/String;
                return-void
            """.trimIndent())
        }
        // No native program may run: the .IAP verifier aborts while lazily bootstrapping a repacked
        // install. Return boxed Integer(1) — three callers cast to Integer/intValue, all others ignore it.
        if (!vmAlive) VmRunnerInvokeFingerprint.method.apply {
            // Keep the original instruction/catch layout intact: replace the first four opcodes with an
            // early boxed-1 return, leaving the rest unreachable (clearing tryBlocks leaves zero-length
            // catch ranges that ART rejects as "bad exception entry startAddr=5 endAddr=5").
            replaceInstruction(0, "const/4 v0, 0x1")
            replaceInstruction(1, "invoke-static {v0}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;")
            replaceInstruction(2, "move-result-object v0")
            replaceInstruction(3, "return-object v0")
        }

        // The VM-dispatched onCreate body would have installed the global configuration manager before
        // Hilt repositories are constructed. With no native program running, do it directly: w70 is the
        // only Lmh4 implementation (Hilt factory singleton), b65.j(Context,mh4) its sole writer.
        FlitsmeisterApplicationOnCreateFingerprint.method.apply {
            if (vmAlive) return@apply
            addInstruction(
                0,
                BuilderInstruction21c(Opcode.NEW_INSTANCE, 1, ImmutableTypeReference("Lw70;"))
            )
            addInstruction(
                1,
                BuilderInstruction35c(
                    Opcode.INVOKE_DIRECT, 2, 1, 5, 0, 0, 0,
                    ImmutableMethodReference(
                        "Lw70;", "<init>",
                        listOf("Landroid/content/Context;"), "V"
                    )
                )
            )
            addInstruction(
                2,
                BuilderInstruction35c(
                    Opcode.INVOKE_STATIC, 2, 5, 1, 0, 0, 0,
                    ImmutableMethodReference(
                        "Lb65;", "j",
                        listOf("Landroid/content/Context;", "Lmh4;"), "V"
                    )
                )
            )
            // Parse SDK: original onCreate initialised it (d8e.b) before any repository touches
            // ParseUser.getCurrentUser(); without it ParsePlugins is null and LauncherActivity NPEs.
            addInstruction(
                3,
                BuilderInstruction35c(
                    Opcode.INVOKE_STATIC, 1, 5, 0, 0, 0, 0,
                    ImmutableMethodReference(
                        "Ld8e;", "b",
                        listOf("Lnl/flitsmeister/FlitsmeisterApplication;"), "V"
                    )
                )
            )
        }

        // FlitsmeisterBaseService.onCreate is fully Java-side (no VM), but onStartCommand's handler posts
        // the foreground notification and now never runs. Post a minimal one ourselves so Android does not
        // raise ForegroundServiceDidNotStartInTimeException after its 5 s grace window.
        if (!vmAlive) BaseServiceOnCreateFingerprint.method.apply {
            // Inject immediately after super.onCreate(): before any preference conditional that can
            // return early, but late enough that the Context/NotificationManager are usable.
            addInstructions(
                1,
                """
                const-string v0, "notification"
                invoke-virtual {p0, v0}, Landroid/content/Context;->getSystemService(Ljava/lang/String;)Ljava/lang/Object;
                move-result-object v1
                check-cast v1, Landroid/app/NotificationManager;
                new-instance v2, Landroid/app/NotificationChannel;
                const-string v3, "fm_service"
                const-string v4, "Flitsmeister service"
                const/4 v5, 0x2
                invoke-direct {v2, v3, v4, v5}, Landroid/app/NotificationChannel;-><init>(Ljava/lang/String;Ljava/lang/CharSequence;I)V
                invoke-virtual {v1, v2}, Landroid/app/NotificationManager;->createNotificationChannel(Landroid/app/NotificationChannel;)V

                new-instance v2, Landroid/app/Notification${'$'}Builder;
                invoke-direct {v2, p0}, Landroid/app/Notification${'$'}Builder;-><init>(Landroid/content/Context;)V
                const-string v3, "fm_service"
                invoke-virtual {v2, v3}, Landroid/app/Notification${'$'}Builder;->setChannelId(Ljava/lang/String;)Landroid/app/Notification${'$'}Builder;
                invoke-virtual {p0}, Landroid/content/Context;->getApplicationInfo()Landroid/content/pm/ApplicationInfo;
                move-result-object v3
                iget v4, v3, Landroid/content/pm/ApplicationInfo;->icon:I
                invoke-virtual {v2, v4}, Landroid/app/Notification${'$'}Builder;->setSmallIcon(I)Landroid/app/Notification${'$'}Builder;
                const-string v3, "Flitsmeister"
                invoke-virtual {v2, v3}, Landroid/app/Notification${'$'}Builder;->setContentTitle(Ljava/lang/CharSequence;)Landroid/app/Notification${'$'}Builder;
                const/4 v4, 0x1
                invoke-virtual {v2, v4}, Landroid/app/Notification${'$'}Builder;->setOngoing(Z)Landroid/app/Notification${'$'}Builder;
                invoke-virtual {v2}, Landroid/app/Notification${'$'}Builder;->build()Landroid/app/Notification;
                move-result-object v3
                const/16 v4, 0x3039
                const/16 v5, 0x8
                move-object v0, p0
                check-cast v0, Landroid/app/Service;
                invoke-virtual {v0, v4, v3, v5}, Landroid/app/Service;->startForeground(ILandroid/app/Notification;I)V
                """.trimIndent()
            )
        }

        // Virtualised Activity overrides must still honour the framework contract; PairIP moved only
        // the super call into a hidden companion method and left these bodies as bare VM dispatch.
        // Use explicit BuilderInstruction35c: inline smali parsing of one-register INVOKE_SUPER is flaky.
        if (!vmAlive) CitsParkingOnResumeFingerprint.method.addInstruction(
            0,
            BuilderInstruction35c(Opcode.INVOKE_SUPER, 1, 5, 0, 0, 0, 0,
                ImmutableMethodReference("Lnl/flitsmeister/controllers/activities/base/BaseActivity;",
                    "onResume", emptyList(), "V"))
        )
        if (!vmAlive) CropImageOnCreateFingerprint.method.addInstruction(
            0,
            BuilderInstruction35c(Opcode.INVOKE_SUPER, 2, 5, 6, 0, 0, 0,
                ImmutableMethodReference("Lnl/flitsmeister/controllers/activities/base/BaseViewBindingActivity;",
                    "onCreate", listOf("Landroid/os/Bundle;"), "V"))
        )
        if (!vmAlive) HudOnCreateFingerprint.method.addInstruction(
            0,
            BuilderInstruction35c(Opcode.INVOKE_SUPER, 2, 5, 6, 0, 0, 0,
                ImmutableMethodReference("Lnl/flitsmeister/controllers/activities/base/BaseViewBindingActivity;",
                    "onCreate", listOf("Landroid/os/Bundle;"), "V"))
        )
        if (!vmAlive) MainOnCreateFingerprint.method.apply {
            addInstruction(
                0,
                BuilderInstruction35c(Opcode.INVOKE_SUPER, 2, 5, 6, 0, 0, 0,
                    ImmutableMethodReference("Lnl/flitsmeister/controllers/activities/base/BaseViewBindingActivity;",
                        "onCreate", listOf("Landroid/os/Bundle;"), "V"))
            )
            // The .IAP program normally runs MapLibre.getInstance(this) before inflating fragments;
            // without it the first attached page throws
            // org.maplibre.android.exceptions.MapLibreConfigurationException from MapView.<init>.
            // EdgeToEdge.enable is likewise part of the original onCreate (see MainComponentActivity).
            addInstructions(
                1,
                """
                invoke-static {p0}, Lorg/maplibre/android/MapLibre;->getInstance(Landroid/content/Context;)Lorg/maplibre/android/MapLibre;
                move-result-object v0
                const/4 v2, 0x3
                const/4 v1, 0x0
                invoke-static {p0, v1, v1, v2, v1}, Landroidx/activity/EdgeToEdge;->enable${'$'}default(Landroidx/activity/ComponentActivity;Landroidx/activity/SystemBarStyle;Landroidx/activity/SystemBarStyle;ILjava/lang/Object;)V
                """
            )
            // The .IAP program normally attaches the two-fragment pager adapter to viewPager after
            // setContentView. With VMRunner inert nothing does, so the map/list fragments never attach:
            // the window shows only static XML chrome (black body + search bar) and input goes nowhere.
            addInstructions(
                6,
                """
                invoke-virtual {p0}, Lnl/flitsmeister/fmx/activities/main/MainActivity;->x()Landroidx/viewbinding/ViewBinding;
                move-result-object v0
                invoke-interface {v0}, Landroidx/viewbinding/ViewBinding;->getRoot()Landroid/view/View;
                move-result-object v0
                const v1, 0x7f0a0622
                invoke-static {v0, v1}, Landroidx/viewbinding/ViewBindings;->findChildViewById(Landroid/view/View;I)Landroid/view/View;
                move-result-object v0
                check-cast v0, Landroidx/viewpager/widget/ViewPager;
                iget-object v1, p0, Lnl/flitsmeister/fmx/activities/main/MainActivity;->p2:Ltyi;
                invoke-interface {v1}, Lapa;->getValue()Ljava/lang/Object;
                move-result-object v1
                check-cast v1, Landroidx/viewpager/widget/PagerAdapter;
                invoke-virtual {v0, v1}, Landroidx/viewpager/widget/ViewPager;->setAdapter(Landroidx/viewpager/widget/PagerAdapter;)V
                """
            )
            // The .IAP program also runs MainActivity.setupTopAppContent and setUpTabViews: the two
            // ComposeView hosts in activity_main stay empty without them (only the static XML search
            // label remains visible). Their generated content lambdas survive as synthetic classes,
            // so reattach them directly. y9b = setupTopAppContent's top-level ComposableLambda body;
            // m8b = setUpTabViews' bottom navigation body.
            addInstructions(
                implementation!!.instructions.count() - 1,
                """
                const v1, 0x7f0a0287
                invoke-virtual {p0, v1}, Landroid/app/Activity;->findViewById(I)Landroid/view/View;
                move-result-object v0
                check-cast v0, Landroidx/compose/ui/platform/ComposeView;
                """
            )
            addInstruction(
                implementation!!.instructions.count() - 1,
                BuilderInstruction21c(Opcode.NEW_INSTANCE, 1, ImmutableTypeReference("Lm8b;"))
            )
            addInstruction(
                implementation!!.instructions.count() - 1,
                BuilderInstruction35c(Opcode.INVOKE_DIRECT, 2, 1, 5, 0, 0, 0,
                    ImmutableMethodReference("Lm8b;", "<init>",
                        listOf("Lnl/flitsmeister/fmx/activities/main/MainActivity;"), "V"))
            )
            addInstructions(
                implementation!!.instructions.count() - 1,
                """
                const v2, 2016718149
                const/4 v3, 0x1
                invoke-static {v2, v3, v1}, Landroidx/compose/runtime/internal/ComposableLambdaKt;->composableLambdaInstance(IZLjava/lang/Object;)Landroidx/compose/runtime/internal/ComposableLambda;
                move-result-object v1
                invoke-virtual {v0, v1}, Landroidx/compose/ui/platform/ComposeView;->setContent(Lp89;)V

                const v1, 0x7f0a05c0
                invoke-virtual {p0, v1}, Landroid/app/Activity;->findViewById(I)Landroid/view/View;
                move-result-object v0
                check-cast v0, Landroidx/compose/ui/platform/ComposeView;
                const/4 v2, 0x0
                """
            )
            addInstruction(
                implementation!!.instructions.count() - 1,
                BuilderInstruction21c(Opcode.NEW_INSTANCE, 1, ImmutableTypeReference("Ly9b;"))
            )
            addInstruction(
                implementation!!.instructions.count() - 1,
                BuilderInstruction35c(Opcode.INVOKE_DIRECT, 3, 1, 5, 6 - 4, 0, 0,
                    ImmutableMethodReference("Ly9b;", "<init>",
                        listOf("Ljava/lang/Object;", "I"), "V"))
            )
            addInstructions(
                implementation!!.instructions.count() - 1,
                """
                const v2, -1541514878
                const/4 v3, 0x1
                invoke-static {v2, v3, v1}, Landroidx/compose/runtime/internal/ComposableLambdaKt;->composableLambdaInstance(IZLjava/lang/Object;)Landroidx/compose/runtime/internal/ComposableLambda;
                move-result-object v1
                invoke-virtual {v0, v1}, Landroidx/compose/ui/platform/ComposeView;->setContent(Lp89;)V

                const v1, 0x7f0a04f2
                invoke-virtual {p0, v1}, Landroid/app/Activity;->findViewById(I)Landroid/view/View;
                move-result-object v0
                check-cast v0, Landroid/view/ViewGroup;
                invoke-virtual {p0}, Landroid/app/Activity;->getLayoutInflater()Landroid/view/LayoutInflater;
                move-result-object v2
                const v3, 0x7f0d0169
                invoke-virtual {v0}, Landroid/view/ViewGroup;->removeAllViews()V
                invoke-virtual {v2, v3, v0}, Landroid/view/LayoutInflater;->inflate(ILandroid/view/ViewGroup;)Landroid/view/View;
                return-void
                """
            )
        }
        if (!vmAlive) LauncherOnResumeFingerprint.method.apply {
            addInstruction(
                0,
                BuilderInstruction35c(Opcode.INVOKE_SUPER, 1, 5, 0, 0, 0, 0,
                    ImmutableMethodReference("Lnl/flitsmeister/controllers/activities/base/BaseActivity;",
                        "onResume", emptyList(), "V"))
            )
            // The native .IAP handler for key NHbEvgfoSYKPH7K4 (LauncherActivity.onResume) is what
            // dispatches intent extras/deeplinks and otherwise calls v() -> MainActivity. With the VM
            // inert VMRunner.invoke returns a boxed 1 and nothing navigates, so the splash stays forever.
            addInstructions(
                implementation!!.instructions.count() - 1,
                "invoke-virtual {p0}, Lnl/flitsmeister/launcher/presentation/LauncherActivity;->v()V"
            )
        }

        AbstractApplicationClinitFingerprint.method.addInstructions(0, "return-void")
        CoreComponentFactoryClinitFingerprint.method.addInstructions(0, "return-void")

        // Early <clinit> launchers are short-circuited so the native VM cannot start before
        // attachBaseContext has refreshed SignatureCheck.expected* to OUR signer digest; the single
        // launch call is made at the end of attachBaseContext (below). Running early would make the
        // .IAP program compare against the baked Play digest, fire the Store paywall and SIGSEGV.
        // With every String holder baked from the shipped VM constant table, no native program is
        // needed at all: gut launch() itself so ANY injected per-class <clinit> that calls it (not only
        // the two short-circuited here) cannot lazily boot .IAP and SIGSEGV on a re-signed build.
        if (!vmAlive) StartupLauncherLaunchFingerprint.method.apply {
            // Prepend only: keeping the original body/handlers byte-shifted keeps ART's verifier happy
            // (clearing a synchronized method leaves zero-length try ranges it rejects).
            addInstructions(0, "return-void")
        }
        // VMRunner.invoke is left native: the first protected handler call lazily starts the .IAP
        // program, which assigns every injected String holder field (e.g.
        // Lnl/flitsmeister/models/listitems/two/hg/vBSTPg;.*) that unvirtualised code sgets. Stubbing it
        // to 1 leaves those fields null and crashes on Class.getDeclaredField(null).

        // ORDER: refresh SignatureCheck.expected* BEFORE VMRunner.<clinit> loads libpairipcore (its
        // JNI_OnLoad validates the digest and, on mismatch, opens the Play paywall then SIGSEGVs).
        PairipApplicationAttachFingerprint.method.apply {
            runCatching { implementation!!.tryBlocks.clear() }
            removeInstructions(0, implementation!!.instructions.count())
            val prelude = """
                invoke-static {p1}, Lcom/pairip/SignatureCheck;->verifyIntegrity(Landroid/content/Context;)V
                invoke-static {p1}, Lcom/pairip/VMRunner;->setContext(Landroid/content/Context;)V
                invoke-static {p1}, Lcom/pairip/licensecheck/LicenseClient;->checkLicense(Landroid/content/Context;)V
                invoke-super {p0, p1}, Landroid/app/Application;->attachBaseContext(Landroid/content/Context;)V
            """.trimIndent()
            addInstructions(
                0,
                if (vmAlive) "$prelude\ninvoke-static {}, Lcom/pairip/StartupLauncher;->launch()V\nreturn-void"
                else "$prelude\nreturn-void"
            )
        }

        // Intercept PairIP's native Store paywall intent at the Application context dispatch point.
        runCatching {
            val pairipApp = mutableClassDefByOrNull("Lcom/pairip/application/Application;")
            if (pairipApp != null && pairipApp.methods.none { it.name == "startActivity" }) {
                val guardImpl = startActivityGuardImplementation(6, 4, 5)
                val guardMethod = ImmutableMethod(
                    "Lcom/pairip/application/Application;", "startActivity",
                    listOf(ImmutableMethodParameter("Landroid/content/Intent;", emptySet(), null)),
                    "V", AccessFlags.PUBLIC.value,
                    emptySet<ImmutableAnnotation>(), emptySet<HiddenApiRestriction>(), guardImpl
                )
                pairipApp.methods.add(MutableMethod(guardMethod))
            }
        }.onFailure { /* best-effort guard; never fail the patch on logging */ }

        // The VM is gutted (launch() inert, no explicit start), so the .IAP program never assigns the
        // injected String holders. Bake every holder read to a literal; values that must match real
        // members/literals are seeded here, everything else gets a semantic default per call site.
        bakeFlitsmeisterHolders(
            flitsmeisterHolderSeeds() +
            mapOf(
                // kotlinx BufferedChannel <clinit>: the ninth Unsafe offset (static wide 'y') is for
                // _closeCause$volatile, not a second bufferEndSegment entry; wrong member makes
                // Channel.isClosedForSend cast an ir2 segment handle to Throwable.
                "Lnl/flitsmeister/models/listitems/two/hg/vBSTPg;#fZoUDdhklmTddgL" to "_closeCause\$volatile",
                // androidx.room.RoomMasterTable.createInsertQuery appends this holder as the closing
                // "')"; baking it to the generic fallback "id" produced a malformed identity_hash SQL
                // literal ("...59f7id") and WorkDatabase failed to open.
                "Lzendesk/ui/android/common/loadmore/mgcd/Crbep;#arkfnuqieF" to "')",

                "Lnl/flitsmeister/repositories/push/YKSw/ZmNfNDnLCahA;#mrVzMJgUPJmGN" to "customAttributes_"
            )
        )
    }
}