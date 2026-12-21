import com.github.triplet.gradle.androidpublisher.ReleaseStatus
import java.util.Properties
import javax.inject.Inject
import org.gradle.api.DefaultTask
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    id("com.android.application")
    id("com.github.triplet.play")
}

val gdxVersion = "1.14.2"
val natives: Configuration = configurations.create("natives")

val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties") // local only, git-ignored
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingValue(env: String, prop: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty(prop)?.takeIf { it.isNotBlank() }

android {
    namespace = "com.happypuppy.chopperandbuggy"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.happypuppy.chopperandbuggy"
        minSdk = 26
        targetSdk = 36
        versionCode = (project.findProperty("versionCode") as String?)?.toInt()
            ?: System.getenv("VERSION_CODE")?.toInt()
            ?: 3
        versionName = (project.findProperty("versionName") as String?)
            ?: System.getenv("VERSION_NAME")
            ?: "1.1.1"

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    val releaseKeystorePath = signingValue("ANDROID_KEYSTORE_PATH", "storeFile")
    val releaseStorePassword = signingValue("ANDROID_KEYSTORE_PASSWORD", "storePassword")
    val releaseKeyAlias = signingValue("ANDROID_KEY_ALIAS", "keyAlias")
    val releaseKeyPassword = signingValue("ANDROID_KEY_PASSWORD", "keyPassword")
    signingConfigs {
        if (releaseKeystorePath != null) {
            val missing = buildList {
                if (releaseStorePassword == null) add("ANDROID_KEYSTORE_PASSWORD / storePassword")
                if (releaseKeyAlias == null) add("ANDROID_KEY_ALIAS / keyAlias")
                if (releaseKeyPassword == null) add("ANDROID_KEY_PASSWORD / keyPassword")
            }
            require(missing.isEmpty()) {
                "Release keystore configured but missing signing values: ${missing.joinToString(", ")}"
            }
            create("release") {
                storeFile = rootProject.file(releaseKeystorePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseKeystorePath != null) {
                signingConfig = signingConfigs.getByName("release")
            }
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            // Required for 16 KB page-size alignment on Android 15+/16+.
            useLegacyPackaging = false
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

tasks.withType<Test>().configureEach {
    javaLauncher.set(
        javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    )
}

abstract class SyncAndroidNativesTask : DefaultTask() {
    @get:Inject
    abstract val fs: FileSystemOperations

    @get:Inject
    abstract val archives: ArchiveOperations

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val nativeJars: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun syncNatives() {
        val jars = nativeJars.files
        fs.sync {
            into(outputDir)
            jars.forEach { jar ->
                val abi = when {
                    jar.name.contains("natives-arm64-v8a") -> "arm64-v8a"
                    jar.name.contains("natives-x86_64") -> "x86_64"
                    else -> null
                }
                if (abi != null) {
                    into(abi) {
                        from(archives.zipTree(jar))
                        include("*.so")
                    }
                }
            }
        }
    }
}

val copyAndroidNatives = tasks.register<SyncAndroidNativesTask>("copyAndroidNatives") {
    nativeJars.from(natives)
    outputDir.set(layout.buildDirectory.dir("generated/jniLibs"))
}

// Local / CI policy gate: Google Play requires targetSdk >= 36 for phone/tablet releases.
val minPlayTargetSdk = 36
androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addGeneratedSourceDirectory(
            copyAndroidNatives,
            SyncAndroidNativesTask::outputDir,
        )
    }
    onVariants(selector().withBuildType("release")) { variant ->
        val target = variant.targetSdk.apiLevel
        check(target >= minPlayTargetSdk) {
            "targetSdk $target < $minPlayTargetSdk required by Google Play"
        }
    }
}

play {
    useApplicationDefaultCredentials.set(true)
    track.set("internal")
    releaseStatus.set(ReleaseStatus.COMPLETED)
    defaultToAppBundles.set(true)
}

dependencies {
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("com.badlogicgames.gdx:gdx:$gdxVersion")
    implementation("com.badlogicgames.gdx:gdx-backend-android:$gdxVersion")
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-arm64-v8a")
    natives("com.badlogicgames.gdx:gdx-platform:$gdxVersion:natives-x86_64")

    testImplementation("junit:junit:4.13.2")
}
