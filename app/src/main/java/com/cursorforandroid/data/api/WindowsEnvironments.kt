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
 * The Cloud Agents API's saved environments (`/v1/environments`): what a Windows chat is started in. Grok Build has
 * no per-chat operating system switch: the environment's platform decides it (`"platform": "windows"` in its
 * `environment.json`; the desktop shows it as `LogicalEnvironment.guest_os`, `CLOUD_AGENT_GUEST_OS_WINDOWS`, and
 * starts the chat with that environment's id).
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
 * The Windows environment a chat on [repoUrl] — or, for null, a chat with no repository — starts in, by its name
 * (`env.name` on Create An Agent). One the account already has is used: a personal or team environment of exactly
 * that repository (none, for a chat without one) whose saved `environment.json` says `"platform": "windows"`. With
 * none, a personal one is created the way the Windows Cloud Agents page has it done in code: `environmentJson`
 * `{"platform":"windows"}`, named after the repository. A name the account already uses for a Linux environment
 * moves the new one to the next free "(2)", "(3)". Answers are kept for the process, so a second Windows chat on
 * the same repository asks nothing.
 */
class WindowsEnvironments(private val api: suspend () -> EnvironmentsApi) {
    private val known = HashMap<String, String>()
    private val lock = Mutex()

    suspend fun nameFor(repoUrl: String?): String {
        val key = repoKey(repoUrl)
        return lock.withLock {
            known[key] ?: resolve(repoUrl, key).also { known[key] = it }
        }
    }

    /** Forget what was found, so the next chat looks again (the user may have deleted or changed the environment). */
    suspend fun forget() = lock.withLock { known.clear() }

    private suspend fun resolve(repoUrl: String?, key: String): String {
        val api = api()
        existing(api, key)?.let { return it }
        val base = baseName(repoUrl)
        for (attempt in 1..MAX_NAME_TRIES) {
            val name = if (attempt == 1) base else "$base ($attempt)"
            val body = CreateEnvironmentDto(
                owner = "personal",
                name = name,
                repos = listOfNotNull(repoUrl?.let { EnvironmentRepoDto(url = canonical(it)) }),
                environmentJson = WINDOWS_JSON,
            )
            try {
                return api.create(body).name.ifBlank { name }
            } catch (t: Throwable) {
                if (t.toCursorError()?.code != NAME_CONFLICT) throw t
                // The name is taken: when it is this repository's Windows environment, it is the answer.
                named(api, name)?.takeIf { it.matches(key) && isWindows(api, it) }?.let { return it.name }
            }
        }
        error("Could not name a Windows environment for ${repoUrl ?: "a chat without a repository"}.")
    }

    private suspend fun existing(api: EnvironmentsApi, key: String): String? {
        var cursor: String? = null
        var checked = 0
        for (page in 0 until MAX_PAGES) {
            val listed = api.list(repo = key.takeIf { it.isNotEmpty() }, cursor = cursor)
            for (environment in listed.items) {
                if (!environment.matches(key) || environment.name.isBlank()) continue
                if (checked++ >= MAX_CHECKS) return null
                if (isWindows(api, environment)) return environment.name
            }
            cursor = listed.nextCursor?.takeIf { it.isNotBlank() } ?: return null
        }
        return null
    }

    private suspend fun named(api: EnvironmentsApi, name: String): EnvironmentDto? =
        api.list(query = name).items.firstOrNull { it.name == name }

    /** Its saved configuration says Windows. One that reads a committed file is not opened here, and is passed over. */
    private suspend fun isWindows(api: EnvironmentsApi, environment: EnvironmentDto): Boolean {
        val json = environment.environmentJson ?: runCatching { api.get(environment.id).environmentJson }.getOrNull()
        return platformOf(json) == CloudPlatform.Windows
    }

    private fun EnvironmentDto.matches(key: String): Boolean {
        val repos = repos.map { repoKey(it.url) }.filter { it.isNotEmpty() }.distinct()
        return if (key.isEmpty()) repos.isEmpty() else repos == listOf(key)
    }

    companion object {
        const val WINDOWS_JSON = """{"platform":"windows"}"""
        const val NAME_CONFLICT = "environment_name_conflict"
        private const val MAX_PAGES = 5
        /** Environments opened to read their platform before one is created instead. */
        private const val MAX_CHECKS = 20
        private const val MAX_NAME_TRIES = 5

        /** `host/owner/name`, lowercased, as the list's `repo` filter takes it; empty for no repository. */
        fun repoKey(url: String?): String = url?.let(ConnectProjectCreationApi::snapshotName).orEmpty()

        private fun canonical(url: String): String = ConnectProjectCreationApi.canonicalUrl(url).ifEmpty { url }

        /** "acme/web (Windows)", or "Windows" for chats with no repository. */
        fun baseName(repoUrl: String?): String {
            val path = repoKey(repoUrl).substringAfter('/', "")
            return if (path.isEmpty()) "Windows" else "$path (Windows)"
        }

        /** The platform an `environment.json` names: Linux (Ubuntu) unless it says `"windows"`. */
        fun platformOf(environmentJson: String?): CloudPlatform {
            val parsed = environmentJson?.let { runCatching { CursorJson.parseToJsonElement(it) }.getOrNull() }
            val root = parsed as? JsonObject
            val platform = (root?.get("platform") as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase()
            return CloudPlatform.of(platform)
        }
    }
}
