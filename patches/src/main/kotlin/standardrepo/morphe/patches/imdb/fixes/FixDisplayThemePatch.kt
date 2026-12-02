/**
 * Copyright 2026 crackpipe
 * Hand-written for com.imdb.mobile v9.3.7.109370600 — Display settings + System theme.
 *
 * Two defects in the stock app surface once Pro is forced on:
 *
 *  1) Settings -> Display crashes with
 *       IndexOutOfBoundsException: Index -1 out of bounds for length 2
 *     at AppThemeSpinner.itemStringToPreselect(), called from AbstractTextSpinner.execute()
 *     during DisplayPreferencesFragment.bindView() inflation.
 *
 *     getDisplayStrings() builds its list by iterating getThemeOptions() and mapping enum
 *     ordinals through the when-table; PRO_LIGHT_THEME logs "Pro app theme should not be
 *     selectable" and maps to the literal "INVALID", DEBUG_PURPLE_THEME maps to "Debug Purple".
 *     The original preselection does `List.indexOf(preference)` over that same display list, so a
 *     stored/default DARK_THEME (index 1 in options) is searched as the string "DARK_THEME",
 *     never found, and -1 goes straight into List.get(). A forced-Pro build defaults to
 *     PRO_LIGHT_THEME which likewise has no matching row.
 *
 *  2) There is no follow-the-system choice: AppThemePreference only knows LIGHT/DARK (plus Pro /
 *     Debug variants), so a fresh install always picks Dark or Light regardless of the phone's
 *     uiMode. We add a third spinner row backed by the existing localized string resource
 *     app_language_system_default ("System default"), persist it as "SYSTEM", and resolve it in
 *     IMDbPreferences.getAppThemePreference() from Configuration.uiMode & UI_MODE_NIGHT_MASK.
 *
 * Preference access uses Context.getSharedPreferences("APP_THEME_PREFS") / key "APP_THEME"
 * directly (the same file/key IMDbPrefFileName.APP_THEME_PREF_NAME + IMDbPreferences.APP_THEME),
 * which avoids relying on Kotlin-internal helper overloads that may not exist after R8 and on
 * private constructors of the pref-name object classes.
 */

package standardrepo.morphe.patches.imdb.fixes

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.removeInstructions
import app.morphe.patcher.patch.bytecodePatch
import standardrepo.morphe.compatibility.Compat

object AppThemeSpinnerDisplayStringsFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/view/spinner/AppThemeSpinner;",
    returnType = "Ljava/util/List;",
    name = "getDisplayStrings"
)

object AppThemeSpinnerItemStringToPreselectFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/view/spinner/AppThemeSpinner;",
    returnType = "Ljava/lang/String;",
    parameters = listOf(),
    name = "itemStringToPreselect"
)

object AppThemeSpinnerItemClickedFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/view/spinner/AppThemeSpinner;",
    returnType = "V",
    parameters = listOf("Ljava/lang/CharSequence;"),
    name = "itemClicked"
)

object GetAppThemePreferenceFingerprint : Fingerprint(
    definingClass = "Lcom/imdb/mobile/util/android/IMDbPreferences;",
    returnType = "Lcom/imdb/mobile/util/android/AppThemePreference;",
    parameters = listOf("Landroid/content/Context;"),
    name = "getAppThemePreference"
)

/**
 * Grow a method's register frame by [extra] locals so the replacement body has scratch space.
 * The count is stored in a private field on dexlib2's implementation objects (no public setter).
 */
private fun bumpLocals(impl: com.android.tools.smali.dexlib2.builder.MutableMethodImplementation, extra: Int) {
    var f: java.lang.reflect.Field? = null
    var c: Class<*>? = impl.javaClass
    while (c != null && f == null) {
        try { f = c.getDeclaredField("registerCount") } catch (_: NoSuchFieldException) {}
        c = c.superclass
    }
    if (f == null) {
        for (fl in impl.javaClass.declaredFields) {
            if (fl.type == Int::class.javaPrimitiveType && fl.getInt(impl) == impl.registerCount) {
                f = fl; break
            }
        }
    }
    val rf = f ?: error("registerCount field not found")
    rf.isAccessible = true
    rf.setInt(impl, impl.registerCount + extra)
}

