// ---------------------------------------------------------------------------------------------
// FSPlayer 播放内核组件：只有原生库 libfsplayer.so（Java 绑定 com.debugly.fsplayer 随 app 编译），
// 不随 app 安装，按 ABI 各打一个 APK 发布到 GitHub Releases 的 components 标签。
//
// 原生库直接用 mytv-android/mytv-lib 发布的 fsplayer-libs 包：构建时下载 tar.bz2、按下面的
// SHA-256 校验后取出 .so 打进组件 APK。app 侧按组件清单的 SHA-256 校验下载到的 APK。
// ---------------------------------------------------------------------------------------------
import java.io.BufferedInputStream
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.HexFormat
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.apache.commons:commons-compress:1.28.0") }
}

plugins {
    // AGP 已由根工程的 com.android.application 放到构建类路径上，这里不能再写版本号
    id("com.android.application")
}

@Suppress("UNCHECKED_CAST")
val component = (rootProject.extra["runtimeComponents"] as Map<String, Map<String, String>>).getValue("fsplayer")
@Suppress("UNCHECKED_CAST")
val componentAbis = rootProject.extra["componentAbis"] as Map<String, String>

val fsplayerVersion = component.getValue("compat")
// tar.bz2 的 SHA-256（mytv-lib 的 SHA256SUMS.txt）
val fsplayerArchives = mapOf(
    "armeabi-v7a" to "daf5a5e86659e1e988309623a95a76ca4eaed9492c3074b57fd3864f5e0726af",
    "arm64-v8a" to "c0f50e3e079242a449f8240af9fcfa2c72af4745f9afec72c6c98692af597eb5",
    "x86" to "aa3727532a9511d18c7245589d47f1f21941df495fde8a51d6b12fce192115b1",
    "x86_64" to "07df5de18e95ccab3be328188452804cb289b229485def3483c54e1d4b331e20",
)
// 解出来的 libfsplayer.so 的 SHA-256
val fsplayerLibs = mapOf(
    "armeabi-v7a" to "25958b0be86328ba2654a0e696b9bf12f818a9be917da39858edcf4a04551cb2",
    "arm64-v8a" to "5e69644f2bf2a0b13ff294dcfe6f1283810add73560399d00a3571566aaf8a8c",
    "x86" to "9af72b97936d803f8f78e4ecb468b9b5f4962cf2b88e32a48baf578bbdb4a05a",
    "x86_64" to "6023a5e88da0611daa91c4acf233b38ba469e9d9fc34fe3b4e5affce11806828",
)
val fsplayerJniLibs = layout.buildDirectory.dir("fsplayer-jniLibs")

fun sha256(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
    }
    return HexFormat.of().formatHex(md.digest())
}

val fetchFsPlayerLibs = tasks.register("fetchFsPlayerLibs") {
    description = "下载 mytv-lib 的 fsplayer-libs 包，校验 SHA-256 后取出 libfsplayer.so"
    val outDir = fsplayerJniLibs.get().asFile
    outputs.dir(outDir)
    doLast {
        fsplayerArchives.forEach { (abi, expectedSha) ->
            val out = File(outDir, "$abi/libfsplayer.so")
            val expectedLibSha = fsplayerLibs.getValue(abi)
            if (out.isFile && sha256(out) == expectedLibSha) return@forEach
            val name = "fsplayer-libs-$fsplayerVersion-$abi.tar.bz2"
            val url = "https://github.com/mytv-android/mytv-lib/releases/download/fsplayer-libs-v$fsplayerVersion/$name"
            val archive = File(temporaryDir, name)
            logger.lifecycle("下载 $url")
            URI(url).toURL().openStream().use { input -> archive.outputStream().use { input.copyTo(it) } }
            check(sha256(archive) == expectedSha) { "$name 的 SHA-256 与预期不一致" }
            out.parentFile.mkdirs()
            TarArchiveInputStream(BZip2CompressorInputStream(BufferedInputStream(archive.inputStream()))).use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    if (entry.isDirectory || !entry.name.endsWith("libfsplayer.so")) continue
                    out.outputStream().use { tar.copyTo(it) }
                    break
                }
            }
            check(out.isFile && sha256(out) == expectedLibSha) { "$name 里没有完整的 libfsplayer.so" }
            archive.delete()
        }
    }
}

android {
    namespace = "com.github.mytv.box.component.fsplayer"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    buildToolsVersion = libs.versions.buildTools.get()

    defaultConfig {
        applicationId = "com.github.mytv.box.component.fsplayer"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = component.getValue("revision").toInt()
        versionName = "${component.getValue("compat")}-r${component.getValue("revision")}"
    }

    // 生成目录在 build/ 下；AGP 的 SourceSet API 不接受 Provider，这里用静态目录，任务依赖在下面单独接
    sourceSets.getByName("main").jniLibs.srcDir(fsplayerJniLibs.get().asFile)

    flavorDimensions += "abi"
    productFlavors {
        componentAbis.forEach { (flavor, abi) ->
            create(flavor) {
                dimension = "abi"
                ndk { abiFilters += abi }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // app 只校验清单里的 SHA-256、不看签名，组件统一用 debug 签名（不需要正式签名的 secrets）
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // 原生库压缩存放（下载小一半），app 下载后自己解压
    packaging { jniLibs.useLegacyPackaging = true }
    buildFeatures { buildConfig = false }
    lint { checkReleaseBuilds = false }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

tasks.matching { it.name.contains("JniLibFolders") }.configureEach { dependsOn(fetchFsPlayerLibs) }

androidComponents {
    onVariants { variant ->
        val abi = componentAbis.getValue(variant.flavorName!!)
        variant.outputs.forEach { output ->
            output.outputFileName.set("fsplayer-${component.getValue("compat")}-r${component.getValue("revision")}-$abi.apk")
        }
    }
}
