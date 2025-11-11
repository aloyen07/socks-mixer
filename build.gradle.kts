plugins {
    id("java")
}

group = "ru.aloyenz.socksmixer"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
    //maven { url = uri("https://jitpack.io") }
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    compileOnly("org.jetbrains:annotations:26.0.2-1")
    implementation("com.google.code.gson:gson:2.13.2")
    implementation("com.github.mike10004:fengyouchao-sockslib:1.0.6") // Sorry for use beta, but author is not supports it anymore

    implementation("org.slf4j:slf4j-api:2.0.17")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.20")
}

tasks.test {
    useJUnitPlatform()
}