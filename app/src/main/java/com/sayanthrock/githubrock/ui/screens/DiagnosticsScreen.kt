package com.sayanthrock.githubrock.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import com.sayanthrock.githubrock.ui.components.RockScrollArea
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.diagnostics.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings -> Developer & Diagnostics -> Share Diagnostic Logs. Preview first; share is user-initiated only. */
@Composable fun DiagnosticsScreen(onBack:()->Unit){
    val context=LocalContext.current; val exporter=remember{DiagnosticExporter(context)}
    val scope=rememberCoroutineScope()
    var categories by remember{mutableStateOf(DiagnosticCategory.entries.toSet())}
    var format by remember{mutableStateOf(DiagnosticFormat.TXT)}
    var preview by remember{mutableStateOf("") }
    var busy by remember{mutableStateOf(false)}
    LaunchedEffect(categories){
        busy=true
        preview=withContext(Dispatchers.IO){runCatching{exporter.preview(categories)}.getOrDefault("Unable to load diagnostic logs.")}
        busy=false
    }
    fun toggle(c:DiagnosticCategory){categories=if(c in categories)categories-c else categories+c}
    Column(Modifier.fillMaxSize().padding(start=16.dp,top=16.dp,end=16.dp,bottom=16.dp+com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row{TextButton(onClick=onBack){Text("Back")};Text("Share Diagnostic Logs",style=MaterialTheme.typography.headlineSmall)}
        Text("Logs stay on this device unless you share them. Tokens, passwords, cookies, OAuth codes and sensitive URL parameters are redacted. Review the preview before sharing.",style=MaterialTheme.typography.bodySmall)
        DiagnosticCategory.entries.forEach{c->Row{Checkbox(c in categories,{toggle(c)});Text(when(c){DiagnosticCategory.LOG->"Recent logs";DiagnosticCategory.CRASH->"Crashes";DiagnosticCategory.DOWNLOAD->"Download failures";DiagnosticCategory.NETWORK->"Network summaries"})}}
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){DiagnosticFormat.entries.forEach{f->FilterChip(format==f,{format=f},label={Text(f.name)})}}
        Text("Preview",style=MaterialTheme.typography.titleMedium)
        Card(Modifier.weight(1f).fillMaxWidth()){RockScrollArea(Modifier.fillMaxSize()){Text(preview,Modifier.padding(12.dp),style=MaterialTheme.typography.bodySmall)}}
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=!busy,onClick={
                scope.launch{
                    busy=true
                    val result=withContext(Dispatchers.IO){runCatching{val file=exporter.writeTemp(categories,format);exporter.shareIntent(file,format)}}
                    busy=false
                    result.onSuccess{intent->
                        runCatching{context.startActivity(intent)}.onFailure{
                            Toast.makeText(context,"No app available to share logs",Toast.LENGTH_SHORT).show()
                        }
                    }.onFailure{
                        Toast.makeText(context,"Unable to export diagnostic logs",Toast.LENGTH_SHORT).show()
                    }
                }
            }){Text("Share…")}
            OutlinedButton(enabled=!busy,onClick={scope.launch(Dispatchers.IO){runCatching{exporter.deleteTempExports()}}}){Text("Delete temp export")}
            OutlinedButton(enabled=!busy,onClick={
                scope.launch{
                    busy=true
                    val updated=withContext(Dispatchers.IO){runCatching{exporter.clearLogs();exporter.preview(categories)}.getOrDefault("")}
                    preview=updated
                    busy=false
                }
            }){Text("Clear logs")}
        }
    }
}
