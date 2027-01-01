plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.raptor.player"
    // API 36: exigencia da Amazon para atualizacoes na loja (Fire OS 16).
    compileSdk = 36

    defaultConfig {
        applicationId = "com.raptor.player"
        minSdk = 23
        targetSdk = 35
        versionCode = 32
        versionName = "1.4.5"

        vectorDrawables { useSupportLibrary = true }

        // O app ÃƒÂ© em portuguÃƒÂªs: descarta as traduÃƒÂ§ÃƒÂµes das bibliotecas (dezenas
        // de idiomas) que sÃƒÂ³ ocupavam espaÃƒÂ§o no APK.
        resourceConfigurations += listOf("pt", "pt-rBR", "en")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // CÃ³pias do mesmo app, com fontes separadas:
    //  - mobile: celular / TV Box (minSdk 23) â€” src/mobile + src/shared
    //  - firetv: Fire TV / Fire Stick antigos (Fire OS 5 = API 22) â€” src/firetv + src/shared
    //  - store: ediÃ§Ã£o de loja (somente ativaÃ§Ã£o e vÃ­deos de exemplo)
    flavorDimensions += "store"

    productFlavors {
        create("mobile") {
            dimension = "store"
            // Mesmo ID de sempre: atualiza o app jÃƒÂ¡ instalado.
            buildConfigField("boolean", "IS_STORE", "false")
        }
        create("firetv") {
            dimension = "store"
            applicationId = "com.raptor.player.firetv"
            minSdk = 21
            versionNameSuffix = "-firetv"
            buildConfigField("boolean", "IS_STORE", "false")
        }
        // Sony Bravia (Android TV / Google TV): mesma interface de TV do Fire TV,
        // com pacote proprio para poder ser instalado sem conflitar com o app
        // de celular (com.raptor.player) ou com o do Fire TV.
        create("sony") {
            dimension = "store"
            applicationId = "com.raptor.player.sony"
            minSdk = 21
            versionNameSuffix = "-sony"
            buildConfigField("boolean", "IS_STORE", "false")
        }
        create("store") {
            dimension = "store"
            applicationId = "com.raptor.player.store"
            minSdk = 21
            // A Amazon exige targetSdk 36 (Fire OS 16) para novas atualizacoes.
            targetSdk = 36
            versionCode = 28
            versionName = "1.3.6"
            versionNameSuffix = "-store"
            buildConfigField("boolean", "IS_STORE", "true")
        }
    }

    sourceSets {
        // Codigo comum das versoes completas fica em src/shared.
        // PlayerScreen/ChannelsScreen sao separados: src/mobile (Android) e
        // src/firetv (Fire OS). Assim uma correcao no Android nao recompila
        // nem altera o comportamento do Fire TV. O flavor store nao usa nada
        // disso, para que nenhuma string de configuracao entre no APK de loja.
        getByName("main") {
            java.setSrcDirs(listOf("src/common/java"))
        }
        getByName("mobile") {
            java.setSrcDirs(listOf("src/mobile/java", "src/shared/java"))
        }
        getByName("firetv") {
            java.setSrcDirs(listOf("src/firetv/java", "src/shared/java"))
        }
        // A TV Sony usa exatamente a mesma interface do Fire TV (foco/D-pad,
        // botao "Tela", zoom), sem duplicar codigo.
        getByName("sony") {
            java.setSrcDirs(listOf("src/firetv/java", "src/shared/java"))
        }
        // Store (Fire OS / Amazon): app completo com ativacao por QR/site e
        // carregamento da lista (Xtream/M3U, http e https), mesmo pacote store.
        getByName("store") {
            java.setSrcDirs(listOf("src/firetv/java", "src/shared/java"))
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
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/DEPENDENCIES",
            "/META-INF/LICENSE*",
            "/META-INF/NOTICE*"
        )
    }

    // O build de release nao para por aviso de lint.
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    add("mobileImplementation", "androidx.media3:media3-exoplayer:1.3.1")
    add("firetvImplementation", "androidx.media3:media3-exoplayer:1.3.1")
    add("sonyImplementation", "androidx.media3:media3-exoplayer:1.3.1")
    add("storeImplementation", "androidx.media3:media3-exoplayer:1.3.1")
    add("mobileImplementation", "androidx.media3:media3-ui:1.3.1")
    add("firetvImplementation", "androidx.media3:media3-ui:1.3.1")
    add("sonyImplementation", "androidx.media3:media3-ui:1.3.1")
    add("storeImplementation", "androidx.media3:media3-ui:1.3.1")

    // HLS fica sÃƒÂ³ nas versÃƒÂµes completas. A ediÃƒÂ§ÃƒÂ£o de loja toca apenas os
    // vÃƒÂ­deos MP4 de demonstraÃƒÂ§ÃƒÂ£o e nÃƒÂ£o precisa do analisador #EXTM3U.
    add("mobileImplementation", "androidx.media3:media3-exoplayer-hls:1.3.1")
    add("firetvImplementation", "androidx.media3:media3-exoplayer-hls:1.3.1")
    add("sonyImplementation", "androidx.media3:media3-exoplayer-hls:1.3.1")
    add("storeImplementation", "androidx.media3:media3-exoplayer-hls:1.3.1")

    // Com os fontes completos fora do dex da loja, estas bibliotecas tambÃƒÂ©m
    // ficam sÃƒÂ³ nas versÃƒÂµes completas.
    add("mobileImplementation", "com.squareup.okhttp3:okhttp:4.12.0")
    add("firetvImplementation", "com.squareup.okhttp3:okhttp:4.12.0")
    add("sonyImplementation", "com.squareup.okhttp3:okhttp:4.12.0")
    add("storeImplementation", "com.squareup.okhttp3:okhttp:4.12.0")
    add("mobileImplementation", "io.coil-kt:coil-compose:2.6.0")
    add("firetvImplementation", "io.coil-kt:coil-compose:2.6.0")
    add("sonyImplementation", "io.coil-kt:coil-compose:2.6.0")
    add("storeImplementation", "io.coil-kt:coil-compose:2.6.0")
    implementation("com.google.zxing:core:3.5.3")

    debugImplementation("androidx.compose.ui:ui-tooling")
}


