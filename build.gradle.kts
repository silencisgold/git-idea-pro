plugins { java }
group = "icu.silencis"
version = "1.0.0"
// Offline build against a locally installed IDE; no IntelliJ SDK download required.
val ideHome = providers.gradleProperty("ideHome").orElse("D:/IntelliJ IDEA 2024.1.3")
dependencies { compileOnly(fileTree("${ideHome.get()}/lib") { include("*.jar") }) }
java { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.release.set(17) }
tasks.register<Zip>("buildPlugin") {
 dependsOn(tasks.jar)
 archiveFileName.set("git-graphical-tools-${project.version}.zip")
 destinationDirectory.set(layout.buildDirectory.dir("distributions"))
 into("git-graphical-tools/lib") { from(tasks.jar) }
}
