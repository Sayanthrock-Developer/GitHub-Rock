package com.sayanthrock.githubrock.core.forge

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.sayanthrock.githubrock.core.security.KeystoreTokenStore
import com.sayanthrock.githubrock.core.settings.safeGetLong
import com.sayanthrock.githubrock.core.settings.safeGetString
import com.sayanthrock.githubrock.core.settings.safeGetStringSet
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Per-host forge PATs in a SEPARATE Keystore-backed EncryptedSharedPreferences
 * file from GitHub tokens, so a forge credential can never be read through the
 * GitHub TokenStore (and vice versa). Keys are Base64url(normalized host).
 * Tokens are never logged, never returned in [ForgeConnection] metadata.
 */
interface ForgeCredentialStore {
    fun connections():List<ForgeConnection>
    /** Exact-host lookup only; null for GitHub hosts and unknown hosts. */
    fun tokenForHost(host:String):String?
    fun save(host:String,token:String,login:String?=null,status:ForgeAuthStatus=ForgeAuthStatus.UNTESTED)
    fun updateStatus(host:String,status:ForgeAuthStatus,login:String?=null)
    fun remove(host:String):Boolean
}
@Singleton
class KeystoreForgeCredentialStore internal constructor(private val prefs:SharedPreferences):ForgeCredentialStore{
    @Inject constructor(@ApplicationContext context:Context):this(
        KeystoreTokenStore.openEncryptedPrefs(context,"github_rock_forge_credentials")
    )
    private fun key(host:String)=Base64.getUrlEncoder().withoutPadding().encodeToString(host.toByteArray(Charsets.UTF_8))
    private fun hosts():List<String> = prefs.safeGetStringSet(KEY_HOSTS,emptySet()).orEmpty().take(64).sorted()
    override fun connections()=hosts().map{ h->ForgeConnection(h,prefs.safeGetString(key(h)+"_login",null),
        runCatching{ForgeAuthStatus.valueOf(prefs.safeGetString(key(h)+"_status","")?:"")}.getOrDefault(ForgeAuthStatus.UNTESTED),
        prefs.safeGetLong(key(h)+"_saved",0),prefs.safeGetLong(key(h)+"_verified",0).takeIf{it>0}) }
    override fun tokenForHost(host:String):String?{
        val n=ForgeHosts.normalizeHost(host)?:return null
        if(ForgeAuth.isGitHubHost(n))return null
        // Exact match against stored hosts; no suffix/subdomain fallback.
        if(n !in hosts())return null
        return prefs.safeGetString(key(n)+"_token",null)?.takeIf{it.isNotBlank()}
    }
    override fun save(host:String,token:String,login:String?,status:ForgeAuthStatus){
        val n=requireNotNull(ForgeHosts.normalizeHost(host)){"Invalid forge host"}
        require(!ForgeAuth.isGitHubHost(n)){"GitHub hosts cannot hold forge credentials"}
        require(token.isNotBlank()){"Token is blank"}
        val now=System.currentTimeMillis()
        prefs.edit().putStringSet(KEY_HOSTS,(hosts()+n).toSet())
            .putString(key(n)+"_token",token.trim()).putString(key(n)+"_login",login)
            .putString(key(n)+"_status",status.name).putLong(key(n)+"_saved",now)
            .apply{if(status==ForgeAuthStatus.VALID)putLong(key(n)+"_verified",now)}.apply()
    }
    override fun updateStatus(host:String,status:ForgeAuthStatus,login:String?){
        val n=ForgeHosts.normalizeHost(host)?:return; if(n !in hosts())return
        prefs.edit().putString(key(n)+"_status",status.name)
            .apply{ if(login!=null)putString(key(n)+"_login",login)
                    if(status==ForgeAuthStatus.VALID)putLong(key(n)+"_verified",System.currentTimeMillis()) }.apply()
    }
    override fun remove(host:String):Boolean{
        val n=ForgeHosts.normalizeHost(host)?:return false; if(n !in hosts())return false
        prefs.edit().putStringSet(KEY_HOSTS,(hosts()-n).toSet()).apply{
            listOf("_token","_login","_status","_saved","_verified").forEach{remove(key(n)+it)} }.apply(); return true
    }
    private companion object{const val KEY_HOSTS="forge_hosts"}
}
/** Test/fake-friendly in-memory store with identical isolation rules. */
class InMemoryForgeCredentialStore:ForgeCredentialStore{
    private val map=mutableMapOf<String,Pair<String,ForgeConnection>>()
    override fun connections()=map.values.map{it.second}.sortedBy{it.host}
    override fun tokenForHost(host:String):String?{val n=ForgeHosts.normalizeHost(host)?:return null
        if(ForgeAuth.isGitHubHost(n))return null; return map[n]?.first}
    override fun save(host:String,token:String,login:String?,status:ForgeAuthStatus){
        val n=requireNotNull(ForgeHosts.normalizeHost(host)); require(!ForgeAuth.isGitHubHost(n)); require(token.isNotBlank())
        map[n]=token.trim() to ForgeConnection(n,login,status,System.currentTimeMillis(),
            if(status==ForgeAuthStatus.VALID)System.currentTimeMillis() else null)}
    override fun updateStatus(host:String,status:ForgeAuthStatus,login:String?){
        val n=ForgeHosts.normalizeHost(host)?:return; val cur=map[n]?:return
        map[n]=cur.first to cur.second.copy(status=status,login=login?:cur.second.login,
            lastVerifiedEpochMs=if(status==ForgeAuthStatus.VALID)System.currentTimeMillis() else cur.second.lastVerifiedEpochMs)}
    override fun remove(host:String):Boolean{val n=ForgeHosts.normalizeHost(host)?:return false; return map.remove(n)!=null}
}
