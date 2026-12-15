package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.diagnostics.*

/** Settings -> Developer & Diagnostics -> Share Diagnostic Logs. Preview first; share is user-initiated only. */
@Composable fun DiagnosticsScreen(onBack:()->Unit){
    val context=LocalContext.current; val exporter=remember{DiagnosticExporter(context)}
    var categories by remember{mutableStateOf(DiagnosticCategory.entries.toSet())}
    var format by remember{mutableStateOf(DiagnosticFormat.TXT)}
    var preview by remember{mutableStateOf(exporter.preview(categories)) }
    fun toggle(c:DiagnosticCategory){categories=if(c in categories)categories-c else categories+c;preview=exporter.preview(categories)}
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row{TextButton(onClick=onBack){Text("Back")};Text("Share Diagnostic Logs",style=MaterialTheme.typography.headlineSmall)}
        Text("Logs stay on this device unless you share them. Tokens, passwords, cookies, OAuth codes and sensitive URL parameters are redacted. Review the preview before sharing.",style=MaterialTheme.typography.bodySmall)
        DiagnosticCategory.entries.forEach{c->Row{Checkbox(c in categories,{toggle(c)});Text(when(c){DiagnosticCategory.LOG->"Recent logs";DiagnosticCategory.CRASH->"Crashes";DiagnosticCategory.DOWNLOAD->"Download failures";DiagnosticCategory.NETWORK->"Network summaries"})}}
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){DiagnosticFormat.entries.forEach{f->FilterChip(format==f,{format=f},label={Text(f.name)})}}
        Text("Preview",style=MaterialTheme.typography.titleMedium)
        Card(Modifier.weight(1f).fillMaxWidth()){Text(preview,Modifier.padding(12.dp).verticalScroll(rememberScrollState()),style=MaterialTheme.typography.bodySmall)}
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(onClick={val file=exporter.writeTemp(categories,format);context.startActivity(exporter.shareIntent(file,format))}){Text("Share…")}
            OutlinedButton(onClick={exporter.deleteTempExports()}){Text("Delete temp export")}
            OutlinedButton(onClick={exporter.clearLogs();preview=exporter.preview(categories)}){Text("Clear logs")}
        }
    }
}
