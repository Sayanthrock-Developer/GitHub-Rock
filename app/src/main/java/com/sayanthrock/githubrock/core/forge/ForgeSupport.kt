package com.sayanthrock.githubrock.core.forge

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Codeberg / Forgejo / Gitea support.
 *
 * Codeberg runs Forgejo, and Forgejo/Gitea expose a compatible REST API under
 * `https://{host}/api/v1`. This client maps forge responses onto the app's
 * existing repository/release models so details, install (APK download),
 * update checks and search reuse the same UI as GitHub sources.
 */
object ForgeHosts {
    /** Well-known public Forgejo/Gitea instances that work without setup. */
    val known: Set<String> = setOf("codeberg.org", "gitea.com", "gitea.io", "forgejo.org")

    /** Normalises user input such as `https://git.example.com/` to `git.example.com`. */
    fun normalizeHost(raw: String?): String? {
        val value = raw?.trim()?.lowercase()?.removeSuffix("/") ?: return null
        if (value.isBlank()) return null
        val host = runCatching {
            val uri = URI(if ("://" in value) value else "https://$value")
            if (uri.userInfo != null) return null
            // Default HTTPS port is not part of host identity, so a credential
            // saved for git.example.com also matches https://git.example.com:443.
            val port = if (uri.port > 0 && uri.port != 443) ":${uri.port}" else ""
            (uri.host ?: return null) + port
        }.getOrNull() ?: return null
        return host.takeIf { it.contains('.') && !it.contains(' ') && !it.contains('/') }
    }

    fun isKnown(host: String): Boolean = host.lowercase() in known

    fun isForgeHost(host: String, selfHostedHosts: Collection<String>): Boolean {
        val normalized = normalizeHost(host) ?: return false
        return isKnown(normalized) || selfHostedHosts.any { normalizeHost(it) == normalized }
    }
}

data class ForgeRepositoryRef(
    val host: String,
    val owner: String,
    val repository: String
) {
    val sourceUrl: String get() = "https://$host/$owner/$repository"
    val apiBase: String get() = "https://$host/api/v1"
    fun releaseUrl(tag: String): String = "$sourceUrl/releases/tag/$tag"
}

object ForgeUrlParser {
    /**
     * Parses a repository URL from a known forge or a user-registered
     * self-hosted host. Returns null for GitHub and unknown hosts so callers
     * can fall back to their existing handling.
     */
    fun parse(raw: String, selfHostedHosts: Collection<String> = emptyList()): ForgeRepositoryRef? {
        val value = raw.trim()
        if (value.isBlank()) return null
        val uri = runCatching { URI(if ("://" in value) value else "https://$value") }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = ForgeHosts.normalizeHost(
            (uri.host ?: return null) + if (uri.port > 0) ":${uri.port}" else ""
        ) ?: return null
        if (host == "github.com" || !ForgeHosts.isForgeHost(host, selfHostedHosts)) return null
        val parts = uri.path.trim('/').split('/').filter(String::isNotBlank)
        if (parts.size < 2) return null
        val owner = parts[0]
        val repository = parts[1].removeSuffix(".git")
        if (!owner.matches(Regex("[A-Za-z0-9_.-]{1,64}")) ||
            !repository.matches(Regex("[A-Za-z0-9_.-]{1,100}"))
        ) return null
        return ForgeRepositoryRef(host, owner, repository)
    }
}

/** Minimal Forgejo/Gitea REST client using only platform APIs. */
class ForgeHttpException(val httpCode:Int,val host:String):
    IllegalStateException("Forge request failed (HTTP $httpCode) for $host")
data class ForgeBranch(val name:String,val sha:String="")
data class ForgeRepositoryDetails(
    val repository:GitHubRepositoryModel,val description:String?,val licenseName:String?,
    val licenseSpdxId:String?,val readmeMarkdown:String?,val branches:List<ForgeBranch>,
    val releases:List<Release>)
/**
 * [credentials] supplies per-host PATs. A token is attached only when the
 * request host exactly matches the credential host (see ForgeAuth); GitHub
 * tokens are never read here.
 */
