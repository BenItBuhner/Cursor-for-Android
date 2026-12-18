package com.cursorforandroid.data.api

import com.cursorforandroid.domain.CloudPlatform
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class WindowsEnvironmentsTest {

    /** The saved environments as the API would list them, and every request the resolver made. */
    private class FakeEnvironments(vararg saved: EnvironmentDto) : EnvironmentsApi {
        val environments = saved.toMutableList()
        val created = mutableListOf<CreateEnvironmentDto>()
        val opened = mutableListOf<String>()
        val listed = mutableListOf<Pair<String?, String?>>()

        override suspend fun list(repo: String?, query: String?, limit: Int, cursor: String?): ListEnvironmentsDto {
            listed += repo to query
            val items = environments.filter { environment ->
                (repo == null || environment.repos.any { WindowsEnvironments.repoKey(it.url) == repo }) &&
                    (query == null || environment.name.contains(query, ignoreCase = true))
            }
            // The list never carries the configuration: it takes a Get.
            return ListEnvironmentsDto(items.map { it.copy(environmentJson = null) })
        }

        override suspend fun get(id: String): EnvironmentDto {
            opened += id
            return environments.first { it.id == id }
        }

        override suspend fun create(body: CreateEnvironmentDto): EnvironmentDto {
            if (environments.any { it.name == body.name }) throw conflict()
            created += body
            val environment = EnvironmentDto(id = "env-${environments.size + 1}", name = body.name, repos = body.repos, environmentJson = body.environmentJson)
            environments += environment
            return environment
        }

        private fun conflict(): HttpException {
            val body = """{"error":{"code":"environment_name_conflict","message":"Name taken"}}"""
            return HttpException(Response.error<Any>(409, body.toResponseBody("application/json".toMediaType())))
        }
    }

    private fun environment(id: String, name: String, vararg repos: String, json: String? = null) =
        EnvironmentDto(id = id, name = name, repos = repos.map { EnvironmentRepoDto(it) }, environmentJson = json)

    @Test
    fun `an existing Windows environment of exactly that repository is used`() = runTest {
        val api = FakeEnvironments(
            environment("linux", "acme/web", "https://github.com/acme/web", json = """{"install":"pnpm i"}"""),
            environment("multi", "Monorepo", "https://github.com/acme/web", "https://github.com/acme/api", json = WindowsEnvironments.WINDOWS_JSON),
            environment("win", "Web on Windows", "https://github.com/Acme/web.git", json = """{"platform": "windows", "install": "pnpm i"}"""),
        )
        val name = WindowsEnvironments { api }.nameFor("https://github.com/acme/web")
        assertThat(name).isEqualTo("Web on Windows")
        assertThat(api.created).isEmpty()
        // The two-repository environment is not this repository's: only the single-repository ones were opened.
        assertThat(api.opened).containsExactly("linux", "win").inOrder()
    }

    @Test
    fun `with none, a personal Windows environment is created for the repository and remembered`() = runTest {
        val api = FakeEnvironments(environment("linux", "acme/web", "https://github.com/acme/web", json = "{}"))
        val windows = WindowsEnvironments { api }
        assertThat(windows.nameFor("https://github.com/acme/web")).isEqualTo("acme/web (Windows)")
        assertThat(api.created.single()).isEqualTo(
            CreateEnvironmentDto(
                owner = "personal",
                name = "acme/web (Windows)",
                repos = listOf(EnvironmentRepoDto("https://github.com/acme/web")),
                environmentJson = """{"platform":"windows"}""",
            ),
        )
        val asked = api.listed.size
        assertThat(windows.nameFor("https://github.com/acme/web")).isEqualTo("acme/web (Windows)")
        assertThat(api.listed.size).isEqualTo(asked)
        assertThat(api.created).hasSize(1)
    }

    @Test
    fun `a name taken by a Linux environment moves the new one along`() = runTest {
        val api = FakeEnvironments(
            environment("other", "acme/web (Windows)", "https://github.com/acme/other", json = "{}"),
        )
        assertThat(WindowsEnvironments { api }.nameFor("https://github.com/acme/web")).isEqualTo("acme/web (Windows) (2)")
    }

    @Test
    fun `a chat with no repository gets a Windows environment with none`() = runTest {
        val api = FakeEnvironments(
            environment("repo", "Windows box", "https://github.com/acme/web", json = WindowsEnvironments.WINDOWS_JSON),
        )
        assertThat(WindowsEnvironments { api }.nameFor(null)).isEqualTo("Windows")
        assertThat(api.created.single().repos).isEmpty()
    }

    @Test
    fun `the platform is read from environment json, Linux unless it says windows`() {
        assertThat(WindowsEnvironments.platformOf("""{"platform":"windows"}""")).isEqualTo(CloudPlatform.Windows)
        assertThat(WindowsEnvironments.platformOf("""{"platform":"ubuntu"}""")).isEqualTo(CloudPlatform.Linux)
        assertThat(WindowsEnvironments.platformOf("{}")).isEqualTo(CloudPlatform.Linux)
        assertThat(WindowsEnvironments.platformOf(null)).isEqualTo(CloudPlatform.Linux)
        assertThat(WindowsEnvironments.platformOf("not json")).isEqualTo(CloudPlatform.Linux)
    }
}
