plugins {
	id("com.android.application")
	id("org.jetbrains.kotlin.android")
	id("org.jetbrains.kotlin.kapt")
	id("kotlin-parcelize")
	id("com.google.gms.google-services")
}

android {
	namespace = "com.example.mytv"
	compileSdk = 34

	defaultConfig {
		applicationId = "com.example.mytv"
		minSdk = 21
		targetSdk = 34
		versionCode = 16
		versionName = "1.0.3"
	}

	buildTypes {
		release {
			isMinifyEnabled = false
			proguardFiles(
				getDefaultProguardFile("proguard-android-optimize.txt"),
				"proguard-rules.pro"
			)
		}

		debug {
			isDebuggable = false
		}
	}
	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_17
		targetCompatibility = JavaVersion.VERSION_17
	}
	kotlinOptions {
		jvmTarget = "17"
	}

	buildFeatures {
		buildConfig = true
		viewBinding = true
	}

	kotlin {
        jvmToolchain(17) 
    }
}

dependencies {
	implementation(platform("com.google.firebase:firebase-bom:33.4.0"))
	implementation("com.google.firebase:firebase-database-ktx:21.0.0")

	implementation("androidx.core:core-ktx:1.13.1")
	implementation("androidx.leanback:leanback:1.0.0")

	implementation("com.journeyapps:zxing-android-embedded:4.3.0")

	implementation("androidx.media3:media3-exoplayer:1.3.0")
	implementation("androidx.media3:media3-exoplayer-dash:1.3.0")
	implementation("androidx.media3:media3-ui:1.3.0")

	implementation("androidx.recyclerview:recyclerview:1.3.2")
	implementation("androidx.constraintlayout:constraintlayout:2.1.4")

	// Annotation processor
	implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.6")
	implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.8.6")

	implementation("com.github.bumptech.glide:glide:4.16.0")
    annotationProcessor("com.github.bumptech.glide:compiler:4.12.0")

	implementation("com.squareup.retrofit2:retrofit:2.11.0")
	implementation("com.squareup.retrofit2:converter-gson:2.11.0")
	implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    implementation("androidx.work:work-runtime-ktx:2.8.1")
    implementation("commons-net:commons-net:3.9.0")
}