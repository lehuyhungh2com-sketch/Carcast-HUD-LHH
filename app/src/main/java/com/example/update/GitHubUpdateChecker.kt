package com.example.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val normalizedVersion: String,
    val buildNumber: Int?,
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
    data class NoReleaseYet(
        val currentVersion: String,
        val detailMessage: String
    ) : UpdateCheckState()
    data class Error(val message: String) : UpdateCheckState()
}

/**
 * Checks the user's public GitHub repository Releases API for newer CarCast HUD builds.
 * Falls back from /releases/latest to /releases?per_page=5 and inspects Actions status
 * when no release exists yet so the user always gets clear, actionable feedback.
 * Uses zero-permission browser/system download handoff (Intent.ACTION_VIEW) for safety and compliance.
 */
object GitHubUpdateChecker {

    const val REPO_OWNER = "lehuyhungh2com-sketch"
    const val REPO_NAME = "Carcast-HUD-LHH"
    const val RELEASES_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
    const val ACTIONS_PAGE_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/actions"

    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val RELEASES_LIST_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=5"
    private const val ACTIONS_RUNS_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/actions/runs?per_page=1"
    private val BUILD_NUMBER_REGEX = Regex("""Build\s+(\d+)""", RegexOption.IGNORE_CASE)

    suspend fun checkLatestRelease(
        currentVersionName: String,
        currentVersionCode: Int
    ): UpdateCheckState = withContext(Dispatchers.IO) {
        try {
            val latestResponse = fetchGitHubJson(LATEST_RELEASE_API, currentVersionName)
            val releaseJson: JSONObject? = when {
                latestResponse.code in 200..299 && latestResponse.body != null -> {
                    JSONObject(latestResponse.body)
                }
                latestResponse.code == HttpURLConnection.HTTP_NOT_FOUND -> {
                    fetchFirstPublishedRelease(currentVersionName)
                }
                else -> {
                    return@withContext UpdateCheckState.Error(
                        "Không thể kiểm tra GitHub (HTTP ${latestResponse.code}). Vui lòng thử lại sau."
                    )
                }
            }

            if (releaseJson == null) {
                val diagnostic = inspectLatestWorkflowStatus(currentVersionName)
                return@withContext UpdateCheckState.NoReleaseYet(
                    currentVersion = currentVersionName,
                    detailMessage = diagnostic
                )
            }

            val info = parseReleaseObject(releaseJson)
            val versionCmp = compareSemanticVersions(
                info.normalizedVersion,
                normalizeVersion(currentVersionName)
            )
            val hasNewerBuildSameVersion = versionCmp == 0 &&
                info.buildNumber != null &&
                info.buildNumber > currentVersionCode

            if (versionCmp > 0 || hasNewerBuildSameVersion) {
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
            UpdateCheckState.Error("Lỗi kết nối GitHub: ${t.localizedMessage ?: "Kiểm tra lại mạng 4G/Wi-Fi"}")
        }
    }

    private fun fetchFirstPublishedRelease(currentVersionName: String): JSONObject? {
        val listResponse = fetchGitHubJson(RELEASES_LIST_API, currentVersionName)
        if (listResponse.code !in 200..299 || listResponse.body.isNullOrBlank()) return null
        val array = JSONArray(listResponse.body)
        var fallbackCandidate: JSONObject? = null
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optBoolean("draft", false)) continue
            if (fallbackCandidate == null) fallbackCandidate = item
            val assets = item.optJSONArray("assets")
            if (assets != null) {
                for (j in 0 until assets.length()) {
                    val assetName = assets.optJSONObject(j)?.optString("name", "").orEmpty()
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        return item
                    }
                }
            }
        }
        return fallbackCandidate
    }

    private fun inspectLatestWorkflowStatus(currentVersionName: String): String {
        val runsResp = runCatching { fetchGitHubJson(ACTIONS_RUNS_API, currentVersionName) }.getOrNull()
        if (runsResp != null && runsResp.code in 200..299 && !runsResp.body.isNullOrBlank()) {
            val runs = runCatching { JSONObject(runsResp.body).optJSONArray("workflow_runs") }.getOrNull()
            val latestRun = runs?.optJSONObject(0)
            if (latestRun != null) {
                val status = latestRun.optString("status", "")
                val conclusion = latestRun.optString("conclusion", "")
                return when {
                    status == "in_progress" || status == "queued" ->
                        "GitHub Actions đang tự đóng gói file APK mới (thường mất 2–3 phút). Hãy bấm kiểm tra lại sau giây lát."
                    conclusion == "failure" ->
                        "Chưa có bản Release trên GitHub vì tiến trình đóng gói tự động gần nhất bị lỗi. Hãy đẩy bản cập nhật mới lên nhánh main để build lại."
                    else ->
                        "Chưa có bản Release nào trên GitHub. Hãy đẩy code mới lên nhánh main để GitHub tự tạo bản phát hành."
                }
            }
        }
        return "Chưa có bản Release nào trên GitHub. Hãy đẩy code mới lên nhánh main để GitHub Actions tạo file APK."
    }

    private fun parseReleaseObject(json: JSONObject): GitHubReleaseInfo {
        val tagName = json.optString("tag_name", "").trim()
        val normalizedLatest = normalizeVersion(tagName)
        val releaseTitle = json.optString("name", tagName).ifBlank { tagName }
        val releaseNotes = json.optString("body", "").trim()
        val htmlUrl = sanitizeGitHubUrl(json.optString("html_url", RELEASES_PAGE_URL)) ?: RELEASES_PAGE_URL
        val publishedAt = json.optString("published_at", "")
        val buildNumber = BUILD_NUMBER_REGEX.find("$releaseTitle $releaseNotes")
            ?.groupValues?.getOrNull(1)?.toIntOrNull()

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

        return GitHubReleaseInfo(
            tagName = tagName.ifBlank { "v$normalizedLatest" },
            normalizedVersion = normalizedLatest,
            buildNumber = buildNumber,
            releaseTitle = releaseTitle,
            releaseNotes = releaseNotes,
            apkDownloadUrl = apkUrl,
            releasePageUrl = htmlUrl,
            publishedAt = publishedAt
        )
    }

    private data class HttpResponse(val code: Int, val body: String?)

    private fun fetchGitHubJson(endpoint: String, currentVersionName: String): HttpResponse {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "CarCastHUD-Android/$currentVersionName")
            }
            val code = connection.responseCode
            val body = if (code in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
            HttpResponse(code, body)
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
