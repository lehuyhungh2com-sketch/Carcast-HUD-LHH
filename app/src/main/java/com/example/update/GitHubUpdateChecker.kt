package com.example.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val normalizedVersion: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val releasePageUrl: String,
    val publishedAt: String
) {
    val bestUpdateUrl: String
        get() = apkDownloadUrl ?: releasePageUrl
}

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckState()
    data class UpdateAvailable(
        val currentVersion: String,
        val release: GitHubReleaseInfo
    ) : UpdateCheckState()
    data class NoReleaseYet(val currentVersion: String) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

/**
 * Checks the user's public GitHub repository Releases API for newer CarCast HUD builds.
 * Uses zero-permission browser/system download handoff (Intent.ACTION_VIEW) for safety and compliance.
 */
object GitHubUpdateChecker {

    const val REPO_OWNER = "lehuyhungh2com-sketch"
    const val REPO_NAME = "Carcast-HUD-LHH"
    const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    suspend fun checkLatestRelease(currentVersionName: String): UpdateCheckState = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "CarCastHUD-Android/$currentVersionName")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckState.NoReleaseYet(currentVersionName)
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckState.Error("Không thể kiểm tra GitHub (HTTP $code).")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            val normalizedLatest = normalizeVersion(tagName)
            val releaseTitle = json.optString("name", tagName).ifBlank { tagName }
            val releaseNotes = json.optString("body", "").trim()
            val htmlUrl = sanitizeGitHubUrl(json.optString("html_url", RELEASES_PAGE_URL)) ?: RELEASES_PAGE_URL
            val publishedAt = json.optString("published_at", "")

            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = sanitizeGitHubUrl(url)
                        if (apkUrl != null) break
                    }
                }
            }

            val info = GitHubReleaseInfo(
                tagName = tagName.ifBlank { "v$normalizedLatest" },
                normalizedVersion = normalizedLatest,
                releaseTitle = releaseTitle,
                releaseNotes = releaseNotes,
                apkDownloadUrl = apkUrl,
                releasePageUrl = htmlUrl,
                publishedAt = publishedAt
            )

            if (compareSemanticVersions(normalizedLatest, normalizeVersion(currentVersionName)) > 0) {
                UpdateCheckState.UpdateAvailable(
                    currentVersion = currentVersionName,
                    release = info
                )
            } else {
                UpdateCheckState.UpToDate(
                    currentVersion = currentVersionName,
                    latestTag = info.tagName
                )
            }
        } catch (t: Throwable) {
            UpdateCheckState.Error("Lỗi kết nối GitHub: ${t.localizedMessage ?: "Kiểm tra lại mạng"}")
        } finally {
            connection?.disconnect()
        }
    }

    fun normalizeVersion(raw: String): String {
        val stripped = raw.trim().removePrefix("v").removePrefix("V")
        return stripped.substringBefore('-').substringBefore('+').trim()
    }

    fun compareSemanticVersions(a: String, b: String): Int {
        val partsA = a.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = b.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun sanitizeGitHubUrl(url: String?): String? {
        val trimmed = url?.trim() ?: return null
        return if (
            trimmed.startsWith("https://github.com/") ||
            trimmed.startsWith("https://objects.githubusercontent.com/") ||
            trimmed.startsWith("https://release-assets.githubusercontent.com/")
        ) {
            trimmed
        } else {
            null
        }
    }
}
