plugins {
    java
}

import java.net.URI

group = "dev.voltage"
version = "1.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
}

// Everything the client links against is in libs/ - copied straight out of the
// installed game, so the project builds fully offline.
dependencies {
    compileOnly(files("libs/IAS-9.0.7-26.2-fabric.jar"))
    compileOnly(files("libs/ViaFabricPlus-4.6.1.jar"))
    compileOnly(files("libs/voltage-bundled-libs.jar"))
    compileOnly(files("libs/jlayer-1.0.1.jar"))
    compileOnly(files("libs/jcodec-0.2.5.jar"))

    compileOnly(files("libs/javacv-1.5.11.jar"))

    compileOnly(files("libs/javacpp-1.5.11.jar"))

    compileOnly(files("libs/ffmpeg-7.1-1.5.11.jar"))
    compileOnly(files("libs/asm-9.10.1.jar"))
    compileOnly(files("libs/asm-analysis-9.10.1.jar"))
    compileOnly(files("libs/asm-commons-9.10.1.jar"))
    compileOnly(files("libs/asm-tree-9.10.1.jar"))
    compileOnly(files("libs/asm-util-9.10.1.jar"))
    compileOnly(files("libs/authlib-9.0.75.jar"))
    compileOnly(files("libs/azure-json-1.4.0.jar"))
    compileOnly(files("libs/blocklist-1.0.10.jar"))
    compileOnly(files("libs/brigadier-1.3.10.jar"))
    compileOnly(files("libs/commons-codec-1.22.0.jar"))
    compileOnly(files("libs/commons-compress-1.28.0.jar"))
    compileOnly(files("libs/commons-io-2.20.0.jar"))
    compileOnly(files("libs/commons-lang3-3.20.0.jar"))
    compileOnly(files("libs/datafixerupper-10.0.21.jar"))
    compileOnly(files("libs/fabric-api-0.156.0+26.2.jar"))
    compileOnly(files("libs/fabric-api-0.159.0+26.2.jar"))
    compileOnly(files("libs/fabric-api-base-2.0.4+ece063239e.jar"))
    compileOnly(files("libs/fabric-api-lookup-api-v1-2.0.17+11e1c9a39e.jar"))
    compileOnly(files("libs/fabric-api-lookup-api-v1-2.0.18+11e1c9a39e.jar"))
    compileOnly(files("libs/fabric-biome-api-v1-18.0.6+c7bd5b8e9e.jar"))
    compileOnly(files("libs/fabric-block-api-v1-3.0.3+ec56b6019e.jar"))
    compileOnly(files("libs/fabric-block-getter-api-v2-2.0.7+ec56b6019e.jar"))
    compileOnly(files("libs/fabric-command-api-v2-3.1.0+00cb03469e.jar"))
    compileOnly(files("libs/fabric-content-registries-v0-11.3.0+d0a699d09e.jar"))
    compileOnly(files("libs/fabric-content-registries-v0-11.3.2+37b1aa249e.jar"))
    compileOnly(files("libs/fabric-convention-tags-v2-4.7.0+1f023a9e9e.jar"))
    compileOnly(files("libs/fabric-convention-tags-v2-4.7.1+1f023a9e9e.jar"))
    compileOnly(files("libs/fabric-crash-report-info-v1-1.0.5+086d547a9e.jar"))
    compileOnly(files("libs/fabric-creative-tab-api-v1-5.0.14+d871b99e9e.jar"))
    compileOnly(files("libs/fabric-data-attachment-api-v1-2.2.18+515ac5339e.jar"))
    compileOnly(files("libs/fabric-data-generation-api-v1-25.5.0+aed122aa9e.jar"))
    compileOnly(files("libs/fabric-data-generation-api-v1-25.5.1+aed122aa9e.jar"))
    compileOnly(files("libs/fabric-debug-api-v1-1.0.2+c792624d9e.jar"))
    compileOnly(files("libs/fabric-dimensions-v1-5.1.11+515ac5339e.jar"))
    compileOnly(files("libs/fabric-dimensions-v1-5.1.12+515ac5339e.jar"))
    compileOnly(files("libs/fabric-entity-events-v1-5.0.5+06488ac19e.jar"))
    compileOnly(files("libs/fabric-events-interaction-v0-5.2.7+515ac5339e.jar"))
    compileOnly(files("libs/fabric-game-rule-api-v1-4.0.8+46a6d00c9e.jar"))
    compileOnly(files("libs/fabric-item-api-v1-14.4.0+49a69a7b9e.jar"))
    compileOnly(files("libs/fabric-item-api-v1-14.5.0+c68f6cbe9e.jar"))
    compileOnly(files("libs/fabric-key-mapping-api-v1-2.0.5+e2bdee789e.jar"))
    compileOnly(files("libs/fabric-lifecycle-events-v1-4.1.3+4575b05f9e.jar"))
    compileOnly(files("libs/fabric-lifecycle-events-v1-4.1.4+29b6eb019e.jar"))
    compileOnly(files("libs/fabric-loader-0.19.3.jar"))
    compileOnly(files("libs/fabric-loot-api-v3-3.0.17+06488ac19e.jar"))
    compileOnly(files("libs/fabric-menu-api-v1-2.0.16+086d547a9e.jar"))
    compileOnly(files("libs/fabric-message-api-v1-7.0.7+086d547a9e.jar"))
    compileOnly(files("libs/fabric-message-api-v1-7.0.8+bb2ed3f79e.jar"))
    compileOnly(files("libs/fabric-model-loading-api-v1-8.0.16+c80601bb9e.jar"))
    compileOnly(files("libs/fabric-model-loading-api-v1-8.0.17+c80601bb9e.jar"))
    compileOnly(files("libs/fabric-networking-api-v1-6.3.3+72073ef09e.jar"))
    compileOnly(files("libs/fabric-object-builder-api-v1-24.1.0+6fcd5f039e.jar"))
    compileOnly(files("libs/fabric-particles-v1-5.0.18+d1756aa99e.jar"))
    compileOnly(files("libs/fabric-permission-api-v1-1.0.4+536fad2f9e.jar"))
    compileOnly(files("libs/fabric-permission-api-v1-1.0.5+e442d8d09e.jar"))
    compileOnly(files("libs/fabric-recipe-api-v1-9.0.20+11e1c9a39e.jar"))
    compileOnly(files("libs/fabric-recipe-api-v1-9.0.21+11e1c9a39e.jar"))
    compileOnly(files("libs/fabric-registry-sync-v0-7.1.0+c7bd5b8e9e.jar"))
    compileOnly(files("libs/fabric-renderer-api-v1-14.1.3+2b0d8a229e.jar"))
    compileOnly(files("libs/fabric-renderer-api-v1-14.1.4+2b0d8a229e.jar"))
    compileOnly(files("libs/fabric-renderer-indigo-9.1.3+2b0d8a229e.jar"))
    compileOnly(files("libs/fabric-renderer-indigo-9.1.4+2b0d8a229e.jar"))
    compileOnly(files("libs/fabric-rendering-fluids-v1-6.0.4+06488ac19e.jar"))
    compileOnly(files("libs/fabric-rendering-v1-25.3.2+515ac5339e.jar"))
    compileOnly(files("libs/fabric-rendering-v1-25.3.3+515ac5339e.jar"))
    compileOnly(files("libs/fabric-resource-conditions-api-v1-6.1.0+10e9a28b9e.jar"))
    compileOnly(files("libs/fabric-resource-loader-v0-3.3.20+4fc5413f9e.jar"))
    compileOnly(files("libs/fabric-resource-loader-v1-2.0.13+9edec1269e.jar"))
    compileOnly(files("libs/fabric-screen-api-v1-5.1.0+48e3c0b09e.jar"))
    compileOnly(files("libs/fabric-screen-api-v1-5.2.1+5087f8249e.jar"))
    compileOnly(files("libs/fabric-serialization-api-v1-2.0.4+11a26f319e.jar"))
    compileOnly(files("libs/fabric-sound-api-v1-2.0.5+11a26f319e.jar"))
    compileOnly(files("libs/fabric-tag-api-v1-2.1.4+515ac5339e.jar"))
    compileOnly(files("libs/fabric-transfer-api-v1-8.0.12+11dbb7d79e.jar"))
    compileOnly(files("libs/fabric-transfer-api-v1-8.0.13+11dbb7d79e.jar"))
    compileOnly(files("libs/fabric-transitive-access-wideners-v1-8.1.4+67c847259e.jar"))
    compileOnly(files("libs/failureaccess-1.0.3.jar"))
    compileOnly(files("libs/fastutil-8.5.18.jar"))
    compileOnly(files("libs/gson-2.14.0.jar"))
    compileOnly(files("libs/guava-33.6.0-jre.jar"))
    compileOnly(files("libs/icu4j-78.3.jar"))
    compileOnly(files("libs/jna-5.17.0.jar"))
    compileOnly(files("libs/jna-platform-5.17.0.jar"))
    compileOnly(files("libs/joml-1.10.8.jar"))
    compileOnly(files("libs/jopt-simple-5.0.4.jar"))
    compileOnly(files("libs/jorbis-0.0.17.jar"))
    compileOnly(files("libs/jspecify-1.0.0.jar"))
    compileOnly(files("libs/jtracy-1.0.37.jar"))
    compileOnly(files("libs/log4j-api-2.26.0.jar"))
    compileOnly(files("libs/log4j-core-2.26.0.jar"))
    compileOnly(files("libs/log4j-slf4j2-impl-2.26.0.jar"))
    compileOnly(files("libs/logging-1.7.12.jar"))
    compileOnly(files("libs/luria-java-lang-stubs.jar"))
    compileOnly(files("libs/lwjgl-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-freetype-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-glfw-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-jemalloc-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-openal-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-opengl-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-shaderc-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-spvc-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-stb-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-tinyfd-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-vma-3.4.1.jar"))
    compileOnly(files("libs/lwjgl-vulkan-3.4.1.jar"))
    compileOnly(files("libs/lz4-java-1.10.1.jar"))
    compileOnly(files("libs/minecraft-26.2-repaired.jar"))
    compileOnly(files("libs/oshi-core-6.9.0.jar"))
    compileOnly(files("libs/msal4j-1.24.1.jar"))
    compileOnly(files("libs/jtracy-1.0.37-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-glfw-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-jemalloc-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-openal-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-opengl-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-freetype-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-stb-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-tinyfd-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-shaderc-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-spvc-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/lwjgl-vma-3.4.1-natives-windows.jar"))
    compileOnly(files("libs/mixinextras-fabric-0.5.4.jar"))
    compileOnly(files("libs/modmenu-20.0.1.jar"))
    compileOnly(files("libs/netty-buffer-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-codec-base-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-codec-compression-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-codec-http-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-common-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-handler-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-resolver-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-transport-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-transport-classes-epoll-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-transport-classes-kqueue-4.2.15.Final.jar"))
    compileOnly(files("libs/netty-transport-native-unix-common-4.2.15.Final.jar"))
    compileOnly(files("libs/patchy-2.2.10.jar"))
    compileOnly(files("libs/slf4j-api-2.0.17.jar"))
    compileOnly(files("libs/sodium-extra-fabric-0.9.4+mc26.2.jar"))
    compileOnly(files("libs/sodium-fabric-0.9.2+mc26.2.jar"))
    compileOnly(files("libs/sponge-mixin-0.17.3+mixin.0.8.7.jar"))
    compileOnly(files("libs/text2speech-1.19.12.jar"))
}