class ForgeApiClient(private val credentials:ForgeCredentialStore?=null) {
    /** Verify a candidate PAT against GET /api/v1/user without persisting it. Returns login. */
    suspend fun testAuth(host:String,token:String):Result<String> = runCatching {
        val n=ForgeHosts.normalizeHost(host) ?: error("Invalid host")
        require(!ForgeAuth.isGitHubHost(n)){"Not a forge host"}
        getJson("https://$n/api/v1/user",candidateHost=n,candidateToken=token).optString("login")
            .ifBlank{error("Forge did not return a login")}
    }
    suspend fun testStoredAuth(host:String):ForgeAuthStatus {
        val n=ForgeHosts.normalizeHost(host) ?: return ForgeAuthStatus.UNKNOWN_ERROR
        return try{ val login=getJson("https://$n/api/v1/user").optString("login")
            credentials?.updateStatus(n,ForgeAuthStatus.VALID,login.ifBlank{null}); ForgeAuthStatus.VALID
        }catch(e:ForgeHttpException){ val s=ForgeAuth.classify(e.httpCode); credentials?.updateStatus(n,s); s }
        catch(e:kotlinx.coroutines.CancellationException){ throw e }
        catch(e:Exception){ ForgeAuthStatus.UNKNOWN_ERROR } // network/DNS: keep stored status, never crash the caller
    }
    suspend fun repositoryDetails(ref:ForgeRepositoryRef):ForgeRepositoryDetails {
        val json=getJson("${ref.apiBase}/repos/${ref.owner}/${ref.repository}")
        val repo=parseRepository(json,ref.host)
        val license=json.optJSONObject("license")
        val readme=runCatching{ getText("${ref.apiBase}/repos/${ref.owner}/${ref.repository}/raw/README.md") }.getOrNull()
            ?: runCatching{ val c=getJson("${ref.apiBase}/repos/${ref.owner}/${ref.repository}/contents/README.md")
                val b64=c.optString("content").replace("\n","")
                if(b64.isBlank())null else String(java.util.Base64.getDecoder().decode(b64),Charsets.UTF_8) }.getOrNull()
        val branches=runCatching{ val a=getJsonArray("${ref.apiBase}/repos/${ref.owner}/${ref.repository}/branches?limit=100")
            buildList{for(i in 0 until a.length())a.optJSONObject(i)?.let{add(ForgeBranch(it.optString("name"),it.optJSONObject("commit")?.optString("id").orEmpty()))}} }.getOrDefault(emptyList())
        return ForgeRepositoryDetails(repo,repo.description,license?.optString("name")?.ifBlank{null},
            license?.optString("spdx_id")?.ifBlank{null},readme,branches,
            runCatching{releases(ref)}.getOrDefault(emptyList()))
    }

    suspend fun repository(ref: ForgeRepositoryRef): GitHubRepositoryModel =
        parseRepository(getJson("${ref.apiBase}/repos/${ref.owner}/${ref.repository}"), ref.host)

    suspend fun releases(ref: ForgeRepositoryRef, limit: Int = 30): List<Release> {
        val array = getJsonArray("${ref.apiBase}/repos/${ref.owner}/${ref.repository}/releases?limit=$limit")
        return buildList {
            for (index in 0 until array.length()) {
                array.optJSONObject(index)?.let { add(parseRelease(it)) }
            }
        }
    }

    /** Latest stable (non-draft, non-prerelease) release, or null when none exists. */
    suspend fun latestStableRelease(ref: ForgeRepositoryRef): Release? =
        releases(ref).firstOrNull { !it.draft && !it.prerelease }

    suspend fun search(host: String, query: String, limit: Int = 20): List<GitHubRepositoryModel> {
        val normalized = ForgeHosts.normalizeHost(host) ?: return emptyList()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val root = getJson("https://$normalized/api/v1/repos/search?q=$encoded&limit=$limit")
        val data = root.optJSONArray("data") ?: JSONArray()
        return buildList {
            for (index in 0 until data.length()) {
                data.optJSONObject(index)?.let { add(parseRepository(it, normalized)) }
            }
        }
    }

