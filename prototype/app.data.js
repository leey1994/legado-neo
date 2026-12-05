/* ============ data ============ */
const BOOKS=[
 {id:0,t:"雾锁长街",a:"沈砚",group:"悬疑",pct:42,ch:"第 128 章",word:"86 万字",src:"起点中文网",g:"g1",
  intro:"子夜雨停，长街尽头那扇门第一次打开。\n\n一本受潮的册子、一段被抹去的旧案、一个不该出现在名单上的名字——十年之后，所有线索重新汇到这条街上。",
  tags:["悬疑","群像","年代"]},
 {id:1,t:"星陨纪年",a:"白露行舟",group:"科幻",pct:86,ch:"第 412 章",word:"152 万字",src:"纵横中文网",g:"g2",
  intro:"当第七颗卫星坠落，人类终于读懂了那段来自四光年外的信号：它不是问候，是一份倒计时。",
  tags:["科幻","末世","硬核"]},
 {id:2,t:"归墟手记",a:"陆时襄",group:"玄幻",pct:18,ch:"第 36 章",word:"64 万字",src:"番茄小说",g:"g3",
  intro:"归墟之下没有海，只有被时间泡烂的旧梦。少年背着一柄不会出鞘的剑，走进去找他的师父。",
  tags:["玄幻","东方","成长"]},
 {id:3,t:"第七次日落",a:"江停",group:"悬疑",pct:63,ch:"第 201 章",word:"71 万字",src:"晋江文学城",g:"g4",
  intro:"小镇每天日落七次。前六次是错觉，第七次，有人真的消失了。",
  tags:["悬疑","心理","小镇"]},
 {id:4,t:"河神旧事",a:"陈拾",group:"志怪",pct:29,ch:"第 88 章",word:"45 万字",src:"豆瓣阅读",g:"g5",
  intro:"河每年要收一个人。那年轮到我家，我爹把我推上了船。",
  tags:["志怪","民俗","短章"]},
 {id:5,t:"山海拾遗",a:"顾青梧",group:"志怪",pct:71,ch:"第 233 章",word:"98 万字",src:"起点中文网",g:"g6",
  intro:"山海之间，多的是没被写进书里的东西。有人负责记下来，有人负责让它们消失。",
  tags:["志怪","探险","轻喜"]},
 {id:6,t:"长夜将明",a:"苏未",group:"科幻",pct:0,ch:"未开始",word:"12 万字",src:"微信读书",g:"g7",
  intro:"极夜第七年，灯塔最后一次亮起。值守的人只剩一个，和一本写满名字的登记簿。",
  tags:["科幻","末日","短篇"]},
 {id:7,t:"春山可望",a:"林间",group:"完结",pct:100,ch:"已读完",word:"52 万字",src:"晋江文学城",g:"g8",
  intro:"她在春山脚下开了一间旧书店，等一个说会回来的人。等了三年，等来一场雨。",
  tags:["言情","治愈","完结"]}
];
const CHAPTERS=["第一章 雨停之后","第二章 门槛上的册子","第三章 第三个人","第四章 旧钟楼","第五章 空白的一页","第六章 灯下有影","第七章 谁在数雨","第八章 长街尽头","第九章 名字","第十章 归途","第十一章 未寄出的信","第十二章 天亮之前"];
const PROSE=[
"雨停在子夜。长街的石板还浸着水，灯影被拉得很长，一直铺到巷子尽头那扇半掩的木门前。",
"他站在檐下数了很久的雨滴，直到肩膀彻底湿透，才听见门里传来极轻的一声响动，像有人在挪动一把旧椅子。",
"「你来得比约定的晚了三刻。」门后的人没有点灯，声音贴着黑暗浮过来，听不出情绪。",
"他没有回答，只把怀里那本边角卷起的册子放在门槛上。纸页受潮，墨迹晕开，像一片化在宣纸上的夜。",
"「看完这个，你就该知道我为什么必须来。」",
"风从巷口灌进来，吹得门轴吱呀作响。远处有狗吠了半声，又被什么按住了嗓子。",
"册子被翻开时，铜锁扣发出细响。光从缝里漏出来，照亮两双同样疲惫的相相。",
"那一刻他们都明白，有些事一旦开始，就再没有回头的路可走了。"
];
/* ============ state ============ */
const S={
  tab:"shelf",
  theme:localStorage.getItem("neo.theme")||"light",
  shelf:{group:"全部",filter:"全部",layout:localStorage.getItem("neo.layout")||"grid",q:"",state:"ok"},
  disc:{q:"",scope:"全部书源",cat:"全部"},
  subs:{filter:"全部"},
  scroll:{},
  reader:{bookId:0,ch:0,page:0,ui:false,size:17,lh:1.85,bg:"纸白",font:"system"}
};
const BG={"纸白":["#f7f6f1","#2b2b28","#9a978d"],"米黄":["#f3e8d2","#3a3226","#a19680"],"护眼":["#e4eeE2","#26312a","#7f8f84"],"夜间":["#14171a","#c9d1cf","#6b7679"]};
document.body.classList.toggle("dark",S.theme==="dark");