// Чистая сборка: остатков протектора (Luria/retrans) в сурсах больше нет,
// поэтому костыль с --patch-module java.base удалён. Нужен JDK 25 (toolbox
// Gradle скачает автоматически через Toolchain).
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-nowarn")
}

sourceSets {
    main {
        java.srcDir("src/main/java")
    }
}

val mcVersion = "26.2"
val assetIndexId = "32"
val assetIndexUrl = "https://piston-meta.mojang.com/v1/packages/9a622c23d8ff76c4c44787c2e171c56feed1f786/32.json"
val runDir = layout.projectDirectory.dir("run").asFile
val assetsDir = runDir.resolve("assets")

// Качает индекс и объекты ассетов Mojang в run/assets (пропускает существующие).
// Нужно один раз для runClient; для игры через лаунчер не нужно (там свои ассеты).
tasks.register("downloadAssets") {
    group = "minecraft"
    description = "Скачивает ассеты Minecraft $mcVersion в run/assets"
    doLast {
        fun download(url: String, file: java.io.File) {
            file.parentFile.mkdirs()
            URI(url).toURL().openStream().use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
        }
        assetsDir.resolve("indexes").mkdirs()
        assetsDir.resolve("objects").mkdirs()
        val indexFile = assetsDir.resolve("indexes/$assetIndexId.json")
        if (!indexFile.exists()) {
            logger.lifecycle("Качаю индекс ассетов...")
            download(assetIndexUrl, indexFile)
        }
        @Suppress("unchecked")
        val root = groovy.json.JsonSlurper().parse(indexFile) as Map<String, Any>
        @Suppress("unchecked")
        val objects = root["objects"] as Map<String, Map<String, Any>>
        var done = 0
        var skipped = 0
        for ((_, meta) in objects) {
            val hash = meta["hash"] as String
            val size = (meta["size"] as Number).toLong()
            val dest = assetsDir.resolve("objects/${hash.substring(0, 2)}/$hash")
            if (dest.exists() && dest.length() == size) {
                skipped++
                continue
            }
            download("https://resources.download.minecraft.net/${hash.substring(0, 2)}/$hash", dest)
            done++
            if (done % 200 == 0) logger.lifecycle("Ассеты: скачано $done, пропущено $skipped...")
        }
        logger.lifecycle("Ассеты готовы: скачано $done, уже было $skipped.")
    }
}

