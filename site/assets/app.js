const nativeShell = Boolean(window.__TAURI__);
if (!nativeShell && 'serviceWorker' in navigator) navigator.serviceWorker.register("sw.js");
// In the desktop/mobile native shell, external links open in the system browser.
document.addEventListener("click", (e) => {
  const a = e.target.closest('a[target="_blank"]');
  if (nativeShell && a && window.__TAURI__.opener) {
    e.preventDefault();
    window.__TAURI__.opener.openUrl(a.href);
  }
});
let deferred; const installBtn=document.getElementById("install");
addEventListener("beforeinstallprompt",e=>{e.preventDefault();deferred=e;installBtn.style.display="block";});
installBtn.onclick=async()=>{if(!deferred)return;deferred.prompt();await deferred.userChoice;deferred=null;installBtn.style.display="none";};

const installHelp=document.getElementById("installHelp");
if(installHelp){
  const ua=navigator.userAgent;
  const ios=/iPhone|iPad|iPod/.test(ua);
  const standalone=matchMedia("(display-mode: standalone)").matches||navigator.standalone;
  if(nativeShell||standalone)installHelp.style.display="none";
  else if(ios)installHelp.innerHTML="<b>Install on iPhone/iPad:</b> tap the Share button in Safari, then <b>Add to Home Screen</b>. GitHub-Rock then opens like a real app. A native App Store build needs a paid Apple Developer account, so this free install is the iPhone route.";
  else if(/Android/.test(ua))installHelp.innerHTML="<b>Install on Android:</b> use the Install button above, or Chrome menu &gt; Install app. The native APK from GitHub releases has the full Android options.";
  else installHelp.innerHTML="<b>Install on this computer:</b> use the Install button above or the install icon in the address bar (Chrome/Edge). On Mac Safari: File &gt; Add to Dock. Native Windows/Linux/Mac installers are built from the desktop companion in this repository.";
}
const view=document.getElementById("view"),statusEl=document.getElementById("status"),accountBox=document.getElementById("accountBox");
const esc=s=>String(s??"").replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
const token=()=>sessionStorage.getItem("gr_token")||"";
let me=null;
async function api(path,opts={}){
  const h={Accept:"application/vnd.github+json","X-GitHub-Api-Version":"2022-11-28",...(opts.headers||{})};
  if(token())h.Authorization="Bearer "+token();
  const r=await fetch("https://api.github.com"+path,{...opts,headers:h});
  if(r.status===204)return null;
  const data=await r.json().catch(()=>({}));
  if(!r.ok)throw new Error((data.message||("GitHub error "+r.status))+(r.status===401?" — sign in again.":r.status===403?" — permission or rate limit.":""));
  return data;
}
function setStatus(t){statusEl.textContent=t;}
function parseRepo(text){text=String(text||"").trim().replace(/\.git$/,"");const m=text.match(/github\.com\/([\w.-]+)\/([\w.-]+)/)||text.match(/^([\w.-]+)\/([\w.-]+)$/);return m?m[1]+"/"+m[2]:null;}
function repoCard(r){return `<div class="card"><div class="name">${esc(r.full_name)}${r.private?" 🔒":""}</div><div class="desc">${esc(r.description||"No description")}</div><div class="meta">★ ${r.stargazers_count} · Forks ${r.forks_count} · Issues ${r.open_issues_count}${r.language?" · "+esc(r.language):""}</div><div class="row"><button data-act="files" data-repo="${esc(r.full_name)}">Files</button><button class="alt" data-act="releases" data-repo="${esc(r.full_name)}">Downloads / Releases</button><button class="alt" data-act="actions" data-repo="${esc(r.full_name)}">Actions</button><button class="alt" data-act="issues" data-repo="${esc(r.full_name)}">Issues</button><button class="alt" data-act="prs" data-repo="${esc(r.full_name)}">Pull requests</button><a href="${esc(r.html_url)}" target="_blank" rel="noopener"><button class="alt" type="button">Open on GitHub</button></a></div></div>`;}
function listCard(title,url,meta){return `<a class="card" href="${esc(url)}" target="_blank" rel="noopener"><div class="name">${esc(title)}</div><div class="meta">${esc(meta||"")}</div></a>`;}

