package com.sayanthrock.githubrock
import com.sayanthrock.githubrock.core.forge.*
import org.junit.Assert.*; import org.junit.Test
class ForgeAuthTest{
 @Test fun exactHostOnly(){assertTrue(ForgeAuth.hostMatches("codeberg.org","codeberg.org"))
  assertFalse(ForgeAuth.hostMatches("codeberg.org","evil-codeberg.org"))
  assertFalse(ForgeAuth.hostMatches("codeberg.org","sub.codeberg.org"))
  assertFalse(ForgeAuth.hostMatches("git.example.com:8443","git.example.com"))
  assertTrue(ForgeAuth.hostMatches("https://git.example.com:8443/","git.example.com:8443"))}
 @Test fun neverGitHub(){assertFalse(ForgeAuth.hostMatches("github.com","github.com"))
  assertNull(ForgeAuth.authorizationHeader("github.com","tok","https://github.com/x"))}
 @Test fun headerOnlyExactHttps(){assertEquals("token abc",ForgeAuth.authorizationHeader("codeberg.org","abc","https://codeberg.org/api/v1/user"))
  assertNull(ForgeAuth.authorizationHeader("codeberg.org","abc","https://gitea.com/api/v1/user"))
  assertNull(ForgeAuth.authorizationHeader("codeberg.org","abc","http://codeberg.org/api/v1/user"))}
 @Test fun storeIsolation(){val s=InMemoryForgeCredentialStore();s.save("codeberg.org","tok-a");s.save("gitea.com","tok-b")
  assertEquals("tok-a",s.tokenForHost("codeberg.org"));assertEquals("tok-b",s.tokenForHost("gitea.com"))
  assertNull(s.tokenForHost("api.github.com"));assertNull(s.tokenForHost("sub.codeberg.org"))
  s.save("codeberg.org","tok-a2");assertEquals("tok-a2",s.tokenForHost("codeberg.org"))
  assertTrue(s.remove("codeberg.org"));assertNull(s.tokenForHost("codeberg.org"));assertEquals("tok-b",s.tokenForHost("gitea.com"))}
 @Test fun classify(){assertEquals(ForgeAuthStatus.REVOKED_OR_EXPIRED,ForgeAuth.classify(401))
  assertEquals(ForgeAuthStatus.FORBIDDEN_OR_EXPIRED,ForgeAuth.classify(403))}
}
