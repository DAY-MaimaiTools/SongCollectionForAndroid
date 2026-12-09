import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Keep provider credentials out of tracked source. Environment variables also support CI builds.
val localApiProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
fun apiProperty(name: String, default: String = ""): String =
    System.getenv(name)?.takeIf { it.isNotBlank() } ?: localApiProperties.getProperty(name, default)
val usagiDevToken = localApiProperties.getProperty("USAGI_DEV_TOKEN")?.takeIf { it.isNotBlank() }
    ?: System.getenv("USAGI_DEV_TOKEN")?.takeIf { it.isNotBlank() }
    ?: ""
fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n") + "\""

val luceneCoreRaw by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

val patchLuceneCore by tasks.registering {
    val inputJars = luceneCoreRaw.incoming.files
    inputs.files(inputJars)
    val output = layout.buildDirectory.file("patched-libs/lucene-core.jar")
    outputs.file(output)
    doLast {
        val from = "java/lang/ClassValue".toByteArray()
        val to = "com/day/c/ClassValue".toByteArray()
        check(from.size == to.size)
        val outFile = output.get().asFile
        outFile.parentFile.mkdirs()
        fun replaceBytes(haystack: ByteArray) {
            var i = 0
            while (i <= haystack.size - from.size) {
                var j = 0
                while (j < from.size && haystack[i + j] == from[j]) j++
                if (j == from.size) {
                    for (k in to.indices) haystack[i + k] = to[k]
                    i += from.size
                } else {
                    i++
                }
            }
        }
        ZipFile(inputJars.singleFile).use { zip ->
            ZipOutputStream(outFile.outputStream().buffered()).use { zos ->
                for (entry in zip.entries()) {
                    val bytes = zip.getInputStream(entry).readBytes()
                    if (entry.name.endsWith(".class")) replaceBytes(bytes)
                    zos.putNextEntry(ZipEntry(entry.name))
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }
        }
    }
}

android {
    namespace = "com.day.songcollection"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.day.songcollection"
        minSdk = 30
        targetSdk = 35
        versionCode = 14
        versionName = "0.2.6"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "LXNS_OAUTH_CLIENT_ID", "\"08e4d67d-55ca-446e-b510-21e629e2a0be\"")
        buildConfigField(
            "String", "USAGI_API_BASE_URL",
            buildConfigString(apiProperty("USAGI_API_BASE_URL", "https://api.turou.fun/leporidae"))
        )
        buildConfigField("String", "USAGI_DEV_TOKEN", buildConfigString(usagiDevToken))
        buildConfigField(
            "String", "MAIMAI_PREVIEW_ASSET_BASE_URL",
            buildConfigString(apiProperty("MAIMAI_PREVIEW_ASSET_BASE_URL", "https://assets2.lxns.net/maimai"))
        )
        buildConfigField("String", "LXNS_OAUTH_REDIRECT_URI", "\"urn:ietf:wg:oauth:2.0:oob\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/asserts", "src/main/assets")
        }
    }
    packaging {
        resources {
            excludes += setOf("META-INF/LICENSE.txt", "META-INF/NOTICE.txt", "META-INF/DEPENDENCIES")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    luceneCoreRaw(libs.lucene.core)
    implementation(files(patchLuceneCore))
    implementation(libs.lucene.analysis.common) {
        exclude(group = "org.apache.lucene", module = "lucene-core")
    }
    implementation(libs.androidx.datastore.preferences)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
