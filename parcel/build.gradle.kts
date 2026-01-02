plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.dokka)
    `maven-publish`
    signing
}

group = property("GROUP").toString()
version = property("VERSION_NAME").toString()

kotlin {
    explicitApi()
    applyDefaultHierarchyTemplate()

    androidTarget {
        publishLibraryVariants("release")
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Parcel"
            isStatic = true
        }
    }

    js(IR) {
        browser {
            commonWebpackConfig {
                cssSupport { enabled.set(true) }
            }
        }
        binaries.executable()
    }

    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(compose.runtime)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }

        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.lifecycle.runtime)
            implementation(libs.androidx.documentfile)
            implementation(compose.ui)
        }
    }
}

android {
    namespace = "in.sitharaj.parcel"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// ==================== Publishing Configuration ====================

val dokkaHtmlTask = tasks.named("dokkaHtml")

publishing {
    publications.withType<MavenPublication> {
        val javadocJar = tasks.register("${name}JavadocJar", Jar::class) {
            archiveClassifier.set("javadoc")
            archiveAppendix.set(this@withType.name)
            from(dokkaHtmlTask)
        }
        artifact(javadocJar)
        
        pom {
            name.set("Parcel")
            description.set("Kotlin Multiplatform File Picker & Share Library")
            url.set("https://github.com/sitharaj88/parcel-kmp")
            
            licenses {
                license {
                    name.set("Apache License, Version 2.0")
                    url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                }
            }
            
            developers {
                developer {
                    id.set("sitharaj88")
                    name.set("Sitharaj Seenivasan")
                    email.set("sitharaj88@gmail.com")
                }
            }
            
            scm {
                url.set("https://github.com/sitharaj88/parcel-kmp")
                connection.set("scm:git:git://github.com/sitharaj88/parcel-kmp.git")
                developerConnection.set("scm:git:ssh://github.com:sitharaj88/parcel-kmp.git")
            }
        }
    }
    
    repositories {
        maven {
            name = "LocalStaging"
            url = uri(layout.buildDirectory.dir("staging-deploy"))
        }
    }
}

signing {
    sign(publishing.publications)
}

tasks.register<Zip>("zipBundle") {
    dependsOn("publishAllPublicationsToLocalStagingRepository")
    from(layout.buildDirectory.dir("staging-deploy"))
    archiveFileName.set("parcel-bundle.zip")
    destinationDirectory.set(layout.buildDirectory.dir("bundle"))
}
