plugins {
    id("adapter-config")
    id("com.applovin.mobile.publish")
}

val libraryVersionName by extra("1.12.1.0")
val minAppLovinSdkVersion by extra("13.0.1")

android.defaultConfig.minSdk = 21

repositories {
    maven { url = uri("https://releases.adjoe.io/maven") }
}