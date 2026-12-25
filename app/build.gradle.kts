// Nightdrop: a music visualizer and screensaver for Android TV. No third-party libraries: the Android
// SDK, Kotlin's standard library and OpenGL ES 3.
//
// Build switches (all optional):
//   -PappId=<id>      the applicationId (default io.github.chungus_actual.nightdrop)
//   -Pbake=<dir>      a folder holding nightdrop.json (and the CA file it names) to build in as the
//                     default config; a nightdrop.json pushed to the device still wins (Config.kt)
//   -PwatchLabel=<name>  put the watch page (Watch.kt, `watch` in nightdrop.json) on the launcher as
//                     its own tile with this name; without it the tile is left out
//   -PwatchBanner=<drawable>  that tile's banner (default watch_banner)
//   -PextraRes=<dir>  one more resource folder, for a banner of your own
//   KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD (environment)
//                     sign the release build with that key; without them it is signed with the debug key
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "io.github.chungus_actual.nightdrop"
    compileSdk = 34

    defaultConfig {
        applicationId = (project.findProperty("appId") as String?) ?: "io.github.chungus_actual.nightdrop"
        minSdk = 28
        targetSdk = 34
        versionCode = 8
        versionName = "0.4.0"

        val watchLabel = project.findProperty("watchLabel") as String?
        resValue("bool", "watch_tile", if (watchLabel != null) "true" else "false")
        resValue("string", "watch_label", watchLabel ?: "Watch")
        manifestPlaceholders["watchBanner"] = "@drawable/" + ((project.findProperty("watchBanner") as String?) ?: "watch_banner")
    }

    (project.findProperty("extraRes") as String?)?.let { dir ->
        val extra = rootProject.file(dir)
        require(extra.isDirectory) { "-PextraRes: no folder $extra" }
        sourceSets.getByName("main").res.srcDir(extra)
    }

    (project.findProperty("bake") as String?)?.let { dir ->
        val baked = rootProject.file(dir)
        require(baked.resolve("nightdrop.json").isFile) { "-Pbake: no nightdrop.json in $baked" }
        sourceSets.getByName("main").assets.srcDir(baked)
    }

    val keystore = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (keystore != null) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
