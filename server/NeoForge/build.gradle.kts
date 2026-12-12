plugins {
    java
    kotlin("jvm")
    id("net.neoforged.gradle.userdev") version "7.0.171"
}

repositories {
    maven("https://maven.neoforged.net/releases")
    maven("https://maven.aliyun.com/repository/public")
    mavenCentral()
}

val minecraftVersion = "1.21.1"
val neoForgeVersion = "21.1.80"

dependencies {
    implementation("net.neoforged:neoforge:$neoForgeVersion")
    implementation(project(":server-AdapterCommon"))
    implementation(kotlin("stdlib"))
}

// 只把 AdapterCommon（连带 common-Bot）及其第三方依赖打进来；NeoForge / Minecraft 由服务端提供。
val bundle: Configuration by configurations.creating
dependencies { bundle(project(":server-AdapterCommon")) }

java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }
kotlin.jvmToolchain(21)

tasks.processResources {
    val v = rootProject.version.toString()
    inputs.property("version", v)
    filteringCharset = "UTF-8"
    filesMatching("META-INF/neoforge.mods.toml") { expand("version" to v) }
}

val fatJar by tasks.registering(Jar::class) {
    archiveFileName.set("KajiuliBot-NeoForge-${project.version}.jar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(sourceSets.main.get().output)
    from(bundle.map { if (it.isDirectory) it else zipTree(it) })
    exclude("net/minecraft/**", "net/neoforged/**", "cpw/mods/**")
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "module-info.class")
}

tasks.build { dependsOn(fatJar) }
