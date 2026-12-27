import java.util.Properties

// Dons affichés dans la version F-Droid. Laisser vide ce qu'on ne veut pas proposer ;
// si les deux sont vides, la carte « Soutenir le projet » est masquée.
// Lightning : adresse Lightning (nom@domaine) ou LNURL. Monero : adresse XMR (commence par 4 ou 8).
val donLightning = "gamachan@cake.cash"
val donMonero = "87TN8tZR5MiGZeqGVh5uV6hDGetE4PvjXjGnXcZcnRKvEw6dwVohmrsZdUv8tTzom17HJatWXsu9yQZs8eqvq66rBwcBdK4"

// Clé de signature personnelle, lue dans keystore.properties (à la racine du projet, jamais partagé).
val proprietesCle = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "fr.perso.sante"
    compileSdk = 36

    defaultConfig {
        applicationId = "fr.perso.sante"
        // Pixel sous Android 14 ou plus : Health Connect est intégré au système.
        minSdk = 34
        targetSdk = 36
        versionCode = 5
        versionName = "0.9-beta4"
    }

    // Deux versions du même code :
    //  - play   : écran Jour gratuit, Tendances et Croisées avec l'abonnement Google Play ;
    //  - fdroid : tout est débloqué, bouton de don, aucune bibliothèque Google.
    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            dimension = "distribution"
            buildConfigField("String", "DON_LIGHTNING", "\"\"")
            buildConfigField("String", "DON_MONERO", "\"\"")
        }
        create("fdroid") {
            dimension = "distribution"
            buildConfigField("String", "DON_LIGHTNING", "\"$donLightning\"")
            buildConfigField("String", "DON_MONERO", "\"$donMonero\"")
        }
    }

    signingConfigs {
        if (proprietesCle.getProperty("storeFile") != null) {
            create("perso") {
                storeFile = file(proprietesCle.getProperty("storeFile"))
                storePassword = proprietesCle.getProperty("storePassword")
                keyAlias = proprietesCle.getProperty("keyAlias")
                keyPassword = proprietesCle.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // Le bouton ▶ (debug) et la bêta (release) sont signés avec la même clé personnelle :
        // l'une s'installe par-dessus l'autre sans perdre les réglages. Sans keystore.properties, clé de debug.
        val cle = signingConfigs.findByName("perso") ?: signingConfigs.getByName("debug")
        debug {
            signingConfig = cle
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = cle
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Pas de bloc chiffré « dépendances » de Google dans l'APK : demandé par IzzyOnDroid et F-Droid.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.health.connect)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    "playImplementation"(libs.billing)
    // La facturation Google apporte un vieux Fragment (1.1.0) que lint refuse en release : on impose une version récente.
    constraints { "playImplementation"(libs.androidx.fragment) }
    debugImplementation(libs.androidx.compose.ui.tooling)
}
