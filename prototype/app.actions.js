/* ============ actions ============ */
const ACT={
  detail:id=>{const b=BOOKS[+id];openDetail(+id)},
  read:id=>openReader(+id),
  more:id=>bookSheet(+id),
  add:()=>openAdd(),
  layout:()=>toggleLayout(),
  sort:()=>sheet("排序","按最近阅读优先",[{k:"sort:time",label:"最近阅读",sub:"当前"},{k:"sort:name",label:"书名"},{k:"sort:progress",label:"阅读进度"}]),
  filter:()=>sheet("筛选","只显示符合条件的书籍",[{k:"f:全部",label:"全部"},{k:"f:在读",label:"在读"},{k:"f:未读",label:"未读"},{k:"f:完结",label:"已完成"}]),
  group:()=>sheet("分组管理","长按分组可编辑（原型仅演示）",[{k:"g:全部",label:"全部书籍",sub:"8 本"},{k:"g:悬疑",label:"悬疑",sub:"2 本"},{k:"g:科幻",label:"科幻",sub:"2 本"},{k:"g:玄幻",label:"玄幻",sub:"1 本"},{k:"g:志怪",label:"志怪",sub:"2 本"}]),
  batch:()=>sheet("批量管理","选择书籍后进行移动、删除或导出",[{k:"batch:move",label:"移动到分组"},{k:"batch:export",label:"导出书架"},{k:"batch:del",label:"移出书架",danger:true}]),
  manage:()=>sheet("书架管理","整理收藏与阅读数据",[{k:"manage:group",label:"分组管理"},{k:"manage:update",label:"更新全部目录"},{k:"manage:export",label:"导出书架"},{k:"manage:import",label:"导入书架"},{k:"manage:log",label:"查看日志"}]),
  remove:id=>confirmDlg("移出书架","《"+BOOKS[+id].t+"》将从书架移除，阅读进度会保留。","移出",()=>toast("已移出书架（演示）")),
  toc:id=>{openToc()},
  update:id=>toast("已加入目录更新队列"),
  cache:id=>toast("已加入缓存队列"),
  source:id=>sheet("换源","共匹配到 3 个可用书源",[{k:"src:0",label:"起点中文网",sub:"更新至第 128 章 · 延迟 120ms"},{k:"src:1",label:"笔趣阁",sub:"更新至第 127 章 · 广告较多"},{k:"src:2",label:"番茉小说",sub:"更新至第 126 章"}]),
  scope:()=>sheet("搜索范围","选择参与搜索的书源",[{k:"scope:全部书源",label:"全部书源",sub:"共 128 个"},{k:"scope:已启用书源",label:"已启用书源",sub:"共 46 个"},{k:"scope:指定书源",label:"指定书源"}]),
  cat:()=>toast("分类页为演示占位"),
  tab:t=>{switchTab(t)},
  theme:()=>toggleTheme(),
  addSearch:()=>{switchTab("disc")},
  addSource:()=>{switchTab("disc");toast("进入书源发现")},
  addLocal:()=>toast("打开系统文件选择器"),
  addUrl:()=>sheet("添加网络书籍","输入书籍地址或书源 URL",[],{html:`<input class="search" style="width:100%;margin:6px 0 12px" placeholder="https://"><button class="btn block" onclick="closeLayers();toast('已解析链接（演示）')">解析</button>`}),
  state:s=>{S.shelf.state=s;closeLayers();render()},
  reset:()=>{S.shelf.state="ok";S.shelf.group="全部";S.shelf.filter="全部";S.shelf.q="";closeLayers();render();toast("已恢复默认状态")},
  service:()=>toast("服务已切换（演示）"),
  copy:()=>toast("地址已复制"),
  readerSet:k=>{S.reader[k]=+S.reader[k]?S.reader[k]:S.reader[k];toast("已切换")}
};
function run(key){
  const [a,arg]=key.split(":");
  if(a==="f"){S.shelf.filter=arg;closeLayers();render();return}
  if(a==="g"){S.shelf.group=arg;closeLayers();render();return}
  if(a==="sort"){closeLayers();toast("排序：" + arg);return}
  if(a==="scope"){S.disc.scope=arg;closeLayers();render();return}
  if(a==="src"){closeLayers();toast("已切换书源，正在重新加载章节");return}
  if(a==="batch"||a==="manage"){closeLayers();toast("演示：批量操作");return}
  (ACT[a]||(()=>toast("演示："+a)))(arg);
}
/* ============ shell ============ */
const TABS=[["shelf","书架"],["disc","发现"],["subs","订阅"],["me","我的"]];
function renderNav(){
  $("#nav").innerHTML=TABS.map(([k,l])=>`<button class="${S.tab===k?'on':''}" onclick="switchTab('${k}')" aria-label="${l}">${I[k]()}${l}</button>`).join("");
}
function switchTab(t){
  if(S.view==="detail"){
    S.view="tab";
    if(t===S.tab){render();window.scrollTo({top:0});return}
  }
  if(t===S.tab){window.scrollTo({top:0,behavior:"smooth"});return}
  S.scroll[S.tab]=window.scrollY;
  S.tab=t;render();
  requestAnimationFrame(()=>window.scrollTo({top:S.scroll[t]||0}));
}
function toggleTheme(){
  S.theme=S.theme==="light"?"dark":"light";
  localStorage.setItem("neo.theme",S.theme);
  document.body.classList.toggle("dark",S.theme==="dark");
  render();toast(S.theme==="dark"?"已切换深色模式":"已切换浅色模式");
}
function toggleLayout(){
  S.shelf.layout=S.shelf.layout==="grid"?"list":"grid";
  localStorage.setItem("neo.layout",S.shelf.layout);render();
}
/* ============ header ============ */
function header(){
  if(S.tab==="shelf"){
    return `<div class="topline"><div class="brand">Legado <i>Neo</i></div><span class="grow"></span>
      <button class="iconbtn" onclick="openSearch()" aria-label="搜索">${I.search()}</button>
      <button class="iconbtn" onclick="ACT.manage()" aria-label="更多">${I.more()}</button></div>
      <label class="search">${I.search()}<input id="q" placeholder="搜索书架、作者或标签" value="${esc(S.shelf.q)}" oninput="S.shelf.q=this.value;renderBooks()"><span class="kbd">⌘K</span></label>`;
  }
  if(S.tab==="disc"){
    return `<div class="topline"><div class="top-title">发现</div>
      <button class="iconbtn" onclick="ACT.scope()" aria-label="搜索范围">${I.search()}</button>
      <button class="iconbtn" onclick="toggleTheme()" aria-label="主题">${S.theme==="dark"?I.sun():I.moon()}</button></div>
      <label class="search">${I.search()}<input id="dq" placeholder="书名、作者或关键词" value="${esc(S.disc.q)}" oninput="S.disc.q=this.value;renderDiscResults()"></label>`;
  }
  if(S.tab==="subs"){
    return `<div class="topline"><div class="top-title">订阅</div>
      <button class="iconbtn" onclick="sheet('订阅管理','管理 RSS 与规则订阅',[{k:'sub:add',label:'添加订阅源'},{k:'sub:import',label:'导入 OPML'},{k:'sub:update',label:'更新全部'}])" aria-label="订阅管理">${I.more()}</button>
      <button class="iconbtn" onclick="toggleTheme()" aria-label="主题">${S.theme==="dark"?I.sun():I.moon()}</button></div>`;
  }
  return `<div class="topline"><div class="top-title">我的</div>
    <button class="iconbtn" onclick="sheet('自定义我的','控制首页显示的项目（对应 myMore）',[{k:'custom:read',label:'阅读记录'},{k:'custom:source',label:'书源管理'},{k:'custom:task',label:'自动任务'}])" aria-label="自定义">${I.more()}</button>
    <button class="iconbtn" onclick="toggleTheme()" aria-label="主题">${S.theme==="dark"?I.sun():I.moon()}</button></div>`;
}
/* ============ shelf ============ */
function filtered(){
  let a=BOOKS.slice();
  if(S.shelf.filter==="在读")a=a.filter(b=>b.pct>0&&b.pct<100);
  if(S.shelf.filter==="未读")a=a.filter(b=>b.pct===0);
  if(S.shelf.filter==="完结")a=a.filter(b=>b.pct===100);
  if(S.shelf.group!=="全部")a=a.filter(b=>b.group===S.shelf.group);
  const q=S.shelf.q.trim().toLowerCase();
  if(q)a=a.filter(b=>(b.t+b.a+b.group+b.tags.join("")).toLowerCase().includes(q));
  return a;
}
function coverHTML(b){
  return `<div class="cover ${b.g}"><span class="sheen"></span><span class="ca">${esc(b.a)} 著</span><span class="ct">${esc(b.t)}</span>${b.pct===100?'<span class="badge">已读完</span>':b.pct===0?'<span class="badge">未读</span>':''}</div>`;
}
function bookCard(b){
  return `<button class="book" data-id="${b.id}" onclick="openReader(${b.id})" oncontextmenu="event.preventDefault();bookSheet(${b.id})">
    ${coverHTML(b)}<div class="bt">${esc(b.t)}</div><div class="bm">${esc(b.a)} · ${b.pct}%</div>
    <div class="bar"><i style="width:${b.pct}%"></i></div></button>`;
}
function bookRow(b){
  return `<button class="lrow" data-id="${b.id}" onclick="openReader(${b.id})" oncontextmenu="event.preventDefault();bookSheet(${b.id})">
    <div class="cover ${b.g}"><span class="sheen"></span><span class="ca">${esc(b.a)} 著</span><span class="ct">${esc(b.t)}</span></div>
    <div class="info"><div class="row" style="gap:6px"><b style="font-size:14px">${esc(b.t)}</b><span class="pill gray">${b.group}</span></div>
      <div class="tiny muted" style="margin-top:3px">${esc(b.a)} · ${b.ch}</div>
      <div class="row" style="gap:8px;margin-top:8px"><div class="bar" style="flex:1;margin:0"><i style="width:${b.pct}%"></i></div><span class="tiny muted">${b.pct}%</span></div></div>
    <span class="chev">${I.chev()}</span></button>`;
}
function renderBooks(){
  const el=$("#bookArea");if(!el)return;
  const arr=filtered();
  if(!arr.length){el.innerHTML=`<div class="empty"><div class="ico">${I.shelf()}</div><b>这里还没有内容</b><p>换个筛选条件，或添加一本新书</p><button class="btn ghost sm" onclick="ACT.reset()">清除筛选</button></div>`;return}
  el.innerHTML=S.shelf.layout==="grid"?`<div class="grid">${arr.map(bookCard).join("")}</div>`:`<div class="list">${arr.map(bookRow).join("")}</div>`;
}
function shelfState(){
  if(S.shelf.state==="loading"){
    return `<div class="stats sk" style="height:62px;border:0"></div>
      <div class="grid" style="margin-top:18px">${[0,1,2,3,4,5].map(()=>`<div><div class="sk" style="aspect-ratio:3/4.15;border-radius:14px"></div><div class="sk" style="height:12px;border-radius:4px;margin-top:9px"></div><div class="sk" style="height:10px;width:60%;border-radius:4px;margin-top:6px"></div></div>`).join("")}</div>`;
  }
  if(S.shelf.state==="error"){
    return `<div class="empty"><div class="ico">${I.cloud()}</div><b>书架加载失败</b><p>数据库读取超时，筛选与分组已保留</p><button class="btn sm" onclick="ACT.state('ok')">重试</button></div>`;
  }
  if(S.shelf.state==="empty"){
    return `<div class="empty"><div class="ico">${I.shelf()}</div><b>书架是空的</b><p>从书源搜索，或导入本地 TXT / EPUB</p><button class="btn sm" onclick="openAdd()">添加第一本书</button></div>`;
  }
  return `<div class="stats">
      <div class="stat"><b>${BOOKS.length}</b><span>全部藏书</span></div>
      <div class="stat"><b>${BOOKS.filter(b=>b.pct>0&&b.pct<100).length}</b><span>正在阅读</span></div>
      <div class="stat"><b>4.2h</b><span>本周阅读</span></div>
    </div>
    <div class="toolbar"><span>${S.shelf.group==="全部"?"全部书籍":S.shelf.group} · ${filtered().length} 本</span>
      <div class="seg"><button class="${S.shelf.layout==="grid"?"on":""}" onclick="S.shelf.layout='grid';localStorage.setItem('neo.layout','grid');render()">网格</button>
      <button class="${S.shelf.layout==="list"?"on":""}" onclick="S.shelf.layout='list';localStorage.setItem('neo.layout','list');render()">列表</button></div></div>
    <div id="bookArea"></div>`;
}
function screenShelf(){
  return `
  <div class="chips" style="margin-top:6px">${["全部","悬疑","科幻","玄幻","志怪","完结"].map(g=>`<button class="chip ${S.shelf.group===g?'on':''}" onclick="S.shelf.group='${g}';render()">${g==="全部"?"全部书籍":g}</button>`).join("")}<button class="chip ghost" onclick="ACT.group()">分组管理</button></div>
  <div class="chips" style="margin-top:10px">${["全部","在读","未读","完结"].map(f=>`<button class="chip ${S.shelf.filter===f?'on':''}" onclick="S.shelf.filter='${f}';render()">${f==="完结"?"已完成":f}</button>`).join("")}<span class="grow"></span><button class="chip ghost" onclick="ACT.sort()">排序</button></div>
  ${shelfState()}`;
}
/* ============ discover ============ */
function discResults(){
  const q=S.disc.q.trim().toLowerCase();
  let a=BOOKS.slice();
  if(S.disc.cat!=="全部")a=a.filter(b=>b.group===S.disc.cat||b.tags.includes(S.disc.cat));
  if(q)a=a.filter(b=>(b.t+b.a+b.tags.join("")).toLowerCase().includes(q));
  return a;
}
function renderDiscResults(){
  const el=$("#discArea");if(!el)return;
  const a=discResults();
  if(!a.length){el.innerHTML=`<div class="empty"><div class="ico">${I.search()}</div><b>没有找到结果</b><p>换个关键词，或调整搜索范围（当前：${esc(S.disc.scope)}）</p><button class="btn ghost sm" onclick="ACT.scope()">调整范围</button></div>`;return}
  el.innerHTML=`<div class="list">${a.map(b=>`<button class="lrow" onclick="openDetail(${b.id})">
    <div class="cover ${b.g} mini" style="width:58px"><span class="sheen"></span><span class="mark">${esc(b.t.slice(0,1))}</span></div>
    <div class="info"><div class="row" style="gap:6px"><b style="font-size:14px">${esc(b.t)}</b><span class="pill gray">${esc(b.src)}</span></div>
      <div class="tiny muted" style="margin-top:3px">${esc(b.a)} · ${b.word} · ${b.ch}</div>
      <div class="tiny muted" style="margin-top:6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(b.intro.split("\n")[0])}</div></div>
    <span class="chev">${I.chev()}</span></button>`).join("")}</div>`;
}
function screenDisc(){
  return `<div class="chips" style="margin-top:6px">${["全部书源","已启用书源","指定书源"].map(s=>`<button class="chip ${S.disc.scope===s?'on':''}" onclick="S.disc.scope='${s}';render()">${s}</button>`).join("")}
    <button class="chip ghost" onclick="ACT.scope()">高级</button></div>
    <div class="sectionhead"><h2>分类</h2><button class="link" onclick="toast('全部分类（演示）')">全部 ${I.chev()}</button></div>
    <div class="chips">${["全部","玄幻","都市","科幻","悬疑","历史","志怪"].map(c=>`<button class="chip ${S.disc.cat===c?'on':''}" onclick="S.disc.cat='${c}';render()">${c}</button>`).join("")}</div>
    <div class="sectionhead"><h2>${S.disc.q?"搜索结果":"书源推荐"}</h2><span class="tiny muted">${discResults().length} 本</span></div>
    <div id="discArea"></div>`;
}
/* ============ subs ============ */
function screenSubs(){
  const SUBS=[["少数派","效率工具与数字生活","12 分钟前",3],["阮一峰的网络日志","科技与编程","今天 09:20",2],["阅读与写作","书评与创作","昨天",1],["城市观察","城市与建筑","3 天前",0]];
  const list=S.subs.filter==="未读"?SUBS.filter(s=>s[3]>0):SUBS;
  return `<div class="stats"><div class="stat"><b>18</b><span>订阅源</span></div><div class="stat"><b>6</b><span>未读文章</span></div><div class="stat"><b>3</b><span>今日更新</span></div></div>
    <div class="chips" style="margin-top:14px">${["全部","未读","分组"].map(f=>`<button class="chip ${S.subs.filter===f?'on':''}" onclick="S.subs.filter='${f}';render()">${f}</button>`).join("")}</div>
    <div class="sectionhead"><h2>订阅动态</h2><button class="link" onclick="sheet('订阅管理','RSS 与规则订阅',[{k:'sub:add',label:'添加订阅源'},{k:'sub:sort',label:'排序'},{k:'sub:record',label:'阅读记录'}])">管理 ${I.chev()}</button></div>
    <div class="list">${list.map(([name,desc,time,unread])=>`<button class="lrow" onclick="openSubArticles('${esc(name)}')">
      <div class="avatar">${esc(name.slice(0,1))}</div>
      <div class="info"><div class="row"><b style="font-size:14px">${esc(name)}</b><span class="grow"></span>${unread?`<span class="pill">${unread} 未读</span>`:''}</div>
        <div class="tiny muted" style="margin-top:3px">${esc(desc)}</div>
        <div class="tiny muted" style="margin-top:6px">更新于 ${time}</div></div></button>`).join("")}</div>`;
}
function openSubArticles(name){
  sheet(name,"最近 3 篇文章",[
    {k:"art:1",label:"为什么我们还在用 RSS",sub:"10 分钟前 · 未读"},
    {k:"art:2",label:"阅读器的十年：从本地到云端",sub:"昨天"},
    {k:"art:3",label:"订阅源维护清单",sub:"3 天前"}
  ]);
}
/* ============ me ============ */
function row(icon,title,sub,key){return `<button class="kv" onclick="${key?`run('${key}')`:'toast(\'演示\')'}"><span class="ico">${icon}</span><span class="txt"><b>${title}</b>${sub?`<small>${sub}</small>`:''}</span><span class="chev">${I.chev()}</span></button>`}
function screenMe(){
  return `<div class="card" style="margin-top:6px"><div class="row">
      <div class="avatar" style="width:50px;height:50px;font-size:19px">N</div>
      <div class="txt" style="flex:1"><b style="font-size:16px">阅读者</b><div class="tiny muted">Legado Neo · 0.3 原型</div></div>
      <span class="pill">本地优先</span></div></div>
    <div class="sectionhead"><h2>阅读与数据</h2></div>
    <div class="card" style="padding:2px 14px">
      ${row(I.book(),"阅读记录","按书籍查看阅读时长与进度","rec:read")}
      ${row(I.brush(),"书签与笔记","书签、高亮与批注","rec:note")}
      ${row(I.dl(),"下载与缓存","6 个任务 · 已用 128 MB","rec:cache")}
    </div>
    <div class="sectionhead"><h2>书源与规则</h2></div>
    <div class="card" style="padding:2px 14px">
      ${row(I.cloud(),"书源管理","128 个书源 · 46 个启用","src:manage")}
      ${row(I.rule(),"替换净化与目录规则","规则分组与生效范围","rule:list")}
      ${row(I.book(),"字典与高亮","查词、划线与样式","dict:list")}
    </div>
    <div class="sectionhead"><h2>自动化与服务</h2></div>
    <div class="card" style="padding:2px 14px">
      ${row(I.task(),"自动任务","3 个任务 · 最近运行 2 小时前","task:list")}
      <div class="kv"><span class="ico">${I.service()}</span><span class="txt"><b>Web 服务</b><small>未启动 · 默认端口 1122</small></span><button class="btn sm ghost" onclick="event.stopPropagation();toast('已复制 http://127.0.0.1:1122')">复制</button></div>
      <div class="kv"><span class="ico">${I.service()}</span><span class="txt"><b>MCP 服务</b><small>未启动 · 供外部工具调用</small></span><button class="btn sm ghost" onclick="event.stopPropagation();toast('演示：启动服务')">启动</button></div>
    </div>
    <div class="sectionhead"><h2>外观与设置</h2></div>
    <div class="card" style="padding:2px 14px">
      ${row(I.brush(),"阅读设置","字体、翻页、背景与朗读","set:read")}
      ${row(I.moon(),"主题外观",S.theme==="dark"?"深色 · 跟随系统":"浅色 · 跟随系统","set:theme")}
      ${row(I.rule(),"底栏与导航","外观、顺序与显示项","set:bar")}
      ${row(I.info(),"关于与更新","版本 0.3 · 更新日志与许可","set:about")}
    </div>
    <div class="sectionhead"><h2>原型状态预览</h2><span class="tiny muted">仅原型</span></div>
    <div class="card" style="display:flex;gap:8px;flex-wrap:wrap">
      <button class="btn ghost sm" onclick="S.shelf.state='loading';switchTab('shelf');render()">加载中</button>
      <button class="btn ghost sm" onclick="S.shelf.state='empty';switchTab('shelf');render()">空书架</button>
      <button class="btn ghost sm" onclick="S.shelf.state='error';switchTab('shelf');render()">加载失败</button>
      <button class="btn ghost sm" onclick="ACT.reset()">恢复</button>
    </div>
    <div class="toast-note">原型数据均为演示；不连接数据库、网络与真实书源</div>`;
}
