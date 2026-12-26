plugins {
    id("com.android.application") version "9.4.0" apply false
    // AGP 9.4 supplies built-in Kotlin; the Compose compiler plugin aligns its KGP version.
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}
