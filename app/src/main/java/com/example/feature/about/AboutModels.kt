package com.example.feature.about

import android.content.Context
import org.json.JSONArray

data class OpenSourceLicense(
    val name: String,
    val coordinates: String,
    val version: String,
    val license: String,
    val url: String
)

object AboutConstants {
    const val DEVELOPER_NAME = "RANDRIAMALALA Tahirinirina Kevin"
    const val DEVELOPER_LOCATION = "Antananarivo, Madagascar"
    const val PORTFOLIO_URL = "https://tahiry29.is-a.dev"
    const val GITHUB_URL = "https://github.com/tahiry-dev-29"
    const val LINKEDIN_URL = "https://www.linkedin.com/in/tahirinirina-kevin-randriamalala-3739aa258/"
    const val SUPPORT_EMAIL = "tahirydev29@gmail.com"
    const val LICENSES_ASSET = "open_source_licenses.json"
}

object LicenseAssetLoader {
    fun load(context: Context): List<OpenSourceLicense> = runCatching {
        val raw = context.assets.open(AboutConstants.LICENSES_ASSET)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        val array = JSONArray(raw)
        buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                add(
                    OpenSourceLicense(
                        name = obj.optString("name").ifBlank { obj.optString("coordinates") },
                        coordinates = obj.optString("coordinates"),
                        version = obj.optString("version"),
                        license = obj.optString("license"),
                        url = obj.optString("url")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}
