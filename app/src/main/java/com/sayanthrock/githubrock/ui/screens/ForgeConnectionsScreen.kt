package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.forge.*
import com.sayanthrock.githubrock.data.settings.AppPreferences
import kotlinx.coroutines.launch

/** Settings -> Accounts -> Forge Connections. One credential per host; token never shown/logged. */
@Composable fun ForgeConnectionsScreen(onBack:()->Unit){
    val context=LocalContext.current
    val store=remember{KeystoreForgeCredentialStore(context)}
    val client=remember{ForgeApiClient(store)}
    val preferences=remember{AppPreferences(context)}
    val scope=rememberCoroutineScope()
    var connections by remember{mutableStateOf(store.connections())}
    var host by remember{mutableStateOf("codeberg.org")}; var token by remember{mutableStateOf("")}
    var message by remember{mutableStateOf<String?>(null)}; var busy by remember{mutableStateOf(false)}
    fun refresh(){connections=store.connections()}
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row{TextButton(onClick=onBack){Text("Back")}; Text("Forge Connections",style=MaterialTheme.typography.headlineSmall)}
        Text("Personal access tokens for Codeberg, Gitea, Forgejo or a self-hosted host. Each token is encrypted on this device and sent only to its exact host — never to GitHub or another forge. Private repositories on that host become accessible.",style=MaterialTheme.typography.bodySmall)
        OutlinedTextField(host,{host=it},label={Text("Host (e.g. codeberg.org, git.example.com)")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){ForgeHosts.known.sorted().forEach{h->FilterChip(host==h,{host=h},label={Text(h)})}}
        OutlinedTextField(token,{token=it},label={Text("Personal access token")},visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth(),singleLine=true)
        Button(enabled=!busy&&host.isNotBlank()&&token.isNotBlank(),onClick={busy=true;message=null;scope.launch{
            val n=ForgeHosts.normalizeHost(host)
            if(n==null||ForgeAuth.isGitHubHost(n)){message="Enter a valid forge host (not GitHub).";busy=false;return@launch}
            val result=client.testAuth(n,token)
            result.onSuccess{login->store.save(n,token,login,ForgeAuthStatus.VALID);token="";message="Connected to $n as $login.";refresh()}
            // Register the host so URL parsing, search and update checks
            // recognise self-hosted forges (known hosts are built in).
            if(result.isSuccess)preferences.addForgeHost(n)
            result.onFailure{e->message=when((e as? ForgeHttpException)?.httpCode){401->"Token rejected (revoked or expired). Not saved.";403->"Token forbidden or expired. Not saved.";else->"Could not verify token for $n. Not saved."}}
            busy=false }}){Text(if(busy)"Testing…" else "Test & save / replace token")}
        message?.let{Text(it,style=MaterialTheme.typography.bodySmall)}
        LazyColumn(contentPadding=androidx.compose.foundation.layout.PaddingValues(bottom=16.dp+com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),verticalArrangement=Arrangement.spacedBy(8.dp)){
            items(connections,key={it.host}){c->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text(c.host,style=MaterialTheme.typography.titleMedium)
                Text(listOfNotNull(c.login?.let{"@$it"},when(c.status){ForgeAuthStatus.VALID->"Verified";ForgeAuthStatus.REVOKED_OR_EXPIRED->"Revoked or expired — replace token";ForgeAuthStatus.FORBIDDEN_OR_EXPIRED->"Forbidden or expired — replace token";else->c.status.name}).joinToString(" · "),style=MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    TextButton(onClick={host=c.host;message="Enter a new token above to replace the one for ${c.host}."}){Text("Replace")}
                    TextButton(enabled=!busy,onClick={busy=true;scope.launch{val s=client.testStoredAuth(c.host);message="${c.host}: $s";refresh();busy=false}}){Text("Test")}
                    TextButton(onClick={store.remove(c.host);refresh();message="Removed ${c.host}."}){Text("Remove")}
                }}}}
        }
    }
}
