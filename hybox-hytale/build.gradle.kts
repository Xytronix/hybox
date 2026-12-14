import java.net.URI
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.tasks.Jar
import org.gradle.kotlin.dsl.the
import org.gradle.language.jvm.tasks.ProcessResources
import org.gradle.api.tasks.testing.Test

plugins {
    java
    `maven-publish`
    id("sh.harold.hytale.run")
}

// Builds against the newest Hytale Server on the selected maven.hytale.com channel unless an exact version is given.
val hytaleVersionOverride = listOf("hytaleVersion", "hytaleServerVersion")
    .mapNotNull { property -> providers.gradleProperty(property).orNull?.trim()?.takeIf(String::isNotEmpty) }
    .distinct()
    .also { require(it.size <= 1) { "-PhytaleVersion and -PhytaleServerVersion disagree: $it" } }
    .singleOrNull()
val hytaleChannel = providers.gradleProperty("hytaleChannel").orNull?.trim()
    ?: if (hytaleVersionOverride?.contains("-pre") == true) "pre-release" else "release"
require(hytaleChannel == "release" || hytaleChannel == "pre-release") {
    "hytaleChannel must be release or pre-release, not '$hytaleChannel'"
}
val offline = gradle.startParameter.isOffline
val resolvedHytaleVersion by lazy {
    val version = hytaleVersionOverride ?: run {
        check(!offline) { "Offline builds need -PhytaleVersion=<version>" }
        val url = URI("https://maven.hytale.com/$hytaleChannel/com/hypixel/hytale/Server/maven-metadata.xml")
        val xml = url.toURL().openConnection().apply {
            connectTimeout = 10_000
            readTimeout = 20_000
        }.getInputStream().bufferedReader().use { it.readText() }
        val latest = Regex("<latest>\\s*([^<\\s]+)\\s*</latest>").findAll(xml).map { it.groupValues[1] }.toList()
        val listed = Regex("<version>\\s*([^<\\s]+)\\s*</version>").findAll(xml).map { it.groupValues[1] }.toSet()
        require(latest.size == 1 && latest[0] in listed) { "$url has no single <latest> among its <versions>" }
        latest[0]
    }
    require(version.matches(Regex("[0-9][0-9A-Za-z.+_-]*"))) { "Invalid Hytale $hytaleChannel version '$version'" }
    logger.lifecycle("Hytale $hytaleChannel: $version")
    version
}
val hytaleVersion = providers.provider { resolvedHytaleVersion }
val hytaleServer = hytaleVersion.map { "com.hypixel.hytale:Server:$it" }

// Pre-release builds get their own output so they never replace the release JAR.
if (hytaleChannel == "pre-release") {
    layout.buildDirectory.set(layout.projectDirectory.dir("build/pre-release"))
}

repositories {
    mavenCentral()
    maven("https://maven.hytale.com/release")
    maven("https://maven.hytale.com/pre-release")
    maven("https://repo.extendedclip.com/releases") {
        content { includeGroup("at.helpch") }
    }
}

dependencies {
    addProvider("compileOnly", hytaleServer)
    implementation(project(":hybox-core"))
    compileOnly("at.helpch:placeholderapi-hytale:1.0.8") {
        isTransitive = false
    }
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    addProvider("testImplementation", hytaleServer)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.named<ProcessResources>("processResources") {
    inputs.property("pluginVersion", rootProject.version.toString())
    filesMatching("manifest.json") {
        expand(mapOf("version" to rootProject.version.toString()))
    }
}

tasks.named<Test>("test") {
    inputs.property("hytaleVersion", hytaleVersion)
    jvmArgs("-Djava.util.logging.manager=com.hypixel.hytale.logger.backend.HytaleLogManager")
    systemProperty("hybox.hytaleServerVersion", hytaleVersion.get())
}

tasks.named<Jar>("jar") {
    archiveBaseName.set("Hybox")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(project(":hybox-core").the<JavaPluginExtension>().sourceSets.getByName("main").output)
    manifest {
        attributes((if (hytaleChannel == "release") "Hytale-Release" else "Hytale-Pre-Release") to hytaleVersion)
    }
}

val sourcesJar = tasks.register<Jar>("sourcesJar") {
    archiveBaseName.set("Hybox")
    archiveClassifier.set("sources")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(sourceSets.main.get().allSource)
    from(project(":hybox-core").the<JavaPluginExtension>().sourceSets.getByName("main").allSource)
}

publishing {
    publications {
        create<MavenPublication>("hybox") {
            artifactId = "hybox"
            artifact(tasks.named("jar"))
            artifact(sourcesJar)
            pom {
                name.set("Hybox")
                description.set("Hybox plugin JAR with the HyboxApi for Hytale plugins")
                url.set("https://github.com/Xytronix/hybox")
                licenses {
                    license {
                        name.set("MIT")
                        url.set("https://github.com/Xytronix/hybox/blob/main/LICENSE")
                    }
                }
            }
        }
    }
}