function renderAccount(){
  if(me){accountBox.innerHTML=`<div class="name">@${esc(me.login)}</div><div class="meta">Signed in · ${me.public_repos} public repos · ${me.followers} followers</div><div class="row"><button class="alt" id="refreshAcct">Refresh sync</button><button class="danger" id="logout">Sign out</button></div><p class="hint">Your token is kept only in this browser tab (session storage) and is sent only to api.github.com. Closing the tab removes it.</p>`;
    document.getElementById("logout").onclick=()=>{sessionStorage.removeItem("gr_token");me=null;renderAccount();show("search");};
    document.getElementById("refreshAcct").onclick=()=>show(current);
  }else{
    accountBox.innerHTML=`<div class="name">Sign in to GitHub</div>
    <p class="hint">GitHub Pages cannot safely hold an app secret, and GitHub's device-login page blocks browser calls from this site, so sign-in uses a fine-grained personal access token that you create on GitHub. It is never sent to GitHub-Rock servers (there are none) and never saved permanently — only in this tab.</p>
    <div class="warn">Use a <b>fine-grained</b> token with only the repositories and read permissions you need, and a short expiry. Never paste a token into chat or share it. Anyone with the token can act as you within its permissions.</div>
    <p><a href="https://github.com/settings/personal-access-tokens/new" target="_blank" rel="noopener">Create a fine-grained token on GitHub</a> · <a href="https://github.com/settings/tokens" target="_blank" rel="noopener">Manage / revoke tokens</a></p>
    <form id="loginForm"><input id="pat" type="password" autocomplete="off" placeholder="Paste token here (this device only)"><button>Sign in</button></form>`;
    document.getElementById("loginForm").onsubmit=async e=>{e.preventDefault();const t=document.getElementById("pat").value.trim();if(!t)return;
      sessionStorage.setItem("gr_token",t);setStatus("Signing in…");
      try{me=await api("/user");renderAccount();setStatus("Signed in as @"+me.login);show("repos");}
      catch(err){sessionStorage.removeItem("gr_token");me=null;setStatus(err.message);}};
  }
}
const TABS=[["search","Search"],["repos","My repos"],["public","Public"],["people","People"],["notifications","Notifications"],["myissues","My issues"],["myprs","My PRs"],["compare","Compare"],["account","Account"]];
let current="search";
const tabsEl=document.getElementById("tabs");
tabsEl.innerHTML=TABS.map(([k,l])=>`<button data-tab="${k}">${l}</button>`).join("");
tabsEl.onclick=e=>{const b=e.target.closest("[data-tab]");if(b)show(b.dataset.tab);};
function needLogin(){view.innerHTML=`<div class="card"><div class="name">Sign in first</div><p class="hint">This section uses your GitHub account. Public search and compare work without sign-in.</p></div>`;}

