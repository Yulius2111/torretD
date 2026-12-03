plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.torrenthub"
    compileSdk = 34
    defaultConfig { applicationId = "com.torrenthub"; minSdk = 24; targetSdk = 34; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    packaging { jniLibs.useLegacyPackaging = true }
}
dependencies {
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.frostwire:jlibtorrent:1.2.19.0")
    implementation("com.frostwire:jlibtorrent-android-arm:1.2.19.0")
    implementation("com.frostwire:jlibtorrent-android-arm64:1.2.19.0")
}
