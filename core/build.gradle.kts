plugins { alias(libs.plugins.kotlin.jvm) }

// No Android here on purpose: everything a note knows about time is testable without an emulator.
java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin { compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11 } }

dependencies { testImplementation(libs.junit) }
