package com.sayanthrock.githubrock.core.diagnostics

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class DiagnosticFormat{TXT,ZIP}
/** Builds preview text and, only on explicit share, a temp file in cacheDir. */
class DiagnosticExporter(private val context:Context){
    private val store=DiagnosticsStore(context)
    fun preview(categories:Set<DiagnosticCategory>):String{
        val pkg=runCatching{context.packageManager.getPackageInfo(context.packageName,0)}.getOrNull()
        val info=DiagnosticDeviceInfo(
            appVersion="${pkg?.versionName?:"unknown"} (${if(Build.VERSION.SDK_INT>=28)pkg?.longVersionCode else @Suppress("DEPRECATION")pkg?.versionCode})",
            androidVersion=Build.VERSION.RELEASE?:"unknown",sdkInt=Build.VERSION.SDK_INT,
            deviceModel=Build.MODEL?:"unknown",manufacturer=Build.MANUFACTURER?:"unknown",
            generatedAtIso=Instant.now().toString())
        return DiagnosticReportBuilder.build(info,categories.associateWith{store.read(setOf(it))})
    }
    /** Writes temp export; caller shares then [deleteTempExports] (also cleaned on next export). */
    fun writeTemp(categories:Set<DiagnosticCategory>,format:DiagnosticFormat):File{
        deleteTempExports()
        val dir=File(context.cacheDir,"diagnostics").apply{mkdirs()}
        val text=preview(categories); val stamp=System.currentTimeMillis()
        return when(format){
            DiagnosticFormat.TXT->File(dir,"github-rock-diagnostics-$stamp.txt").apply{writeText(text)}
            DiagnosticFormat.ZIP->File(dir,"github-rock-diagnostics-$stamp.zip").apply{
                ZipOutputStream(outputStream()).use{zip->zip.putNextEntry(ZipEntry("diagnostics.txt"));zip.write(text.toByteArray());zip.closeEntry()} }
        }
    }
    fun shareIntent(file:File,format:DiagnosticFormat):Intent{
        // Authority matches AndroidManifest ${applicationId}.files (verify file_paths has cache-path).
        val uri=FileProvider.getUriForFile(context,"${context.packageName}.files",file)
        val send=Intent(Intent.ACTION_SEND).apply{
            type=if(format==DiagnosticFormat.ZIP)"application/zip" else "text/plain"
            putExtra(Intent.EXTRA_STREAM,uri); putExtra(Intent.EXTRA_SUBJECT,"GitHub Rock diagnostic logs")
            clipData=ClipData.newUri(context.contentResolver,"GitHub Rock diagnostic logs",uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        return Intent.createChooser(send,"Share diagnostic logs")
    }
    fun deleteTempExports(){File(context.cacheDir,"diagnostics").listFiles()?.forEach{it.delete()}}
    fun clearLogs()=store.clear()
}
