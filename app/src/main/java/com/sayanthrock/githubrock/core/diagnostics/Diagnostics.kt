package com.sayanthrock.githubrock.core.diagnostics

import android.content.Context
import java.io.File
import java.time.Instant

enum class DiagnosticCategory{LOG,CRASH,DOWNLOAD,NETWORK}
data class DiagnosticEvent(val epochMs:Long,val category:DiagnosticCategory,val message:String)

/**
 * On-device-only diagnostic ring buffer (filesDir/diagnostics/events.log,
 * capped). Every message is redacted before it touches disk. Nothing is
 * uploaded; export happens only via the user-driven share sheet.
 */
class DiagnosticsStore(context:Context){
    private val file=File(context.filesDir,"diagnostics/events.log").apply{parentFile?.mkdirs()}
    @Synchronized fun record(category:DiagnosticCategory,message:String){
        runCatching{
            val line="${Instant.now()} ${category.name} ${DiagnosticRedactor.redact(message).replace('\n',' ')}\n"
            file.appendText(line); trim()
        }
    }
    fun log(m:String)=record(DiagnosticCategory.LOG,m)
    fun downloadFailure(name:String,host:String?,httpCode:Int?,error:String?)=
        record(DiagnosticCategory.DOWNLOAD,"download failed name=${DiagnosticRedactor.redact(name)} host=${host?:"?"} http=${httpCode?:"-"} error=${error?:""}")
    fun network(method:String,url:String,httpCode:Int?,durationMs:Long)=
        record(DiagnosticCategory.NETWORK,"$method ${DiagnosticRedactor.safeUrl(url)} http=${httpCode?:"-"} ${durationMs}ms")
    @Synchronized fun read(categories:Set<DiagnosticCategory>,maxLines:Int=500):List<String> =
        if(!file.exists())emptyList() else file.readLines().filter{line->
            // "<instant> <CATEGORY> <message>": match the category token only,
            // not a category word appearing inside the message.
            line.split(' ',limit=3).getOrNull(1)?.let{runCatching{DiagnosticCategory.valueOf(it)}.getOrNull()} in categories
        }.takeLast(maxLines)
    @Synchronized fun clear(){runCatching{file.delete()}}
    private fun trim(){ if(file.length()>MAX_BYTES){val lines=file.readLines().takeLast(1000);file.writeText(lines.joinToString("\n",postfix="\n"))} }
    companion object{const val MAX_BYTES=512*1024L
        @Volatile private var crashHandlerInstalled=false
        /** Install once from Application.onCreate; preserves previous handler. */
        @Synchronized fun installCrashHandler(context:Context){
            if(crashHandlerInstalled)return; crashHandlerInstalled=true
            val store=DiagnosticsStore(context); val prev=Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler{thread,error->
                try{
                    // Class + top frames + cause chain; message redacted.
                    val frames=error.stackTrace.take(15).joinToString(" <- "){ "${it.className}.${it.methodName}:${it.lineNumber}" }
                    val causes=generateSequence(error.cause){it.cause}.take(5)
                        .joinToString(" caused-by "){ "${it.javaClass.name}: ${it.message?:""}" }
                    store.record(DiagnosticCategory.CRASH,"${error.javaClass.name}: ${error.message?:""} at $frames $causes")
                }finally{
                    prev?.uncaughtException(thread,error)
                }
            }
        }
    }
}
data class DiagnosticDeviceInfo(val appVersion:String,val androidVersion:String,val sdkInt:Int,val deviceModel:String,val manufacturer:String,val generatedAtIso:String)
object DiagnosticReportBuilder{
    fun build(info:DiagnosticDeviceInfo,sections:Map<DiagnosticCategory,List<String>>):String=buildString{
        appendLine("GitHub Rock diagnostic report")
        appendLine("Generated: ${info.generatedAtIso}")
        appendLine("App version: ${info.appVersion}")
        appendLine("Android: ${info.androidVersion} (SDK ${info.sdkInt})")
        appendLine("Device: ${info.manufacturer} ${info.deviceModel}")
        appendLine("Note: credentials, tokens, cookies and sensitive URL parameters are redacted. No account data is included.")
        for((cat,lines) in sections){ appendLine(); appendLine("== ${cat.name} (${lines.size}) ==")
            if(lines.isEmpty())appendLine("(none)") else lines.forEach{appendLine(DiagnosticRedactor.redact(it))} }
    }
}