async function show(tab){
  current=tab;view.onclick=repoAction;[...tabsEl.children].forEach(b=>b.classList.toggle("on",b.dataset.tab===tab));
  try{
    if(tab==="search"){view.innerHTML=`<form id="f"><input id="q" placeholder="Search, owner/repo, or paste GitHub link" autocomplete="off"><button>Search</button></form><div id="results"></div>`;
      document.getElementById("f").onsubmit=async e=>{e.preventDefault();const q=document.getElementById("q").value.trim();if(!q)return;const res=document.getElementById("results");setStatus("Searching…");res.innerHTML="";
        try{const repo=parseRepo(q);if(repo){res.innerHTML=repoCard(await api("/repos/"+repo));setStatus("Repository found.");return;}
          const d=await api("/search/repositories?per_page=20&q="+encodeURIComponent(q));
          res.innerHTML=d.items.map(repoCard).join("")||"<p>No repositories found.</p>";setStatus(d.total_count+" repositories found.");
        }catch(err){setStatus(err.message);}};
      setStatus(token()?"Signed in — private repositories you can access will appear.":"Public mode: search works without sign-in.");return;}
    if(tab==="public"){setStatus("Loading public repositories…");
      const d=await api("/repositories?per_page=50");
      const others=d.filter(r=>!r.private&&(!me||r.owner.login!==me.login));
      view.innerHTML="<p class=\"hint\">Public repositories from other people. Your own repositories stay under My repos.</p>"+others.map(repoCard).join("");
      setStatus(others.length+" public repositories.");return;}
    if(tab==="people"){
      view.innerHTML=`<form id="pf"><input id="pu" placeholder="GitHub username" autocomplete="off" value="${me?esc(me.login):""}"><button>Open profile</button></form><div id="pout"></div>`;
      const openPerson=async login=>{
        const out=document.getElementById("pout");setStatus("Loading @"+login+"…");
        try{const u=await api("/users/"+encodeURIComponent(login));
          out.innerHTML=`<div class="card"><div class="name">@${esc(u.login)}</div><div class="desc">${esc(u.bio||"")}</div><div class="meta">${u.public_repos} public repos · ${u.followers} followers · ${u.following} following</div><div class="row"><button data-person="repos" data-login="${esc(u.login)}">Repositories</button><button class="alt" data-person="followers" data-login="${esc(u.login)}">Followers</button><button class="alt" data-person="following" data-login="${esc(u.login)}">Following</button></div></div><div id="plist"></div>`;
          setStatus("Profile loaded.");await personList(u.login,"repos");
        }catch(err){setStatus(err.message);}};
      const personList=async(login,kind)=>{
        const list=document.getElementById("plist");if(!list)return;setStatus("Loading "+kind+"…");
        try{
          if(kind==="repos"){const d=await api("/users/"+encodeURIComponent(login)+"/repos?per_page=50&sort=updated");
            list.innerHTML=d.map(repoCard).join("")||"<p>No public repositories.</p>";setStatus(d.length+" repositories of @"+login+".");}
          else{const d=await api("/users/"+encodeURIComponent(login)+"/"+kind+"?per_page=50");
            list.innerHTML=d.map(p=>`<div class="card"><div class="name">@${esc(p.login)}</div><div class="row"><button data-open-person="${esc(p.login)}">Open profile and repositories</button></div></div>`).join("")||"<p>Nobody here.</p>";
            setStatus(d.length+" "+kind+". Tap a person to open their repositories.");}
        }catch(err){setStatus(err.message);}};
      document.getElementById("pf").onsubmit=e=>{e.preventDefault();const v=document.getElementById("pu").value.trim().replace(/^@/,"");if(v)openPerson(v);};
      view.onclick=e=>{
        const open=e.target.closest("[data-open-person]");if(open){document.getElementById("pu").value=open.dataset.openPerson;openPerson(open.dataset.openPerson);return;}
        const b=e.target.closest("[data-person]");if(b){personList(b.dataset.login,b.dataset.person);return;}
        repoAction(e);};
      if(me)openPerson(me.login);else setStatus("Enter a username. Followers and following open their repositories.");
      return;}
    if(tab==="compare"){view.innerHTML=`<form id="cf"><input id="a" placeholder="owner/repo or link"><input id="b" placeholder="owner/repo or link"><button>Compare</button></form><div id="cout"></div>`;
      document.getElementById("cf").onsubmit=async e=>{e.preventDefault();const a=parseRepo(document.getElementById("a").value),b=parseRepo(document.getElementById("b").value);const out=document.getElementById("cout");
        if(!a||!b){setStatus("Enter two repositories as owner/repo or links.");return;}setStatus("Comparing…");
        try{const[ra,rb]=await Promise.all([api("/repos/"+a),api("/repos/"+b)]);
          const row=(l,x,y)=>`<tr><th>${l}</th><td>${esc(x)}</td><td>${esc(y)}</td></tr>`;
          out.innerHTML=`<div class="card"><table><tr><th></th><th>${esc(ra.full_name)}</th><th>${esc(rb.full_name)}</th></tr>${row("Stars",ra.stargazers_count,rb.stargazers_count)}${row("Forks",ra.forks_count,rb.forks_count)}${row("Watchers",ra.watchers_count,rb.watchers_count)}${row("Open issues",ra.open_issues_count,rb.open_issues_count)}${row("Language",ra.language||"—",rb.language||"—")}${row("License",ra.license?.spdx_id||"—",rb.license?.spdx_id||"—")}${row("Size KB",ra.size,rb.size)}${row("Last push",ra.pushed_at,rb.pushed_at)}</table></div>`;setStatus("Compared.");
        }catch(err){setStatus(err.message);}};
      return;}
    if(!token()){needLogin();return;}
    setStatus("Loading…");view.innerHTML="";
    if(tab==="repos"){if(!me)me=await api("/user");const d=await api("/user/repos?per_page=100&sort=updated&affiliation=owner");
      const mine=d.filter(r=>r.owner.login===me.login);
      view.innerHTML="<p class=\"hint\">Only your repositories. Other people's public repositories are under Public.</p>"+(mine.map(repoCard).join("")||"<p>No repositories.</p>");
      setStatus(mine.length+" of your repositories synced.");}
    else if(tab==="notifications"){const d=await api("/notifications?per_page=50");
      view.innerHTML=d.map(n=>listCard(n.subject.title,n.subject.url?n.subject.url.replace("api.github.com/repos","github.com").replace("/pulls/","/pull/"):"#",n.repository.full_name+" · "+n.reason+" · "+n.updated_at)).join("")||"<p>No notifications.</p>";
      if(d.length)view.innerHTML+=`<button id="markAll">Mark all read</button>`;
      const m=document.getElementById("markAll");if(m)m.onclick=async()=>{await api("/notifications",{method:"PUT",body:JSON.stringify({})});show("notifications");};
      setStatus(d.length+" notifications.");}
    else if(tab==="myissues"){const d=await api("/issues?per_page=50&filter=all&state=open");view.innerHTML=d.filter(i=>!i.pull_request).map(i=>listCard("#"+i.number+" "+i.title,i.html_url,i.repository.full_name+" · "+i.state)).join("")||"<p>No open issues.</p>";setStatus("Issues synced.");}
    else if(tab==="myprs"){if(!me)me=await api("/user");const d=await api("/search/issues?per_page=50&q="+encodeURIComponent("type:pr author:"+me.login));view.innerHTML=d.items.map(i=>listCard("#"+i.number+" "+i.title,i.html_url,i.state+" · "+i.updated_at)).join("")||"<p>No pull requests.</p>";setStatus(d.total_count+" pull requests.");}
    else if(tab==="account"){if(!me)me=await api("/user");const[orgs,rate]=await Promise.all([api("/user/orgs").catch(()=>[]),api("/rate_limit").catch(()=>null)]);
      view.innerHTML=`<div class="card"><div class="name">@${esc(me.login)}</div><div class="desc">${esc(me.bio||"")}</div><div class="meta">${me.public_repos} public repos · ${me.followers} followers · ${me.following} following</div><div class="meta">Organizations: ${orgs.map(o=>esc(o.login)).join(", ")||"none"}</div>${rate?`<div class="meta">API remaining: ${rate.rate.remaining}/${rate.rate.limit}</div>`:""}<div class="row"><a href="https://github.com/settings/connections/applications" target="_blank" rel="noopener"><button class="alt" type="button">Review app access</button></a><a href="https://github.com/settings/tokens" target="_blank" rel="noopener"><button class="alt" type="button">Tokens</button></a></div><p class="hint">Installing APK files, background downloads and other Android-only options stay in the Android app; this website downloads release files through your browser.</p></div>`;setStatus("Account synced.");}
  }catch(err){setStatus(err.message);view.innerHTML="";}
}
async function repoAction(e){
  const b=e.target.closest("[data-act]");if(!b)return;const repo=b.dataset.repo,act=b.dataset.act;setStatus("Loading "+repo+"…");
  try{
    if(act==="files"){await openFiles(repo,"");}
    else if(act==="releases"){const d=await api("/repos/"+repo+"/releases?per_page=10");
      view.innerHTML=`<h2>${esc(repo)} — Downloads</h2>`+(d.map(r=>`<div class="card"><div class="name">${esc(r.tag_name)} ${esc(r.name||"")}</div><div class="meta">${esc(r.published_at||"")}${r.prerelease?" · pre-release":""}</div>${r.assets.map(a=>`<div class="row"><a href="${esc(a.browser_download_url)}"><button type="button">Download ${esc(a.name)} (${Math.round(a.size/1048576*10)/10} MB)</button></a></div>`).join("")||'<p class="hint">No files in this release.</p>'}</div>`).join("")||"<p>No releases.</p>");}
    else if(act==="actions"){const d=await api("/repos/"+repo+"/actions/runs?per_page=20");
      view.innerHTML=`<h2>${esc(repo)} — Actions</h2>`+(d.workflow_runs.map(r=>`<div class="card"><div class="name">${esc(r.name||"Workflow")} #${r.run_number}</div><div class="meta">${esc(r.status)}${r.conclusion?" · "+esc(r.conclusion):""} · ${esc(r.head_branch||"")} · ${esc(r.created_at)}</div><div class="row"><a href="${esc(r.html_url)}" target="_blank" rel="noopener"><button class="alt" type="button">Open run</button></a>${token()?`<button data-run="rerun" data-repo="${esc(repo)}" data-id="${r.id}">Re-run</button><button class="danger" data-run="cancel" data-repo="${esc(repo)}" data-id="${r.id}">Cancel</button>`:""}</div></div>`).join("")||"<p>No workflow runs.</p>");}
    else if(act==="issues"){const d=await api("/repos/"+repo+"/issues?per_page=30&state=open");view.innerHTML=`<h2>${esc(repo)} — Issues</h2>`+(d.filter(i=>!i.pull_request).map(i=>listCard("#"+i.number+" "+i.title,i.html_url,i.state+" · "+i.user.login)).join("")||"<p>No open issues.</p>");}
    else if(act==="prs"){const d=await api("/repos/"+repo+"/pulls?per_page=30&state=open");view.innerHTML=`<h2>${esc(repo)} — Pull requests</h2>`+(d.map(i=>listCard("#"+i.number+" "+i.title,i.html_url,i.state+" · "+i.user.login)).join("")||"<p>No open pull requests.</p>");}
    setStatus("Loaded.");
  }catch(err){setStatus(err.message);}
};
document.addEventListener("click",async e=>{
  const b=e.target.closest("[data-run]");if(!b)return;
  try{await api(`/repos/${b.dataset.repo}/actions/runs/${b.dataset.id}/${b.dataset.run}`,{method:"POST"});setStatus(b.dataset.run==="rerun"?"Re-run requested.":"Cancel requested.");}
  catch(err){setStatus(err.message+" (your token may need Actions write permission)");}
});
view.onclick=repoAction;
(async()=>{if(token()){try{me=await api("/user");}catch{sessionStorage.removeItem("gr_token");me=null;}}renderAccount();show(me?"repos":"search");})();
async function openFiles(repo,path){
  setStatus("Loading files…");
  const d=await api("/repos/"+repo+"/contents/"+path.split("/").map(encodeURIComponent).join("/"));
  if(!Array.isArray(d)){ // a file: show it readable in the app
    let text="";
    if(d.encoding==="base64"&&d.content){try{text=new TextDecoder().decode(Uint8Array.from(atob(d.content.replace(/\n/g,"")),c=>c.charCodeAt(0)));}catch{text="";}}
    view.innerHTML=`<h2>${esc(repo)} / ${esc(d.path)}</h2><div class="card"><pre style="white-space:pre-wrap;word-break:break-word;margin:0">${esc(text||"This file cannot be shown as text here.")}</pre></div><div class="row"><button data-files-back="${esc(repo)}" data-path="${esc(path.split("/").slice(0,-1).join("/"))}">Back to files</button><a href="${esc(d.html_url)}" target="_blank" rel="noopener"><button class="alt" type="button">Open on GitHub</button></a></div>`;
    setStatus("File opened.");return;
  }
  const sorted=[...d].sort((a,b)=>(a.type===b.type?a.name.localeCompare(b.name):a.type==="dir"?-1:1));
  view.innerHTML=`<h2>${esc(repo)}${path?" / "+esc(path):""} — Files</h2>`+(sorted.map(f=>`<div class="card"><div class="name">${f.type==="dir"?"Folder: ":""}${esc(f.name)}</div><div class="row"><button data-files-open="${esc(repo)}" data-path="${esc(f.path)}">${f.type==="dir"?"Open folder":"Open readable"}</button></div></div>`).join("")||"<p>Empty.</p>")
    +(path?`<div class="row"><button data-files-back="${esc(repo)}" data-path="${esc(path.split("/").slice(0,-1).join("/"))}">Back</button></div>`:"");
  setStatus(sorted.length+" entries. Tap a file name to read it here.");
}
document.addEventListener("click",async e=>{
  const open=e.target.closest("[data-files-open]");const back=e.target.closest("[data-files-back]");
  const b=open||back;if(!b)return;
  try{await openFiles(open?open.dataset.filesOpen:back.dataset.filesBack,b.dataset.path);}catch(err){setStatus(err.message);}
});
