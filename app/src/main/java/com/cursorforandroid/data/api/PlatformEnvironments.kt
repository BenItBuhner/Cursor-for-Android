package com.cursorforandroid.data.api

import com.cursorforandroid.domain.CloudPlatform
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * The Cloud Agents API's saved environments (`/v1/environments`): what a Windows or macOS chat is started in. Grok
 * Build has no per-chat operating system switch: the environment's platform decides it (`"platform": "windows"` or
 * `"macos"` in its `environment.json`; the desktop shows it as `LogicalEnvironment.guest_os` and starts the chat with
 * that environment's id. Desktop 3.35 defines a per-start `RunTarget.platform` but never sends it).
 */
interface EnvironmentsApi {
    @GET("v1/environments")
    suspend fun list(
        @Query("repo") repo: String? = null,
        @Query("query") query: String? = null,
        @Query("limit") limit: Int = PAGE,
        @Query("cursor") cursor: String? = null,
    ): ListEnvironmentsDto

    @GET("v1/environments/{id}")
    suspend fun get(@Path("id") id: String): EnvironmentDto

    @POST("v1/environments")
    suspend fun create(@Body body: CreateEnvironmentDto): EnvironmentDto

    companion object {
        const val PAGE = 100
    }
}

@Serializable
data class ListEnvironmentsDto(val items: List<EnvironmentDto> = emptyList(), val nextCursor: String? = null)

/** An environment as the API gives it. [environmentJson] comes only with Get, and not for one that reads a file. */
@Serializable
data class EnvironmentDto(
    val id: String = "",
    val name: String = "",
    val owner: String? = null,
    val repos: List<EnvironmentRepoDto> = emptyList(),
    val environmentJson: String? = null,
    val repoFile: EnvironmentRepoDto? = null,
)

@Serializable
data class EnvironmentRepoDto(val url: String = "", val path: String? = null)

@Serializable
data class CreateEnvironmentDto(
    val owner: String,
    val name: String,
    val repos: List<EnvironmentRepoDto>,
    val environmentJson: String,
)

/**
 * The Windows or macOS environment a chat on [repoUrl] — or, for null, a chat with no repository — starts in, by
 * its name (`env.name` on Create An Agent). One the account already has is used: a personal or team environment of
 * exactly that repository (none, for a chat without one) whose saved `environment.json` names that platform. With
 * none, a personal one is created the way the Windows and macOS Cloud Agents pages have it done in code:
 * `environmentJson` `{"platform":"windows"}` (or `"macos"`), named after the repository. A name the account already
 * uses for another environment moves the new one to the next free "(2)", "(3)". Answers are kept for the process,
 * so a second chat on the same repository and platform asks nothing.
 */
class PlatformEnvironments(private val api: suspend () -> EnvironmentsApi) {
    private val known = HashMap<String, String>()
    private val lock = Mutex()

    suspend fun nameFor(platform: CloudPlatform, repoUrl: String?): String {
        require(platform != CloudPlatform.Linux) { "Linux chats need no environment of their own." }
        val key = repoKey(repoUrl)
        return lock.withLock {
            val cacheKey = "${platform.wire}|$key"
            known[cacheKey] ?: Lookup(platform, key).resolve(repoUrl).also { known[cacheKey] = it }
        }
    }

    /** Forget what was found, so the next chat looks again (the user may have deleted or changed the environment). */
    suspend fun forget() = lock.withLock { known.clear() }

    private inner class Lookup(private val platform: CloudPlatform, private val key: String) {
        suspend fun resolve(repoUrl: String?): String {
            val api = api()
            existing(api)?.let { return it }
            val base = baseName(platform, repoUrl)
            for (attempt in 1..MAX_NAME_TRIES) {
                val name = if (attempt == 1) base else "$base ($attempt)"
                val body = CreateEnvironmentDto(
                    owner = "personal",
                    name = name,
                    repos = listOfNotNull(repoUrl?.let { EnvironmentRepoDto(url = canonical(it)) }),
                    environmentJson = jsonFor(platform),
                )
                try {
                    return api.create(body).name.ifBlank { name }
                } catch (t: Throwable) {
                    if (t.toCursorError()?.code != NAME_CONFLICT) throw t
                    // The name is taken: when it is this repository's environment on this platform, it is the answer.
                    named(api, name)?.takeIf { it.matches(key) && isOnPlatform(api, it) }?.let { return it.name }
                }
            }
            error("Could not name a ${platform.label} environment for ${repoUrl ?: "a chat without a repository"}.")
        }

        private suspend fun existing(api: EnvironmentsApi): String? {
            var cursor: String? = null
            var checked = 0
            for (page in 0 until MAX_PAGES) {
                val listed = api.list(repo = key.takeIf { it.isNotEmpty() }, cursor = cursor)
                for (environment in listed.items) {
                    if (!environment.matches(key) || environment.name.isBlank()) continue
                    if (checked++ >= MAX_CHECKS) return null
                    if (isOnPlatform(api, environment)) return environment.name
                }
                cursor = listed.nextCursor?.takeIf { it.isNotBlank() } ?: return null
            }
            return null
        }

        private suspend fun named(api: EnvironmentsApi, name: String): EnvironmentDto? =
            api.list(query = name).items.firstOrNull { it.name == name }

        /** Its saved configuration names [platform]. One that reads a committed file is not opened here, and is passed over. */
        private suspend fun isOnPlatform(api: EnvironmentsApi, environment: EnvironmentDto): Boolean {
            val json = environment.environmentJson ?: runCatching { api.get(environment.id).environmentJson }.getOrNull()
            return platformOf(json) == platform
        }
    }

    private fun EnvironmentDto.matches(key: String): Boolean {
        val repos = repos.map { repoKey(it.url) }.filter { it.isNotEmpty() }.distinct()
        return if (key.isEmpty()) repos.isEmpty() else repos == listOf(key)
    }

    companion object {
        const val WINDOWS_JSON = """{"platform":"windows"}"""
        const val MACOS_JSON = """{"platform":"macos"}"""
        const val NAME_CONFLICT = "environment_name_conflict"
        private const val MAX_PAGES = 5
        /** Environments opened to read their platform before one is created instead. */
        private const val MAX_CHECKS = 20
        private const val MAX_NAME_TRIES = 5

        /** `host/owner/name`, lowercased, as the list's `repo` filter takes it; empty for no repository. */
        fun repoKey(url: String?): String = url?.let(ConnectProjectCreationApi::snapshotName).orEmpty()

        private fun canonical(url: String): String = ConnectProjectCreationApi.canonicalUrl(url).ifEmpty { url }

        /** The `environment.json` a new environment on [platform] is created with. */
        fun jsonFor(platform: CloudPlatform): String = """{"platform":"${platform.wire}"}"""

        /** "acme/web (Windows)", or "Windows" for chats with no repository; likewise for macOS. */
        fun baseName(platform: CloudPlatform, repoUrl: String?): String {
            val path = repoKey(repoUrl).substringAfter('/', "")
            return if (path.isEmpty()) platform.label else "$path (${platform.label})"
        }

        /** The platform an `environment.json` names: Linux (Ubuntu) unless it says `"windows"` or `"macos"`. */
        fun platformOf(environmentJson: String?): CloudPlatform {
            val parsed = environmentJson?.let { runCatching { CursorJson.parseToJsonElement(it) }.getOrNull() }
            val root = parsed as? JsonObject
            val platform = (root?.get("platform") as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()
            return CloudPlatform.of(platform)
        }
    }
}
