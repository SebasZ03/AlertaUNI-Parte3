import java.util.Properties
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("kotlin-kapt")
    alias(libs.plugins.dagger.hilt)
    id("org.jetbrains.kotlin.plugin.serialization")
}

val localConfig = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val sharedConfig = Properties().apply {
    rootProject.file("config/backend.properties").inputStream().use { load(it) }
}
fun appConfig(name: String): String = providers.gradleProperty(name).orNull
    ?: System.getenv(name) ?: localConfig.getProperty(name) ?: sharedConfig.getProperty(name, "")
fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
val publicKey = appConfig("SUPABASE_PUBLIC_KEY")
val legacyPayload = runCatching { String(Base64.getUrlDecoder().decode(publicKey.split('.')[1])) }.getOrDefault("")
check(!publicKey.startsWith("sb_secret_") && !legacyPayload.contains("service_role")) {
    "SUPABASE_PUBLIC_KEY debe ser publishable/anon; nunca una clave administrativa."
}
val firebaseConfigured = file("google-services.json").exists()
if (firebaseConfigured) apply(plugin = "com.google.gms.google-services")
else logger.warn("FCM pendiente: falta app/google-services.json. No se usara una configuracion simulada.")

android {
    namespace = "com.erns.alertauni"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.erns.alertauni"
        minSdk = 28
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "SUPABASE_URL", quoted(appConfig("SUPABASE_URL")))
        buildConfigField("String", "SUPABASE_PUBLIC_KEY", quoted(publicKey))
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", quoted(appConfig("GOOGLE_WEB_CLIENT_ID")))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    testOptions {
        // android.util.Log devuelve valores por defecto en pruebas JVM (ViewModels del muro).
        unitTests.isReturnDefaultValues = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        getByName("main") {
            java.srcDirs("src/main/java", "src/main/kotlin")
        }
    }
}

dependencies {
    implementation("androidx.security:security-crypto:1.1.0")
    implementation("io.github.jan-tennert.supabase:functions-kt:2.5.0")
    implementation("io.github.jan-tennert.supabase:postgrest-kt:2.5.0")
    implementation("io.github.jan-tennert.supabase:gotrue-kt:2.5.0")
    implementation("io.github.jan-tennert.supabase:realtime-kt:2.5.0")
    
    implementation("io.ktor:ktor-client-android:2.3.11")
    implementation("io.ktor:ktor-client-okhttp:2.3.11")
    implementation("io.ktor:ktor-client-cio:2.3.11")
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.hilt.work)
    kapt("androidx.hilt:hilt-compiler:1.3.0")
    implementation(libs.dagger.hilt.android)
    implementation(libs.firebase.dataconnect)
    implementation(libs.generativeai)
    kapt(libs.dagger.hilt.compiler)
    kapt(libs.kotlinx.metadata.jvm)

    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    implementation(platform("com.google.firebase:firebase-bom:34.1.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-auth")

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.firebase.firestore)
    kapt(libs.androidx.room.compiler)
    implementation(libs.androidx.runtime.livedata)

    // Google Sign-In and Credentials
    implementation("com.google.android.gms:play-services-auth:21.3.0")
    implementation("com.google.android.gms:play-services-base:18.5.0")
    implementation(libs.androidx.credentials.core)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.google.identity.googleid)
    implementation(libs.google.play.services.auth) //agregado para manejar la autenticación de Google

    implementation("androidx.datastore:datastore-preferences:1.0.0")

    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)

    testImplementation(libs.junit)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")

    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.2")

    implementation("androidx.work:work-runtime-ktx:2.10.5")
    implementation("androidx.hilt:hilt-work:1.2.0")
    kapt("androidx.hilt:hilt-compiler:1.2.0")
}

configurations.all {
    exclude(group = "com.intellij", module = "annotations")
}
