plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "io.github.kar3m1.svoi"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.github.kar3m1.svoi"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { checkReleaseBuilds = false }
    // Копия сайта внутри приложения: работает и без интернета
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("site"))
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
val site = tasks.register<Copy>("copySite") {
    from(rootDir.parentFile) { include("index.html", "config.json", "manifest.webmanifest", "icon-*.png", "fonts/**") }
    into(layout.buildDirectory.dir("site/svoi"))
}
tasks.named("preBuild") { dependsOn(site) }
dependencies {
    implementation("androidx.core:core:1.16.0")
    implementation("org.unifiedpush.android:connector:3.3.6")
    implementation("org.unifiedpush.android:embedded-fcm-distributor:3.1.0")
}
