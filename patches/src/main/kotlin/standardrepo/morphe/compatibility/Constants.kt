/**
 * Copyright 2026 crackpipe
 * Auto-maintained app compatibility registry.
 */

package standardrepo.morphe.compatibility

import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility

object Compat {
    // Template demo patch, SCOPED to com.example.app. It used to declare no compatibleWith()
    // (universal), which made it applicable to every package and put a second patch on every
    // app card; scoping keeps exactly ONE patch per app. Stays as the gate's negative-control
    // target (fingerprint present, package not declared by a real app patch).
    val EXAMPLE = Compatibility(
        name = "Example App",
        packageName = "com.example.app",
        appIconColor = 0xFF0000,
        targets = listOf(AppTarget("1.0.0"))
    )

    val SLEEP = Compatibility(
        name = "Sleep",
        packageName = "com.urbandroid.sleep",
        appIconColor = 0x7EC381,
        targets = listOf(AppTarget("20261006", 2311718, isExperimental = true))
    )

    val DUOLINGO = Compatibility(
        name = "Duolingo",
        packageName = "com.duolingo",
        appIconColor = 0x57CB01,
        targets = listOf(AppTarget("6.106.7", 2508),  AppTarget("6.105.2", 2497), AppTarget("6.105.1", 2496), AppTarget("6.101.2", 2476), AppTarget("6.101.1") )
    )

    val BEND = Compatibility(
        name = "Bend",
        packageName = "com.bowerydigital.bend",
        appIconColor = 0x1573A7,
        targets = listOf(AppTarget("7.8.0", 215, isExperimental = true))
    )

    val INVESTING = Compatibility(
        name = "Investing",
        packageName = "com.fusionmedia.investing",
        appIconColor = 0x20282E,
        targets = listOf(AppTarget("6.52", 1660))
    )

    val BLURWALLPAPER = Compatibility(
        name = "Blurwallpaper",
        packageName = "apps.automan.blurwallpaper",
        appIconColor = 0x497246,
        targets = listOf(AppTarget("3.0.0", 32, isExperimental = true))
    )

    val UNTAPPD = Compatibility(
        name = "Untappdllc",
        packageName = "com.untappdllc.app",
        appIconColor = 0xDFA200,
        targets = listOf(AppTarget("5.0.3", 2147102969))
    )

    val AIRHORN = Compatibility(
        name = "Airhorn",
        packageName = "apps.infinite.airhorn",
        appIconColor = 0xB4A6CE,
        targets = listOf(AppTarget("3.11", 40))
    )

    val SMARTLAUNCHER = Compatibility(
        name = "Smart Launcher",
        packageName = "ginlemon.flowerfree",
        appIconColor = 0x2E9E6B,
        targets = listOf(AppTarget("6.6 build 026", 660260))
    )

    val ICONPACKSTUDIO = Compatibility(
        name = "Icon Pack Studio",
        packageName = "ginlemon.iconpackstudio",
        appIconColor = 0x7C4DFF,
        targets = listOf(AppTarget("2.5 build 003", 250030))
    )

    val WASHINGTONPOST = Compatibility(
        name = "The Washington Post",
        packageName = "com.washingtonpost.android",
        appIconColor = 0x1A4C7D,
        targets = listOf(AppTarget("7.20.1 (3247)", 2279))
    )

    val FLITSMEISTER = Compatibility(
        name = "Flitsmeister",
        packageName = "nl.flitsmeister",
        appIconColor = 0x5C0115,
        targets = listOf(AppTarget("15.2.0", 1295, isExperimental = true))
    )

    val IMDB = Compatibility(
        name = "Imdb",
        packageName = "com.imdb.mobile",
        appIconColor = 0xDA19C8,
        targets = listOf(AppTarget("9.3.7.109370600", 109370600))
    )

    val READER_SP = Compatibility(
        name = "The Wall Street Journal",
        packageName = "wsj.reader_sp",
        appIconColor = 0x57BBE4,
        targets = listOf(AppTarget("15.14.0.44975", 710044975, isExperimental = true))
    )

    // Entries are appended by the crackpipe generator:
    // val APP_NAME = Compatibility(
    //     name = "App Name",
    //     packageName = "com.example.app",
    //     appIconColor = 0xRRGGBB,
    //     targets = listOf(AppTarget("1.2.3"))
    // )
}
