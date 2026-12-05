/* ============ detail ============ */
function screenDetail(id){
  const b=BOOKS[id];
  return `<div class="topline" style="padding:calc(env(safe-area-inset-top) + 8px) 0 6px"><button class="iconbtn" onclick="backToTab()">${I.back()}</button><span class="grow"></span>
    <button class="iconbtn" onclick="bookSheet(${b.id})">${I.more()}</button></div>
    <div class="detail-hero"><div class="cover ${b.g}" style="width:104px"><span class="sheen"></span><span class="ct">${esc(b.t)}</span></div>
      <div class="detail-meta"><h1>${esc(b.t)}</h1><div class="au">${esc(b.a)} · ${esc(b.src)}</div>
        <div class="tagrow">${b.tags.map(t=>`<span class="tag">${esc(t)}</span>`).join("")}</div>
        <div class="tiny muted">${b.word} · ${b.ch} · ${b.pct}%</div>
        <div class="bar" style="margin-top:2px"><i style="width:${b.pct}%"></i></div></div></div>
    <div class="detail-actions"><button class="btn" style="flex:2" onclick="openReader(${b.id})">${b.pct===0?"开始阅读":"继续阅读"}</button>
      <button class="btn ghost" onclick="ACT.source(${b.id})">换源</button></div>
    <div class="sectionhead"><h2>简介</h2><button class="link" onclick="toast('已展开完整简介')">展开</button></div>
    <div class="intro">${esc(b.intro)}</div>
    <div class="sectionhead"><h2>目录</h2><button class="link" onclick="openReader(${b.id});openToc()">共 12 章 ${I.chev()}</button></div>
    <div class="card toclist" style="padding:2px 14px">${CHAPTERS.slice(0,4).map((c,i)=>`<button class="kv" onclick="openReader(${b.id},${i})"><span class="tiny muted" style="width:20px">${String(i+1).padStart(2,"0")}</span><span class="txt"><b style="font-weight:500">${esc(c.replace(/^第.章 /,""))}</b></span>${i===0?'<span class="pill">在读</span>':''}</button>`).join("")}</div>
    <div class="toast-note">详情页数据与目录为演示内容</div>`;
}
/* ============ reader ============ */
function applyReaderStyle(){
  const [bg,ink,muted]=BG[S.reader.bg];
  const r=$("#reader");
  r.style.setProperty("--r-bg",bg);r.style.setProperty("--r-ink",ink);r.style.setProperty("--r-muted",muted);
  r.style.setProperty("--r-size",S.reader.size+"px");r.style.setProperty("--r-lh",S.reader.lh);
  r.style.setProperty("--r-accent",S.theme==="dark"?"#4ecf93":"#12a05e");
  r.style.setProperty("--r-font",S.reader.font==="serif"?'"Songti SC","Noto Serif SC",serif':"system-ui,-apple-system,\"PingFang SC\",sans-serif");
  r.style.setProperty("--r-track",S.reader.bg==="夜间"?"rgba(255,255,255,.22)":"rgba(0,0,0,.16)");
}
function renderPage(){
  const b=BOOKS[S.reader.bookId],ch=S.reader.ch,page=S.reader.page;
  const start=page*4, paras=PROSE.slice(start,start+4);
  $("#rBody").innerHTML=`<div class="r-head"><span>${esc(CHAPTERS[ch])}</span><span>${page+1}/2</span></div>`+paras.map(p=>`<p>${esc(p)}</p>`).join("");
  $("#rBook").textContent=b.t;
  $("#rChap").textContent=CHAPTERS[ch];
  $("#rFootL").textContent=b.t;
  $("#rFootR").textContent=`${ch+1}/${CHAPTERS.length}`;
  const pct=Math.round(((ch+page/2)/CHAPTERS.length)*100);
  $("#rPct").textContent=pct+"%";$("#rPageNo").textContent=`${ch*2+page+1}/${CHAPTERS.length*2}`;
  const rg=$("#rRange");rg.value=pct;rg.style.setProperty("--fill",pct+"%");
}
function openReader(id,ch){
  S.reader.bookId=id??S.reader.bookId;
  if(ch!==undefined){S.reader.ch=ch;S.reader.page=0}
  applyReaderStyle();renderPage();
  $("#reader").classList.add("on");
  document.body.style.overflow="hidden";
}
function closeReader(){
  $("#reader").classList.remove("on","ui");
  document.body.style.overflow="";
  S.reader.ui=false;
}
function toggleUI(){S.reader.ui=!S.reader.ui;$("#reader").classList.toggle("ui",S.reader.ui)}
function turn(d){
  if(d<0){if(S.reader.page>0){S.reader.page--;}else if(S.reader.ch>0){S.reader.ch--;S.reader.page=1}else{toast("已经是第一页")}}
  else{if(S.reader.page<1){S.reader.page++}else if(S.reader.ch<CHAPTERS.length-1){S.reader.ch++;S.reader.page=0}else{toast("已经是最后一页")}}
  renderPage();
}
function prevChapter(){S.reader.ch=Math.max(0,S.reader.ch-1);S.reader.page=0;renderPage()}
function nextChapter(){S.reader.ch=Math.min(CHAPTERS.length-1,S.reader.ch+1);S.reader.page=0;renderPage()}
function seek(v){const total=CHAPTERS.length*2;const n=Math.round(total*v/100);S.reader.ch=Math.min(CHAPTERS.length-1,Math.floor(n/2));S.reader.page=n%2;renderPage()}
function cycleTheme(){
  const order=Object.keys(BG);const i=order.indexOf(S.reader.bg);
  S.reader.bg=order[(i+1)%order.length];applyReaderStyle();
  toast("背景："+S.reader.bg);
}
function openToc(){
  const tabs=`<div class="seg" style="margin:4px 0 10px;display:inline-flex"><button class="on">目录</button><button onclick="toast('书签页签（演示）')">书签</button><button onclick="toast('笔记页签（演示）')">笔记</button></div>`;
  const items=CHAPTERS.map((c,i)=>({k:"ch:"+i,label:c,sub:i===S.reader.ch?"当前章节":"",cur:i===S.reader.ch}));
  $("#sheetTitle").textContent="目录";$("#sheetSub").textContent=`共 ${CHAPTERS.length} 章 · 正序`;
  $("#sheetBody").innerHTML=tabs+`<div id="tocList" style="max-height:46dvh;overflow:auto;margin:0 -4px">`+items.map(it=>`<button class="opt" onclick="jumpChapter(${it.k.split(":")[1]})"><span class="txt"><b style="${it.cur?'color:var(--green-ink)':''}">${esc(it.label)}</b></span>${it.cur?'<span class="pill">在读</span>':''}</button>`).join("")+`</div>`;
  $("#sheet").querySelector(".foot").innerHTML=`<button class="ghostbtn" onclick="closeLayers()">关闭</button>`;
  $("#mask").classList.add("on");$("#sheet").classList.add("on");
  const cur=$("#tocList").querySelector(".opt .pill");
  if(cur)cur.closest(".opt").scrollIntoView({block:"center"});
}
function jumpChapter(i){S.reader.ch=i;S.reader.page=0;renderPage();closeLayers();S.reader.ui=false;$("#reader").classList.remove("ui")}
function openReadSettings(){
  const bgs=Object.keys(BG);
  const html=`
    <div class="r-set"><span class="lab">字号</span><input type="range" min="14" max="24" step="1" value="${S.reader.size}" oninput="S.reader.size=+this.value;applyReaderStyle();this.nextElementSibling.textContent=this.value"><span class="val">${S.reader.size}</span></div>
    <div class="r-set"><span class="lab">行距</span><input type="range" min="1.4" max="2.4" step="0.05" value="${S.reader.lh}" oninput="S.reader.lh=+this.value;applyReaderStyle();this.nextElementSibling.textContent=(+this.value).toFixed(2)"><span class="val">${S.reader.lh.toFixed(2)}</span></div>
    <div class="r-set" style="align-items:flex-start"><span class="lab" style="padding-top:8px">背景</span><div class="bgopts">${bgs.map(k=>`<button class="bgopt ${S.reader.bg===k?'on':''}" style="background:${BG[k][0]};color:${BG[k][1]}" onclick="S.reader.bg='${k}';applyReaderStyle();closeLayers();openReadSettings()">${k}</button>`).join("")}</div></div>
    <div class="r-set"><span class="lab">字体</span><div class="seg" style="display:inline-flex"><button class="${S.reader.font==="system"?"on":""}" onclick="S.reader.font='system';applyReaderStyle();closeLayers();openReadSettings()">系统</button><button class="${S.reader.font==="serif"?"on":""}" onclick="S.reader.font='serif';applyReaderStyle();closeLayers();openReadSettings()">宋体</button></div></div>
    <div class="r-set"><span class="lab">翻页</span><div class="seg" style="display:inline-flex"><button class="on">覆盖</button><button onclick="toast('切换翻页动画')">仿真</button><button onclick="toast('切换翻页动画')">滚动</button></div></div>
    <button class="btn ghost block" style="margin-top:12px" onclick="closeLayers();toast('打开全部阅读设置（6 组）')">全部设置</button>`;
  sheet("阅读设置","改动即时预览",[],{html,foot:`<button class="ghostbtn" onclick="closeLayers()">完成</button>`});
}
function openReaderMore(){
  sheet("更多","按原版 4 组归类，常用项前置",[
    {head:"在线"},
    {k:"source:"+S.reader.bookId,label:"换源",sub:"匹配 3 个书源"},
    {k:"refresh",label:"刷新本章"},
    {k:"cache",label:"缓存本章"},
    {head:"文本"},
    {k:"txt-toc",label:"TXT 目录规则"},
    {k:"charset",label:"设置编码"},
    {k:"replace",label:"替换净化",sub:"已启用 12 条规则"},
    {k:"review",label:"正文校对"},
    {head:"本地"},
    {k:"bookmark",label:"添加书签"},
    {k:"edit",label:"编辑正文"},
    {k:"set",label:"阅读设置"},
    {head:"其它"},
    {k:"log",label:"日志"},
    {k:"help",label:"帮助"}
  ]);
}
/* ============ book sheet & add ============ */
function bookSheet(id){
  const b=BOOKS[id];
  sheet(b.t,b.a+" · "+b.ch,[
    {k:"read:"+id,label:"继续阅读"},
    {k:"detail:"+id,label:"书籍详情"},
    {k:"toc:"+id,label:"目录",sub:"共 12 章"},
    {k:"update:"+id,label:"更新目录"},
    {k:"cache:"+id,label:"缓存全部"},
    {k:"remove:"+id,label:"移出书架",danger:true}
  ]);
}
function openAdd(){
  sheet("添加内容","选择来源",[
    {k:"addSearch",label:"搜索书籍",sub:"全部书源"},
    {k:"addSource",label:"通过书源发现"},
    {k:"addLocal",label:"导入本地文件",sub:"TXT / EPUB"},
    {k:"addUrl",label:"添加网络书籍",sub:"输入 URL"}
  ]);
}
/* ============ misc ============ */
function openSearch(){switchTab("disc");setTimeout(()=>$("#dq")?.focus(),120)}
function backToTab(){S.view="tab";render();window.scrollTo({top:0})}
function render(){
  const app=$("#app");
  document.body.classList.toggle("dark",S.theme==="dark");
  $("#top").innerHTML=header();
  $("#nav").innerHTML=TABS.map(([k,l])=>`<button class="${S.tab===k&&S.view!=="detail"?"on":""}" onclick="switchTab('${k}')">${I[k]()}${l}</button>`).join("");
  $("#top").classList.toggle("hide",S.view==="detail");
  if(S.view==="detail"){$("#content").innerHTML=screenDetail(S.detailId);$("#fab").classList.add("hide");$("#nav").classList.add("hide");return}
  $("#nav").classList.remove("hide");
  $("#fab").classList.toggle("hide",!(S.tab==="shelf"||S.tab==="subs"));
  $("#content").innerHTML=S.tab==="shelf"?screenShelf():S.tab==="disc"?screenDisc():S.tab==="subs"?screenSubs():screenMe();
  if(S.tab==="shelf"&&S.shelf.state==="ok")renderBooks();
  if(S.tab==="disc")renderDiscResults();
}
function openDetail(id){S.view="detail";S.detailId=id;render();window.scrollTo({top:0})}
/* 长按书籍打开上下文菜单（触屏与鼠标一致） */
let lpTimer=null,lpFired=false;
function clearLP(){clearTimeout(lpTimer);lpTimer=null}
document.addEventListener("pointerdown",e=>{
  const el=e.target.closest(".book,.lrow");
  if(!el||el.dataset.id===undefined)return;
  clearLP();
  lpTimer=setTimeout(()=>{lpFired=true;bookSheet(+el.dataset.id);if(navigator.vibrate)navigator.vibrate(8)},480);
});
["pointerup","pointercancel","pointermove"].forEach(t=>document.addEventListener(t,clearLP));
document.addEventListener("click",e=>{if(lpFired){e.stopPropagation();e.preventDefault();lpFired=false}},true);
/* Escape 关闭弹层 / 阅读器 */
document.addEventListener("keydown",e=>{
  if(e.key==="Escape"){
    if($("#dlg").classList.contains("on")||$("#sheet").classList.contains("on")){closeLayers();return}
    if($("#reader").classList.contains("on")){if(S.reader.ui){toggleUI()}else{closeReader()}}
  }
  if((e.metaKey||e.ctrlKey)&&e.key.toLowerCase()==="k"){e.preventDefault();openSearch()}
  if(e.key==="/"&&document.activeElement.tagName!=="INPUT"){e.preventDefault();openSearch()}
});
/* 阅读器横滑翻页 */
(function(){
  let x0=null,y0=null;
  const page=$(".r-page");
  page.addEventListener("touchstart",e=>{x0=e.touches[0].clientX;y0=e.touches[0].clientY},{passive:true});
  page.addEventListener("touchend",e=>{
    if(x0===null)return;
    const dx=e.changedTouches[0].clientX-x0, dy=e.changedTouches[0].clientY-y0;
    if(Math.abs(dx)>52&&Math.abs(dx)>Math.abs(dy)*1.4){turn(dx<0?1:-1)}
    x0=null;y0=null;
  },{passive:true});
})();
window.addEventListener("scroll",()=>{$("#top").classList.toggle("scrolled",window.scrollY>4)});
window.addEventListener("popstate",()=>{if($("#reader").classList.contains("on"))closeReader()});
render();
