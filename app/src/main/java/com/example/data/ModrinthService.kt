package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class ModrinthProject(
    val id: String,
    val slug: String,
    val title: String,
    val description: String,
    val author: String,
    val downloads: Long,
    val projectType: String,
    val categories: List<String>,
    val latestVersion: String,
    val pageUrl: String
)

class ModrinthService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun searchProjects(
        query: String,
        projectType: String = "plugin",
        limit: Int = 20,
        loaderFilter: String? = null
    ): Result<List<ModrinthProject>> = withContext(Dispatchers.IO) {
        try {
            val safeType = if (projectType == "mod") "mod" else "plugin"
            val encodedQuery = URLEncoder.encode(query.trim().take(80), "UTF-8")
            val normalizedLoader = loaderFilter?.trim()?.lowercase()
                ?.takeIf { it in setOf("paper", "purpur", "spigot", "velocity", "fabric", "forge", "neoforge") }
            val facetsJson = when {
                normalizedLoader != null ->
                    """[["project_type:$safeType"],["categories:$normalizedLoader"]]"""
                safeType == "plugin" ->
                    """[["project_type:plugin"],["categories:paper","categories:purpur","categories:spigot","categories:velocity"]]"""
                else ->
                    """[["project_type:mod"],["categories:fabric","categories:forge","categories:neoforge"]]"""
            }
            val encodedFacets = URLEncoder.encode(facetsJson, "UTF-8")
            val safeLimit = limit.coerceIn(5, 30)
            val url = "https://api.modrinth.com/v2/search?query=$encodedQuery&facets=$encodedFacets&limit=$safeLimit"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "RMA-Network-App/1.0 (https://discord.gg/pucc3pZV9)")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        Exception("تعذر الاتصال بمتجر Modrinth (HTTP ${response.code}).")
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext Result.success(emptyList())
                }
                val json = JSONObject(body)
                val hits = json.optJSONArray("hits") ?: JSONArray()
                val items = buildList {
                    for (i in 0 until hits.length()) {
                        val obj = hits.optJSONObject(i) ?: continue
                        val slug = obj.optString("slug").ifBlank { continue }
                        val type = obj.optString("project_type", safeType)
                        val catsArray = obj.optJSONArray("categories") ?: JSONArray()
                        val cats = buildList {
                            for (c in 0 until catsArray.length().coerceAtMost(4)) {
                                val cat = catsArray.optString(c)
                                if (cat.isNotBlank()) add(cat)
                            }
                        }
                        val versionsArray = obj.optJSONArray("versions") ?: JSONArray()
                        val latestVer = if (versionsArray.length() > 0) {
                            versionsArray.optString(versionsArray.length() - 1)
                        } else {
                            ""
                        }
                        add(
                            ModrinthProject(
                                id = obj.optString("project_id", slug),
                                slug = slug,
                                title = obj.optString("title", slug),
                                description = obj.optString("description", "").take(180),
                                author = obj.optString("author", "Community"),
                                downloads = obj.optLong("downloads", 0L),
                                projectType = type,
                                categories = cats,
                                latestVersion = latestVer,
                                pageUrl = "https://modrinth.com/$type/$slug"
                            )
                        )
                    }
                }
                Result.success(items)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