/* ============ icons ============ */
const I={
 shelf:(a)=>`<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="${a?'currentColor':'currentColor'}" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M4 5.5A1.5 1.5 0 015.5 4H11v16H5.5A1.5 1.5 0 014 18.5v-13z"/><path d="M13 4h5.5A1.5 1.5 0 0120 5.5v13a1.5 1.5 0 01-1.5 1.5H13"/></svg>`,
 disc:(a)=>`<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="8.5"/><path d="M15.5 8.5l-2 5-5 2 2-5 5-2z"/></svg>`,
 subs:(a)=>`<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><path d="M5 5a14 14 0 0114 14M5 11a8 8 0 018 8"/><circle cx="6" cy="18" r="1.6" fill="currentColor" stroke="none"/></svg>`,
 me:(a)=>`<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><circle cx="12" cy="8.5" r="3.6"/><path d="M5 20a7 7 0 0114 0"/></svg>`,
 search:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"><circle cx="11" cy="11" r="6.5"/><path d="M16 16l4 4"/></svg>`,
 more:()=>`<svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor"><circle cx="5" cy="12" r="1.7"/><circle cx="12" cy="12" r="1.7"/><circle cx="19" cy="12" r="1.7"/></svg>`,
 moon:()=>`<svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M20 14.5A8.5 8.5 0 019.5 4a8.5 8.5 0 1010.5 10.5z"/></svg>`,
 sun:()=>`<svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.5 1.5M17.5 17.5L19 19M19 5l-1.5 1.5M6.5 17.5L5 19"/></svg>`,
 back:()=>`<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M15 18l-6-6 6-6"/></svg>`,
 chev:()=>`<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 6l6 6-6 6"/></svg>`,
 book:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M4 5.5A1.5 1.5 0 015.5 4H20v16H5.5A1.5 1.5 0 014 18.5v-13z"/><path d="M8 4v16"/></svg>`,
 cloud:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M7 18a4 4 0 010-8 5.5 5.5 0 0110.5 1.5A3.5 3.5 0 0117 18H7z"/></svg>`,
 rule:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M4 7h16M4 12h10M4 17h7"/></svg>`,
 task:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M4 6h9M4 12h6M4 18h9"/><path d="M16 12l2 2 3-4"/></svg>`,
 brush:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20c3 0 4-1 5-3l9-9-2-2-9 9c-2 1-3 2-3 5z"/></svg>`,
 info:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round"><circle cx="12" cy="12" r="8.5"/><path d="M12 11v5M12 7.6v.6"/></svg>`,
 service:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="12" rx="2"/><path d="M8 20h8M12 16v4"/></svg>`,
 dl:()=>`<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v10M8 11l4 4 4-4M5 19h14"/></svg>`
};

/* ============ helpers ============ */
const $=s=>document.querySelector(s);
const esc=s=>String(s).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
function toast(msg){const el=$("#snack");el.textContent=msg;el.classList.add("on");clearTimeout(el._t);el._t=setTimeout(()=>el.classList.remove("on"),1900)}
function closeLayers(){$("#mask").classList.remove("on");$("#sheet").classList.remove("on");$("#dlg").classList.remove("on")}
function sheet(title,sub,items=[],opts={}){
  const body=items.map(it=>{
    if(it.head)return `<div class="grouphead">${esc(it.head)}</div>`;
    return `<button class="opt ${it.danger?'danger':''}" onclick="run('${it.k}')">
      <span class="txt"><b>${esc(it.label)}</b>${it.sub?`<small>${esc(it.sub)}</small>`:''}</span>
      ${I.chev()}</button>`;
  }).join("");
  $("#sheetTitle").textContent=title;$("#sheetSub").textContent=sub||"";
  $("#sheetBody").innerHTML=body||opts.html||"";
  $("#sheet").querySelector(".foot").innerHTML=opts.foot||`<button class="ghostbtn" onclick="closeLayers()">取消</button>`;
  $("#mask").classList.add("on");$("#sheet").classList.add("on");
}
function confirmDlg(title,text,okLabel,cb){
  $("#dlgTitle").textContent=title;$("#dlgText").textContent=text;
  const ok=$("#dlgOk");ok.textContent=okLabel||"确定";
  ok.onclick=()=>{closeLayers();cb&&cb()};
  $("#mask").classList.add("on");$("#dlg").classList.add("on");
}
