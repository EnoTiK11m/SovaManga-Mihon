import io.github.keiyoushi.gradle.api.ContentWarning

plugins {
    alias(kei.plugins.extension)
}

keiyoushi {
    name = "SovaManga"
    theme = "madara"
    versionCode = 0
    contentWarning = ContentWarning.MIXED

    source {
        lang = "ru"
        baseUrl = "https://sovamanga.com"
    }
}