val fixDisplayThemePatch = bytecodePatch(
    name = "Fix Display settings & System theme",
    description = "Stops Settings -> Display from crashing (theme spinner index -1) and adds a " +
        "\"System default\" app theme that follows the phone's light/dark mode."
) {
    compatibleWith(Compat.IMDB)

    execute {
        // --- 1. Spinner display rows: Light, Dark, System -------------------------------
        AppThemeSpinnerDisplayStringsFingerprint.method.apply {
            removeInstructions(0, implementation!!.instructions.size)
            addInstructions(0, """
                new-instance v0, Ljava/util/ArrayList;
                const/4 v1, 0x3
                invoke-direct {v0, v1}, Ljava/util/ArrayList;-><init>(I)V

                invoke-virtual {p0}, Landroid/view/View;->getContext()Landroid/content/Context;
                move-result-object v2
                sget v3, Lcom/imdb/mobile/core/R${'$'}string;->app_theme_light:I
                invoke-virtual {v2, v3}, Landroid/content/Context;->getString(I)Ljava/lang/String;
                move-result-object v2
                invoke-virtual {v0, v2}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z

                invoke-virtual {p0}, Landroid/view/View;->getContext()Landroid/content/Context;
                move-result-object v2
                sget v3, Lcom/imdb/mobile/core/R${'$'}string;->app_theme_dark:I
                invoke-virtual {v2, v3}, Landroid/content/Context;->getString(I)Ljava/lang/String;
                move-result-object v2
                invoke-virtual {v0, v2}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z

                invoke-virtual {p0}, Landroid/view/View;->getContext()Landroid/content/Context;
                move-result-object v2
                sget v3, Lcom/imdb/mobile/core/R${'$'}string;->app_language_system_default:I
                invoke-virtual {v2, v3}, Landroid/content/Context;->getString(I)Ljava/lang/String;
                move-result-object v2
                invoke-virtual {v0, v2}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z

                return-object v0
            """.trimIndent())
        }

        // --- 2. Preselection: map the stored pref value onto a row index ------------------
        AppThemeSpinnerItemStringToPreselectFingerprint.method.apply {
            val impl = implementation!!
            bumpLocals(impl, 6)   // was regs=3 ins=1 -> locals v0..v7 free, this=v8
            removeInstructions(0, impl.instructions.size)
            addInstructions(0, """
                invoke-virtual {p0}, Landroid/view/View;->getContext()Landroid/content/Context;
                move-result-object v0
                const-string v2, "APP_THEME_PREFS"
                const/4 v4, 0x0
                invoke-virtual {v0, v2, v4}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
                move-result-object v1
                const-string v3, "APP_THEME"
                const-string v4, "SYSTEM"
                invoke-interface {v1, v3, v4}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
                move-result-object v5

                new-instance v0, Ljava/util/HashMap;
                invoke-direct {v0}, Ljava/util/HashMap;-><init>()V
                const/4 v2, 0x2
                invoke-static {v2}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
                move-result-object v3
                invoke-virtual {v0, v5, v3}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v6

                const-string v1, "LIGHT_THEME"
                const/4 v2, 0x0
                invoke-static {v2}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
                move-result-object v3
                invoke-virtual {v0, v1, v3}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v4

                const-string v1, "DARK_THEME"
                const/4 v2, 0x1
                invoke-static {v2}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
                move-result-object v3
                invoke-virtual {v0, v1, v3}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v6

                const-string v1, "PRO_LIGHT_THEME"
                const/4 v2, 0x0
                invoke-static {v2}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
                move-result-object v3
                invoke-virtual {v0, v1, v3}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v4

                const-string v1, "DEBUG_PURPLE_THEME"
                const/4 v2, 0x1
                invoke-static {v2}, Ljava/lang/Integer;->valueOf(I)Ljava/lang/Integer;
                move-result-object v3
                invoke-virtual {v0, v1, v3}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v4

                invoke-virtual {v0, v5}, Ljava/util/HashMap;->get(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v7
                check-cast v7, Ljava/lang/Integer;
                invoke-virtual {v7}, Ljava/lang/Integer;->intValue()I
                move-result v7

                invoke-direct {p0}, Lcom/imdb/mobile/view/spinner/AppThemeSpinner;->getDisplayStrings()Ljava/util/List;
                move-result-object v6
                invoke-interface {v6, v7}, Ljava/util/List;->get(I)Ljava/lang/Object;
                move-result-object v5
                check-cast v5, Ljava/lang/String;
                return-object v5
            """.trimIndent())
        }

        // --- 3. Item click: map the clicked label to its pref value and restart -------------
        AppThemeSpinnerItemClickedFingerprint.method.apply {
            val impl = implementation!!
            bumpLocals(impl, 8)   // was regs=4 ins=2 -> locals v0..v9 free, this=v10, arg=v11
            removeInstructions(0, impl.instructions.size)
            addInstructions(0, """
                invoke-virtual {p0}, Landroid/view/View;->getContext()Landroid/content/Context;
                move-result-object v1

                const-string v2, "APP_THEME_PREFS"
                const/4 v3, 0x0
                invoke-virtual {v1, v2, v3}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
                move-result-object v4

                invoke-static {p1}, Ljava/lang/String;->valueOf(Ljava/lang/Object;)Ljava/lang/String;
                move-result-object v7

                invoke-virtual {p0}, Landroid/view/View;->getTag()Ljava/lang/Object;
                move-result-object v2
                if-eqz v2, :no_tag_first
                goto :do_compare_clicks

                :no_tag_first
                const-string v3, "first_layout_callback"
                invoke-virtual {p0, v3}, Landroid/view/View;->setTag(Ljava/lang/Object;)V
                return-void

                :do_compare_clicks
                new-instance v2, Ljava/util/HashMap;
                invoke-direct {v2}, Ljava/util/HashMap;-><init>()V
                const-string v6, "SYSTEM"
                invoke-virtual {v2, v7, v6}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v3

                sget v8, Lcom/imdb/mobile/core/R${'$'}string;->app_theme_light:I
                invoke-virtual {v1, v8}, Landroid/content/Context;->getString(I)Ljava/lang/String;
                move-result-object v9
                const-string v5, "LIGHT_THEME"
                invoke-virtual {v2, v9, v5}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v0

                sget v8, Lcom/imdb/mobile/core/R${'$'}string;->app_theme_dark:I
                invoke-virtual {v1, v8}, Landroid/content/Context;->getString(I)Ljava/lang/String;
                move-result-object v9
                const-string v5, "DARK_THEME"
                invoke-virtual {v2, v9, v5}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v0

                sget v8, Lcom/imdb/mobile/core/R${'$'}string;->app_language_system_default:I
                invoke-virtual {v1, v8}, Landroid/content/Context;->getString(I)Ljava/lang/String;
                move-result-object v9
                const-string v6, "SYSTEM"
                invoke-virtual {v2, v9, v6}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v0

                invoke-virtual {v2, v7}, Ljava/util/HashMap;->get(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v0
                check-cast v0, Ljava/lang/String;

                invoke-interface {v4}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
                move-result-object v3
                const-string v2, "APP_THEME"
                invoke-interface {v3, v2, v0}, Landroid/content/SharedPreferences${'$'}Editor;->putString(Ljava/lang/String;Ljava/lang/String;)Landroid/content/SharedPreferences${'$'}Editor;
                move-result-object v3
                invoke-interface {v3}, Landroid/content/SharedPreferences${'$'}Editor;->commit()Z

                new-instance v9, Landroid/content/Intent;
                invoke-virtual {p0}, Lcom/imdb/mobile/view/spinner/AppThemeSpinner;->getActivity()Lcom/imdb/mobile/activity/bottomnav/BottomNavActivity;
                move-result-object v7
                sget-object v8, Lcom/imdb/mobile/application/AppVersionHolder;->Companion:Lcom/imdb/mobile/application/AppVersionHolder${'$'}Companion;
                invoke-virtual {v8}, Lcom/imdb/mobile/application/AppVersionHolder${'$'}Companion;->getHOME_ACTIVITY_CLASS()Ljava/lang/Class;
                move-result-object v6
                invoke-direct {v9, v7, v6}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V
                const v6, 0x10008000
                invoke-virtual {v9, v6}, Landroid/content/Intent;->setFlags(I)Landroid/content/Intent;
                invoke-virtual {p0}, Lcom/imdb/mobile/view/spinner/AppThemeSpinner;->getActivity()Lcom/imdb/mobile/activity/bottomnav/BottomNavActivity;
                move-result-object v7
                invoke-virtual {v7, v9}, Landroid/content/Context;->startActivity(Landroid/content/Intent;)V
                invoke-virtual {p0}, Lcom/imdb/mobile/view/spinner/AppThemeSpinner;->getActivity()Lcom/imdb/mobile/activity/bottomnav/BottomNavActivity;
                move-result-object v6
                invoke-virtual {v6}, Landroid/app/Activity;->finish()V
                return-void
            """.trimIndent())
        }

        // --- 4. Preference read: "SYSTEM" resolves against the phone's night mode ---------
        GetAppThemePreferenceFingerprint.method.apply {
            val impl = implementation!!
            bumpLocals(impl, 5)   // was regs=9 ins=2 -> locals v0..v11 free, this=v12 context=v13
            removeInstructions(0, impl.instructions.size)
            addInstructions(0, """
                invoke-virtual {p1}, Landroid/content/Context;->getResources()Landroid/content/res/Resources;
                move-result-object v6
                invoke-virtual {v6}, Landroid/content/res/Resources;->getConfiguration()Landroid/content/res/Configuration;
                move-result-object v7
                iget v8, v7, Landroid/content/res/Configuration;->uiMode:I
                const/16 v10, 0x30
                and-int v8, v8, v10
                const/16 v9, 0x10
                sub-int v8, v8, v9
                div-int v8, v8, v9
                const/4 v10, 0x1
                and-int v8, v8, v10   # UNDEFINED(0)->-1 maps to DARK row instead of out-of-bounds

                const/4 v11, 0x2
                new-array v7, v11, [Lcom/imdb/mobile/util/android/AppThemePreference;
                sget-object v10, Lcom/imdb/mobile/util/android/AppThemePreference;->LIGHT_THEME:Lcom/imdb/mobile/util/android/AppThemePreference;
                const/4 v6, 0x0
                aput-object v10, v7, v6
                sget-object v11, Lcom/imdb/mobile/util/android/AppThemePreference;->DARK_THEME:Lcom/imdb/mobile/util/android/AppThemePreference;
                const/4 v9, 0x1
                aput-object v11, v7, v9

                aget-object v4, v7, v8

                const-string v3, "APP_THEME_PREFS"
                const/4 v10, 0x0
                invoke-virtual {p1, v3, v10}, Landroid/content/Context;->getSharedPreferences(Ljava/lang/String;I)Landroid/content/SharedPreferences;
                move-result-object v2
                const-string v6, "APP_THEME"
                const-string v9, "SYSTEM"
                invoke-interface {v2, v6, v9}, Landroid/content/SharedPreferences;->getString(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
                move-result-object v5

                new-instance v3, Ljava/util/HashMap;
                invoke-direct {v3}, Ljava/util/HashMap;-><init>()V
                invoke-virtual {v3, v5, v4}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v0

                const-string v6, "LIGHT_THEME"
                sget-object v7, Lcom/imdb/mobile/util/android/AppThemePreference;->LIGHT_THEME:Lcom/imdb/mobile/util/android/AppThemePreference;
                invoke-virtual {v3, v6, v7}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v2
                const-string v9, "DARK_THEME"
                sget-object v10, Lcom/imdb/mobile/util/android/AppThemePreference;->DARK_THEME:Lcom/imdb/mobile/util/android/AppThemePreference;
                invoke-virtual {v3, v9, v10}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v6
                const-string v7, "PRO_LIGHT_THEME"
                sget-object v11, Lcom/imdb/mobile/util/android/AppThemePreference;->LIGHT_THEME:Lcom/imdb/mobile/util/android/AppThemePreference;
                invoke-virtual {v3, v7, v11}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v9
                const-string v10, "DEBUG_PURPLE_THEME"
                sget-object v2, Lcom/imdb/mobile/util/android/AppThemePreference;->DEBUG_PURPLE_THEME:Lcom/imdb/mobile/util/android/AppThemePreference;
                invoke-virtual {v3, v10, v2}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v7

                invoke-virtual {v3, v5}, Ljava/util/HashMap;->get(Ljava/lang/Object;)Ljava/lang/Object;
                move-result-object v0
                check-cast v0, Lcom/imdb/mobile/util/android/AppThemePreference;
                return-object v0
            """.trimIndent())
        }
    }
}
