// Top-level build file — plugin versions declared here, applied per-module.
plugins {
    id("com.android.application") version "8.2.2" apply false
    id("com.android.library") version "8.2.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.22" apply false
    // KSP version is tied to the Kotlin version: 1.9.22-1.0.17.
    id("com.google.devtools.ksp") version "1.9.22-1.0.17" apply false
    // Hilt plugin version matches the Hilt library version pinned in spec Section 1.2 (2.50).
    id("com.google.dagger.hilt.android") version "2.50" apply false
}