// Раскладывает моды в run/mods: наш clientJar (с вшитыми IAS/ViaFabricPlus/
// fabric-api/modmenu) + sodium + mixinextras. Knot сам подхватывает mods
// из папки, с classpath он моды не видит.
tasks.register<Copy>("copyMods") {
    group = "minecraft"
    description = "Раскладывает моды в run/mods"
    dependsOn("clientJar")
    from(tasks.named<Jar>("clientJar"))
    from(
        files(
            "libs/sodium-fabric-0.9.2+mc26.2.jar",
            "libs/sodium-extra-fabric-0.9.4+mc26.2.jar",
            "libs/mixinextras-fabric-0.5.4.jar"
        )
    )
    into(runDir.resolve("mods"))
}
// Запуск клиента офлайн: все зависимости берутся из libs/, классы и ресурсы — из сурсов.
// ./gradlew runClient  (первый запуск докачает ассеты и JDK 25)
tasks.register<JavaExec>("runClient") {
    group = "minecraft"
    description = "Запуск клиента из сурсов (офлайн-зависимости из libs/)"
    dependsOn("classes", "downloadAssets", "copyMods")
    classpath = files(sourceSets.main.get().output, fileTree("libs") { include("*.jar") })
    mainClass.set("net.fabricmc.loader.impl.launch.knot.KnotClient")
    workingDir = runDir
    doFirst { runDir.mkdirs() }
    jvmArgs("-Xmx3G", "-Dfile.encoding=UTF-8")
    jvmArgs("-Xlog:class+load=info:file=" + runDir.resolve("classload.log").absolutePath)
    args(
        "--username", "Developer",
        "--version", mcVersion,
        "--gameDir", runDir.absolutePath,
        "--assetsDir", assetsDir.absolutePath,
        "--assetIndex", assetIndexId,
        "--uuid", "00000000-0000-0000-0000-000000000000",
        "--accessToken", "0",
        "--userType", "mojang",
        "--versionType", "Fabric"
    )
}

