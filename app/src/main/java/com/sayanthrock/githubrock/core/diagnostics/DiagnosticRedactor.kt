package com.sayanthrock.githubrock.core.diagnostics

/** Mandatory redaction applied at log-write time AND again at export time. */
object DiagnosticRedactor{
    const val R="[REDACTED]"
    private val patterns=listOf(
        // Authorization / Cookie headers (whole value)
        Regex("""(?im)^(\s*(?:authorization|proxy-authorization|cookie|set-cookie|x-api-key|x-github-token|x-gitlab-token)\s*[:=]\s*).+$""") to "$1$R",
        Regex("""(?i)\b(Bearer|token|Basic)\s+[A-Za-z0-9._~+/=-]{8,}""") to "$1 $R",
        // key=value / "key":"value" secrets incl. OAuth code, refresh, password
        Regex("""(?i)\b(access_token|refresh_token|id_token|oauth_token|token|password|passwd|pwd|client_secret|secret|api[_-]?key|authorization|cookie|session|code|device_code|user_code|private[_-]?key)\b("?\s*[:=]\s*"?)[^\s",;}&]+""") to "$1$2$R",
        // URL query params (sensitive) - keep param name, drop value
        Regex("""(?i)([?&](?:access_token|refresh_token|token|code|password|secret|api[_-]?key|auth|session|signature|sig)=)[^&\s"']+""") to "$1$R",
        // URL userinfo https://user:pass@host
        Regex("""(?i)(https?://)[^/@\s:]+:[^/@\s]+@""") to "$1$R@",
        // Well-known token shapes
        Regex("""\b(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{20,}\b""") to R,
        Regex("""\bgithub_pat_[A-Za-z0-9_]{20,}\b""") to R,
        Regex("""\bglpat-[A-Za-z0-9_-]{15,}\b""") to R,
        Regex("""\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{5,}\b""") to R, // JWT
        Regex("""(?i)-----BEGIN [A-Z ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z ]*PRIVATE KEY-----""") to R,
        // Minimal personal info: emails
        Regex("""\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}\b""") to "[EMAIL]",
    )
    fun redact(input:String):String{
        var out=input
        for((re,repl) in patterns) out=re.replace(out,repl)
        return out
    }
    /** Strip query/fragment entirely for network summaries (path only). */
    fun safeUrl(url:String):String=redact(url.substringBefore('?').substringBefore('#'))
}
