plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":domain"))
}

application {
    mainClass.set("com.kartik.cashback.cli.MainKt")
    applicationName = "cashback-cli"
}
