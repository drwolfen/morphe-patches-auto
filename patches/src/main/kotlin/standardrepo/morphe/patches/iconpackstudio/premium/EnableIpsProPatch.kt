/**
 * Copyright 2026 crackpipe
 * Hand-written for ginlemon.iconpackstudio 2.5 build 003 (versionCode 250030).
 */

package standardrepo.morphe.patches.iconpackstudio.premium

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patches.all.misc.extension.sharedExtensionPatch
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.returnEarly
import com.android.tools.smali.dexlib2.builder.MutableMethodImplementation
import standardrepo.morphe.compatibility.Compat

/**
 * Enable Icon Pack Studio Pro.
 *
 * IPS derives its entire license state from one Kotlin combine transform,
 * IPSPurchaseRepository$licenseStateFlow$1.invokeSuspend(...), which folds three boolean flows
 * (lifetime purchase, subscription, promo/debug unlock) into a LicenseStatus(hasProAccess, ...)
 * value object (Lly1;). Every consumer - the GET PRO button, paywall screens, cloud sync and the
 * pro-only icon editing effects - reads that single flow.
 *
 * Replacing the body with a freshly built Lly1(true, true) keeps the reactive flow intact while
 * pinning premium access on, so no Play Billing round trip is needed for Pro to appear active.
 */
val enableIpsProPatch = bytecodePatch(
    name = "Enable Pro",
    description = "Unlocks Icon Pack Studio Pro (all premium features incl. Cloud Sync) and fixes Drive sign-in after re-signing via browser OAuth. Use this instead of De-Vanced's 'Unlock pro' for 2.5 build 003: that patch only matches the pre-obfuscation IPSPurchaseRepository class.",
    default = true
) {
    compatibleWith(Compat.ICONPACKSTUDIO)
    // Inject extensions/iconpackstudio.mpe (DriveOAuth) into the patched app's class pool.
    // Without this dependency the bundle carries the .mpe but no patch merges it, so the
    // drive.a.j call replacement would reference a missing class and throw NoClassDefFoundError.
    dependsOn(sharedExtensionPatch("iconpackstudio"))

    execute {
        fun growRegisters(impl: Any, extra: Int) {
            try {
                var f: java.lang.reflect.Field? = null
                var k: Class<*>? = impl::class.java
                while (k != null && f == null) {
                    try { f = k.getDeclaredField("registerCount") } catch (_: NoSuchFieldException) {}
                    k = k.superclass
                }
                if (f == null) {
                    for (fld in impl::class.java.declaredFields) {
                        if (fld.type == Int::class.javaPrimitiveType) { f = fld; break }
                    }
                }
                f!!.isAccessible = true
                f.setInt(impl, f.getInt(impl) + extra)
            } catch (_: Throwable) {}
        }

        val block = """
            new-instance v0, Lly1;
            const/4 v1, 0x1
            const/4 v2, 0x1
            invoke-direct {v0, v1, v2}, Lly1;-><init>(ZZ)V
            return-object v0
        """.trimIndent()

        val holder = mutableClassDefBy(
            "Lginlemon/flower/ipsLicense/billing/IPSPurchaseRepository\$licenseStateFlow\$1;"
        )
        val combine = holder.methods.first {
            it.name == "invokeSuspend" && it.parameters.size == 1
        }
        val impl: MutableMethodImplementation = combine.implementation!!
        growRegisters(impl, 4)
        val orig = impl.instructions.count()
        combine.removeInstructions(0, orig)
        combine.addInstructions(0, block)

        check(combine.implementation!!.instructions.count() > 0) { "IPS license combine not patched" }

        // The reactive flow covers Compose/binding consumers (GET PRO button, paywall state),
        // but several call sites read the synchronous repository predicate L...a;->b()Z instead:
        // ExportService resolution/watermark checks, cloud-backup availability in preferences,
        // LibraryFragment's action gating, the community feed's lock flags and WelcomeActivity's
        // own upsell guard. Force that predicate true as well.
        val repository = mutableClassDefBy("Lginlemon/flower/ipsLicense/billing/a;")
        val hasProAccess = repository.methods.first { it.name == "b" && it.returnType == "Z" }
        hasProAccess.returnEarly(true)

        // Cloud Sync: drive.a.j asks GMS for a drive.appdata token, but Google validates the
        // calling package's signing certificate against the OAuth client registered in IPS'
        // Cloud project. A re-signed APK therefore gets no access token even after an account is
        // picked - the chooser closes and gdrive_access_token stays unwritten. Route that call
        // through the extension's loopback browser OAuth (cached token -> silent refresh ->
        // sign-in), which does not depend on Play Services signature checks.
        val drive = mutableClassDefBy("Lginlemon/flower/googleDriveSdk/drive/a;")
        val authorize = drive.methods.first { it.name == "j" && it.parameters.size == 2 }
        authorize.removeInstructions(0, authorize.implementation!!.instructions.count())
        authorize.addInstructions(
            0,
            """
                invoke-static/range {p0 .. p1}, Lstandardrepo/morphe/extension/iconpackstudio/DriveOAuth;->authorize(Ljava/lang/Object;Landroid/content/Context;)V
                return-void
            """.trimIndent(),
        )
    }
}
