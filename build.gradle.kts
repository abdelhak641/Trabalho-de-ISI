plugins {
    kotlin("jvm") version "2.0.0"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.postgresql:postgresql:42.7.3")
}
kotlin {
    sourceSets {
        main {
            kotlin.srcDirs("src")
        }
    }
}