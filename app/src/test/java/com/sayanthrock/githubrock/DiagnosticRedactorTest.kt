package com.sayanthrock.githubrock
import com.sayanthrock.githubrock.core.diagnostics.*
import org.junit.Assert.*; import org.junit.Test
class DiagnosticRedactorTest{
 private fun clean(s:String){val out=DiagnosticRedactor.redact(s)
  listOf("SECRETVALUE","ghp_1234567890abcdefghij","hunter2").forEach{assertFalse("$it leaked in $out",out.contains(it))}}
 @Test fun allSecretTypes(){
  clean("Authorization: Bearer SECRETVALUE"); clean("Authorization: token SECRETVALUE")
  clean("Cookie: session=SECRETVALUE"); clean("Set-Cookie: a=SECRETVALUE")
  clean("access_token=SECRETVALUE&x=1"); clean("refresh_token: SECRETVALUE")
  clean("password=hunter2"); clean("\"client_secret\":\"SECRETVALUE\"")
  clean("https://host/cb?code=SECRETVALUE&state=ok"); clean("device_code=SECRETVALUE")
  clean("https://user:hunter2@git.example.com/repo"); clean("token ghp_1234567890abcdefghij")
  clean("github_pat_1234567890abcdefghij1234"); clean("glpat-1234567890abcde")
  assertFalse(DiagnosticRedactor.redact("mail me at a.b@example.com").contains("a.b@example.com"))}
 @Test fun safeUrlDropsQuery(){assertEquals("https://codeberg.org/a/b",DiagnosticRedactor.safeUrl("https://codeberg.org/a/b?token=SECRETVALUE"))}
 @Test fun reportContent(){val r=DiagnosticReportBuilder.build(
   DiagnosticDeviceInfo("1.2.3 (4)","14",34,"Pixel","Google","2026-01-01T00:00:00Z"),
   mapOf(DiagnosticCategory.LOG to listOf("ok Authorization: Bearer SECRETVALUE"),
         DiagnosticCategory.DOWNLOAD to listOf("download failed http=404")))
  assertTrue(r.contains("1.2.3"));assertTrue(r.contains("SDK 34"));assertTrue(r.contains("Google Pixel"))
  assertTrue(r.contains("DOWNLOAD"));assertFalse(r.contains("SECRETVALUE"))}
}
