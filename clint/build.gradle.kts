// (v1941) Clint Browser (GPL-3.0 — https://github.com/jhaiian/ClintBrowser) كموديول مكتبة جوه Joyboy.
// الكود والملفات من المشروع الأصلي زي ما هي، والحقوق محفوظة لأصحابها (شوف LICENSE و Attribution.md في الجذر).
// Joyboy بيستضيف واجهته من Activity واحدة، والالتقاط بيروح لمشغّل Joyboy.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"   // (clint) بيتحل من gradlePluginPortal (settings.pluginManagement)
}

android {
    namespace = "com.jhaiian.clint"
    // (v1913) نسخة release بتفشل في checkReleaseAarMetadata: Compose 1.13.1 بيطلب 37.1+
    // وAGP 9 بيفرّق بين 37.0 و37.2 — نفس اللي التطبيق بيعمله بالظبط
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "IS_FOSS", "true")   // (clint) كان flavor في المشروع الأصلي
        consumerProguardFiles("proguard-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    packaging {
        resources {
            excludes += listOf("META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties")
        }
    }

    lint {
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.glance:glance-appwidget:1.2.0")   // (v1941) ويدجتس Clint
    implementation("androidx.sharetarget:sharetarget:1.2.0")
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.browser:browser:1.10.0")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.webkit:webkit:1.17.0")
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.2.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("io.noties.markwon:core:4.6.2")
    implementation("io.noties.markwon:image:4.6.2")
    implementation("com.j256.simplemagic:simplemagic:1.17")
    implementation("com.caverock:androidsvg-aar:1.4")
    implementation("io.github.amrdeveloper:codeview:1.3.9")   // محرر سكربتات المستخدم
    implementation("com.github.skydoves:colorpicker-compose:1.3.0")   // (jitpack — موجود في allprojects)
    implementation("androidx.activity:activity-ktx:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-service:2.11.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.biometric:biometric:1.4.0")
    implementation("org.bouncycastle:bcprov-jdk18on:1.87")
    implementation("androidx.media3:media3-common:1.11.1")
    implementation("androidx.media3:media3-muxer:1.11.1")
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.11.1")
    implementation("androidx.media3:media3-ui:1.11.1")

    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.material3.adaptive:adaptive")
    implementation("androidx.compose.material3.adaptive:adaptive-layout")
    implementation("androidx.compose.material3.adaptive:adaptive-navigation")
    implementation("androidx.activity:activity-compose:1.13.0")
}
