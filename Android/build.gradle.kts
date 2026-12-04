// AGP 9 trae Kotlin integrado. El plugin de Compose fija la versión de Kotlin.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