    private fun parseRepository(json: JSONObject, host: String): GitHubRepositoryModel {
        val ownerJson = json.optJSONObject("owner")
        val owner = ownerJson?.optString("login").orEmpty()
        val name = json.optString("name")
        val topics = json.optJSONArray("topics")?.let { array ->
            buildList { for (i in 0 until array.length()) array.optString(i).takeIf(String::isNotBlank)?.let(::add) }
        }.orEmpty()
        return GitHubRepositoryModel(
            id = json.optLong("id"),
            name = name,
            fullName = json.optString("full_name").ifBlank { "$owner/$name" },
            owner = Owner(owner, ownerJson?.optString("avatar_url").orEmpty()),
            description = json.optString("description").takeIf(String::isNotBlank),
            private = json.optBoolean("private"),
            fork = json.optBoolean("fork"),
            htmlUrl = json.optString("html_url").ifBlank { "https://$host/$owner/$name" },
            cloneUrl = json.optString("clone_url"),
            defaultBranch = json.optString("default_branch").ifBlank { "main" },
            language = json.optString("language").takeIf(String::isNotBlank),
            stars = json.optInt("stars_count"),
            forks = json.optInt("forks_count"),
            openIssues = json.optInt("open_issues_count"),
            updatedAt = json.optString("updated_at"),
            topics = topics
        )
    }

    private fun parseRelease(json: JSONObject): Release {
        val assets = json.optJSONArray("assets")?.let { array ->
            buildList {
                for (i in 0 until array.length()) {
                    val asset = array.optJSONObject(i) ?: continue
                    val download = asset.optString("browser_download_url")
                    add(
                        ReleaseAsset(
                            id = asset.optLong("id"),
                            name = asset.optString("name"),
                            size = asset.optLong("size"),
                            downloadUrl = download,
                            browserDownloadUrl = download.takeIf(String::isNotBlank)
                        )
                    )
                }
            }
        }.orEmpty()
        return Release(
            id = json.optLong("id"),
            tagName = json.optString("tag_name"),
            name = json.optString("name").takeIf(String::isNotBlank),
            body = json.optString("body").takeIf(String::isNotBlank),
            draft = json.optBoolean("draft"),
            prerelease = json.optBoolean("prerelease"),
            publishedAt = json.optString("published_at").takeIf(String::isNotBlank),
            assets = assets
        )
    }

    private suspend fun getJsonArray(url:String):JSONArray=JSONArray(getText(url))
    private suspend fun getText(url:String,candidateHost:String?=null,candidateToken:String?=null,redirectsLeft:Int=5,credentialsAllowed:Boolean=true):String=withContext(Dispatchers.IO){
        val uri=URI(url); require(uri.scheme.equals("https",true)){"Forge requests must use HTTPS"}
        val reqHost=(uri.host?:"")+(if(uri.port>0&&uri.port!=443)":${uri.port}" else "")
        val connection=(uri.toURL().openConnection() as HttpURLConnection).apply{
            requestMethod="GET"; connectTimeout=15_000; readTimeout=20_000
            setRequestProperty("Accept","application/json"); setRequestProperty("User-Agent","GitHub-Rock")
            // Candidate (unsaved) token wins; else exact-host stored token. Never GitHub token.
            val header=if(!credentialsAllowed)null
                else if(candidateToken!=null&&candidateHost!=null)
                    ForgeAuth.authorizationHeader(candidateHost,candidateToken,url)
                else credentials?.tokenForHost(reqHost)?.let{ForgeAuth.authorizationHeader(reqHost,it,url)}
            header?.let{setRequestProperty("Authorization",it)}
            instanceFollowRedirects=false // never forward Authorization across hosts via redirect
        }
        try{
            val code=connection.responseCode
            if(code in 300..399){ // follow manually; credentials only on same-host hops
                val loc=connection.getHeaderField("Location")
                if(loc!=null&&redirectsLeft>0){ val nextUri=uri.resolve(loc); val next=nextUri.toString()
                    require(nextUri.scheme.equals("https",true)){"Forge redirect to non-HTTPS blocked"}
                    val nextHost=(nextUri.host?:"")+(if(nextUri.port>0&&nextUri.port!=443)":${nextUri.port}" else "")
                    val sameHost=ForgeAuth.hostMatches(reqHost,nextHost)
                    // Cross-host: drop ALL credentials (never trigger another
                    // host's stored PAT via a redirect). Same-host: keep them.
                    return@withContext getText(next,candidateHost,candidateToken,redirectsLeft-1,
                        credentialsAllowed=credentialsAllowed&&sameHost) } }
            val stream=if(code in 200..299)connection.inputStream else connection.errorStream
            val body=stream?.bufferedReader()?.use{it.readText()}.orEmpty()
            if(code !in 200..299) throw ForgeHttpException(code,reqHost)
            body
        }finally{connection.disconnect()}
    }
    private suspend fun getJson(url:String,candidateHost:String?=null,candidateToken:String?=null):JSONObject=JSONObject(getText(url,candidateHost,candidateToken))
}