// Сборка джарки мода для лаунчера (PrismLauncher и т.п.):
// Fabric Loader 0.19.3 + Minecraft 26.2 + Java 25.
// Зависимости из fabric.mod.json#jars вшиваются внутрь (Jar-in-Jar),
// а рантайм-библиотеки (onnxruntime c нативниками win/linux, jsvg,
// mediatransport4j) распаковываются в корень джарки из bundled-libs.
// ./gradlew clientJar -> build/libs/voltage-client-*.jar положить в папку mods.
tasks.register<Jar>("clientJar") {
    group = "build"
    description = "Собирает jar мода для установки в лаунчер"
    archiveBaseName.set("voltage-client")
    archiveVersion.set("1.0")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(sourceSets.main.get().output)
    from(zipTree("libs/voltage-bundled-libs.jar")) {
        exclude("ai/onnxruntime/**")
    }
    from(zipTree("libs/jlayer-1.0.1.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(zipTree("libs/jcodec-0.2.5.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(zipTree("libs/javacv-1.5.11.jar")) {
        exclude("META-INF/MANIFEST.MF")
        exclude("module-info.class")
        exclude("META-INF/versions/**/module-info.class")
    }
    from(zipTree("libs/javacpp-1.5.11.jar")) {
        exclude("META-INF/MANIFEST.MF")
        exclude("module-info.class")
        exclude("META-INF/versions/**/module-info.class")
    }
    from(zipTree("libs/javacpp-1.5.11-linux-x86_64.jar")) {
        exclude("META-INF/MANIFEST.MF")
        exclude("module-info.class")
        exclude("META-INF/versions/**/module-info.class")
    }
    from(zipTree("libs/javacpp-1.5.11-windows-x86_64.jar")) {
        exclude("META-INF/MANIFEST.MF")
        exclude("module-info.class")
        exclude("META-INF/versions/**/module-info.class")
    }
    from(zipTree("libs/ffmpeg-7.1-1.5.11.jar")) {
        exclude("META-INF/MANIFEST.MF")
        exclude("module-info.class")
        exclude("META-INF/versions/**/module-info.class")
    }
    from(zipTree("libs/ffmpeg-7.1-1.5.11-linux-x86_64.jar")) {
        exclude("META-INF/MANIFEST.MF")
        exclude("module-info.class")
        exclude("META-INF/versions/**/module-info.class")
    }
    from(zipTree("libs/ffmpeg-7.1-1.5.11-windows-x86_64.jar")) {
        exclude("META-INF/MANIFEST.MF")
        exclude("module-info.class")
        exclude("META-INF/versions/**/module-info.class")
    }
    from(zipTree("libs/javacv-1.5.11.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(zipTree("libs/javacpp-1.5.11.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(zipTree("libs/javacpp-1.5.11-linux-x86_64.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(zipTree("libs/javacpp-1.5.11-windows-x86_64.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(zipTree("libs/ffmpeg-7.1-1.5.11.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(zipTree("libs/ffmpeg-7.1-1.5.11-linux-x86_64.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(zipTree("libs/ffmpeg-7.1-1.5.11-windows-x86_64.jar")) {
        exclude("META-INF/MANIFEST.MF")
    }
    from(
        files(
            "libs/IAS-9.0.7-26.2-fabric.jar",
            "libs/ViaFabricPlus-4.6.1.jar",
            "libs/fabric-api-0.156.0+26.2.jar",
            "libs/modmenu-20.0.1.jar"
        )
    ) {
        into("META-INF/jars")
    }
}
