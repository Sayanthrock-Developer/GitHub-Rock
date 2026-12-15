package com.sayanthrock.githubrock.core.forge

import java.net.URI

/** Pure host-matching / auth classification. No credential is ever logged here. */
object ForgeAuth {
    val githubHosts = setOf("github.com","api.github.com","uploads.github.com","objects.githubusercontent.com","raw.githubusercontent.com","codeload.github.com")
    fun isGitHubHost(host:String?):Boolean {
        val h = ForgeHosts.normalizeHost(host)?.substringBefore(':') ?: return false
        // Same boundary as core.network.isGitHubHost: no forge PAT may ever be
        // stored for, or sent to, any GitHub-owned host.
        return h in githubHosts || h.endsWith(".github.com") || h.endsWith(".githubusercontent.com")
    }
    /** Exact normalized host[:port] equality only. No subdomain/wildcard matching. */
    fun hostMatches(credentialHost:String?, requestHost:String?):Boolean {
        val a=ForgeHosts.normalizeHost(credentialHost) ?: return false
        val b=ForgeHosts.normalizeHost(requestHost) ?: return false
        return a==b && !isGitHubHost(a)
    }
    /** Header value only when [url] is https and its host exactly matches [credentialHost]. */
    fun authorizationHeader(credentialHost:String, token:String?, url:String):String? {
        if(token.isNullOrBlank()) return null
        val uri=runCatching{URI(url)}.getOrNull() ?: return null
        if(!uri.scheme.equals("https",true)) return null
        val reqHost=(uri.host?:return null)+if(uri.port>0)":${uri.port}" else ""
        if(!hostMatches(credentialHost,reqHost)) return null
        // Gitea/Forgejo PAT scheme (also accepted by Codeberg).
        return "token ${token.trim()}"
    }
    fun classify(httpCode:Int):ForgeAuthStatus = when(httpCode){
        in 200..299->ForgeAuthStatus.VALID
        401->ForgeAuthStatus.REVOKED_OR_EXPIRED
        403->ForgeAuthStatus.FORBIDDEN_OR_EXPIRED
        404->ForgeAuthStatus.NOT_FOUND_OR_NO_ACCESS
        else->ForgeAuthStatus.UNKNOWN_ERROR
    }
}
enum class ForgeAuthStatus{VALID,REVOKED_OR_EXPIRED,FORBIDDEN_OR_EXPIRED,NOT_FOUND_OR_NO_ACCESS,UNKNOWN_ERROR,UNTESTED}
data class ForgeConnection(val host:String,val login:String?=null,val status:ForgeAuthStatus=ForgeAuthStatus.UNTESTED,val savedAtEpochMs:Long=0,val lastVerifiedEpochMs:Long?=null)
