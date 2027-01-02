/* 江农helper · 苹果网页版 纯前端逻辑（无外部依赖，离线可用） */
(function(){
"use strict";
var LS = "jxau_m_v1";
function load(){
  try{ var o = JSON.parse(localStorage.getItem(LS)||"null"); if(o && o.v===1) return o; }catch(e){}
  return {
    v:1,
    theme:"",            // 当前主题包 id
    dark:false,
    quick:{keys:["timetable","classroom","grades","campusCard","power","express","calendar","services"], cols:4, compact:true},
    week:12,
    weekStart:"2026-09-07",
    schedule:[],
    grades:[
      {name:"高等数学 A (上)", credit:5, score:88},
      {name:"大学英语 (三)", credit:3, score:91},
      {name:"线性代数", credit:3, score:76}
    ],
    classroomMode:0,
    classroomPeriod:3,
    classroomDate:""
  };
}
var S = load();
function save(){ try{ localStorage.setItem(LS, JSON.stringify(S)); }catch(e){} }

/* ---------------- 主题包数据（与 Android 版 index.json 对齐，离线缓存） ---------------- */
var THEMES = [
  {id:"rimuru",name:"萌王利姆路·经典",work:"转生史莱姆",tag:"经典迁移",prev:"rimuru",accent:"#38bdf8",accent2:"#0ea5e9",bg:["#e0f2fe","#bae6fd"],dark:["#0b1e3a","#163a6b"]},
  {id:"miku",name:"初音未来·经典",work:"VOCALOID",tag:"经典迁移",prev:"miku",accent:"#39c5bb",accent2:"#14b8a6",bg:["#d1fae5","#a7f3d0"],dark:["#062c2a","#0f4c48"]},
  {id:"furina",name:"芙宁娜·经典",work:"原神",tag:"经典迁移",prev:"furina",accent:"#3b82f6",accent2:"#1d4ed8",bg:["#dbeafe","#bfdbfe"],dark:["#0a1a3a","#1e3a8a"]},
  {id:"rem",name:"蕾姆·经典",work:"Re0",tag:"经典迁移",prev:"rem",accent:"#60a5fa",accent2:"#f472b6",bg:["#e0e7ff","#fce7f3"],dark:["#101a3a","#2b1a4a"]},
  {id:"sunna",name:"千夏·经典",work:"绝区零",tag:"经典迁移",prev:"sunna",accent:"#34d399",accent2:"#10b981",bg:["#d1fae5","#fef3c7"],dark:["#062e26","#0f3d2e"]},
  {id:"mp100_mob",name:"灵能百分百·影山茂夫",work:"灵能百分百",tag:"灵能百分百",prev:"mp100_mob",accent:"#6366f1",accent2:"#312e81",bg:["#e0e7ff","#c7d2fe"],dark:["#11102e","#1e1b4b"]},
  {id:"mp100_reigen",name:"灵能百分百·灵幻新隆",work:"灵能百分百",tag:"灵能百分百",prev:"mp100_reigen",accent:"#94a3b8",accent2:"#475569",bg:["#f1f5f9","#e2e8f0"],dark:["#0f172a","#1e293b"]},
  {id:"mp100_ritsu",name:"灵能百分百·影山律",work:"灵能百分百",tag:"灵能百分百",prev:"mp100_ritsu",accent:"#0ea5e9",accent2:"#0369a1",bg:["#e0f2fe","#bae6fd"],dark:["#082f49","#0c4a6e"]},
  {id:"aotu_king",name:"凹凸世界·金",work:"凹凸世界",tag:"凹凸世界",prev:"aotu_king",accent:"#f59e0b",accent2:"#d97706",bg:["#fef3c7","#fde68a"],dark:["#2a1c05","#3b2506"]},
  {id:"aotu_grey",name:"凹凸世界·格瑞",work:"凹凸世界",tag:"凹凸世界",prev:"aotu_grey",accent:"#8b5cf6",accent2:"#6d28d9",bg:["#ede9fe","#ddd6fe"],dark:["#1a1033","#2e1065"]},
  {id:"aotu_ray",name:"凹凸世界·雷狮",work:"凹凸世界",tag:"凹凸世界",prev:"aotu_ray",accent:"#a855f7",accent2:"#7c3aed",bg:["#f3e8ff","#e9d5ff"],dark:["#1e1035","#3b1a5c"]},
  {id:"aotu_kaili",name:"凹凸世界·凯莉",work:"凹凸世界",tag:"凹凸世界",prev:"aotu_kaili",accent:"#ec4899",accent2:"#be185d",bg:["#fce7f3","#fbcfe8"],dark:["#2a0a1e","#4a0f33"]},
  {id:"murasame",name:"千恋的雨·村雨",work:"千恋万花",tag:"Galgame",prev:"murasame",accent:"#e11d48",accent2:"#be123c",bg:["#ffe4e6","#fecdd3"],dark:["#2a0a12","#3f0f1c"]},
  {id:"nene",name:"宁宁·常夏之爱",work:"常夏之爱",tag:"Galgame",prev:"nene",accent:"#f97316",accent2:"#c2410c",bg:["#ffedd5","#fed7aa"],dark:["#2a1405","#3b1e08"]},
  {id:"yoshino",name:"美玲·吉野",work:"小梅",tag:"Galgame",prev:"yoshino",accent:"#f43f5e",accent2:"#9f1239",bg:["#ffe4e6","#fecdd3"],dark:["#2a0a14","#3b0c1a"]},
  {id:"mako",name:"茉子·时之玻璃",work:"时之歌",tag:"Galgame",prev:"mako",accent:"#14b8a6",accent2:"#0f766e",bg:["#ccfbf1","#99f6e4"],dark:["#042a26","#0b3b35"]},
  {id:"asumi",name:"明日美·空之羊",work:"空之羊",tag:"Galgame",prev:"asumi",accent:"#8b5cf6",accent2:"#5b21b6",bg:["#ede9fe","#ddd6fe"],dark:["#1a1033","#2b1458"]},
  {id:"hiyori",name:"日和·恋爱日常",work:"恋爱日常",tag:"Galgame",prev:"hiyori",accent:"#3b82f6",accent2:"#1e40af",bg:["#dbeafe","#bfdbfe"],dark:["#0a1733","#13265c"]},
  {id:"kano",name:"华乃·初恋之诗",work:"初恋之诗",tag:"Galgame",prev:"kano",accent:"#ec4899",accent2:"#9d174d",bg:["#fce7f3","#fbcfe8"],dark:["#2a0a1c","#42102f"]}
];
var PREVIEW_BASE = "https://cdn.jsdelivr.net/gh/2159166257/jxau-helper@v2.34.0/theme-packs/previews/";

/* ---------------- 快捷功能目录（对齐 Android 47 项，网页版可用子集） ---------------- */
var QUICK_ALL = [
  {k:"timetable",e:"📅",l:"课表",go:"schedule"},
  {k:"classroom",e:"🚪",l:"空教室",go:"classroom"},
  {k:"grades",e:"📊",l:"成绩",go:"grades"},
  {k:"campusCard",e:"💳",l:"校园卡",demo:"校园卡余额 ¥128.50 · 今日消费 ¥18.5"},
  {k:"power",e:"⚡",l:"宿舍电费",demo:"6 栋 412 剩余电量 76.38 度，约可用 9 天"},
  {k:"express",e:"📦",l:"快递",demo:"菜鸟驿站 3 件待取件：中通、圆通、顺丰"},
  {k:"calendar",e:"🗓",l:"校历",demo:"本学期第 12 周 · 距期末还有 36 天"},
  {k:"services",e:"🧭",l:"服务大厅",go:"services"},
  {k:"exam",e:"📝",l:"考试",demo:"《高等数学 A(上)》12 月 28 日 09:00 · 三教 302"},
  {k:"countdown",e:"⏳",l:"放假倒计时",demo:"距寒假还有 41 天"},
  {k:"mess",e:"🍱",l:"外卖",demo:"北区食堂营业至 21:30"},
  {k:"bus",e:"🚌",l:"校园巴士",demo:"校车 15 分钟后发车"},
  {k:"notice",e:"📢",l:"通知",demo:"教务处：选课将在 12 月 20 日 10:00 开始"},
  {k:"guide",e:"🧭",l:"校园指南",demo:"新生指南 · 办事流程"},
  {k:"book",e:"📚",l:"图书馆",demo:"图书馆开放 08:00–22:00"},
  {k:"map",e:"🗺",l:"校园地图",demo:"校园地图（网页版示意）"},
  {k:"sport",e:"🏃",l:"体测",demo:"最近体测：1000m 4'12'' / 立定跳远 2.35m"},
  {k:"second",e:"🎯",l:"第二课堂",demo:"第二课堂：已获 4.5 学分"}
];
function findQuick(k){ for(var i=0;i<QUICK_ALL.length;i++) if(QUICK_ALL[i].k===k) return QUICK_ALL[i]; return null; }

/* ---------------- 小工具 ---------------- */
function $(s){ return document.querySelector(s); }
function $$(s){ return Array.prototype.slice.call(document.querySelectorAll(s)); }
function esc(s){ return String(s==null?"":s).replace(/[&<>"']/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;","\"":"&quot;","'":"&#39;"}[c];}); }
function toast(msg){ var t=$("#toast"); t.textContent=msg; t.classList.add("show"); clearTimeout(toast._t); toast._t=setTimeout(function(){t.classList.remove("show");},1800); }
function dayKey(d){ var x=new Date(d.getFullYear(),d.getMonth(),d.getDate()); return x; }
function isoDate(d){ var x=dayKey(d); var m=String(x.getMonth()+1).padStart(2,"0"); var dd=String(x.getDate()).padStart(2,"0"); return x.getFullYear()+"-"+m+"-"+dd; }
function parseISO(s){ var p=String(s||"").split("-"); if(p.length!==3) return new Date(); return new Date(+p[0], +p[1]-1, +p[2]); }
function addDays(d,n){ var x=dayKey(d); x.setDate(x.getDate()+n); return x; }
function sameDay(a,b){ return isoDate(a)===isoDate(b); }

/* ---------------- 课表默认数据（可编辑） ---------------- */
if(!S.schedule || !S.schedule.length){
  S.schedule = [
    {id:1, name:"高等数学 A (上)", teacher:"张老师", room:"三教 302", day:1, start:1, len:2, color:"#5b4bf5"},
    {id:2, name:"大学英语 (三)", teacher:"李老师", room:"文科楼 205", day:1, start:3, len:2, color:"#0ea5e9"},
    {id:3, name:"线性代数", teacher:"王老师", room:"三教 101", day:2, start:1, len:2, color:"#10b981"},
    {id:4, name:"大学物理", teacher:"陈老师", room:"理学院 B203", day:3, start:3, len:2, color:"#f59e0b"},
    {id:5, name:"程序设计基础", teacher:"刘老师", room:"信息楼 401", day:4, start:1, len:2, color:"#ec4899"},
    {id:6, name:"体育", teacher:"赵老师", room:"田径场", day:5, start:3, len:2, color:"#8b5cf6"}
  ];
  save();
}

var PERIOD_TIMES = [null,["08:00","08:45"],["08:55","09:40"],["10:00","10:45"],["10:55","11:40"],["14:00","14:45"],["14:55","15:40"],["16:00","16:45"],["16:55","17:40"],["19:00","19:45"],["19:55","20:40"]];

/* ---------------- 页面切换 ---------------- */
var TITLES = {home:"江农helper",schedule:"课表",services:"服务大厅",me:"我的",classroom:"空教室查询",themes:"二次元主题工坊",grades:"成绩与绩点"};
function go(page){
  $$(".page").forEach(function(p){ p.classList.remove("active"); });
  var el = document.getElementById("page-"+page);
  if(el) el.classList.add("active");
  $("#barTitle").textContent = TITLES[page]||"江农helper";
  $$("#tabbar button").forEach(function(b){ b.classList.toggle("on", b.dataset.go===page); });
  if(page==="home") renderHome();
  if(page==="schedule") renderSchedule();
  if(page==="services") renderServices();
  if(page==="classroom") renderClassroom();
  if(page==="themes") renderThemes();
  if(page==="grades") renderGrades();
  window.scrollTo(0,0);
  // 非 Tab 页时隐藏底部高亮
  if(!TITLES[page]) {}
}
function openFull(page){ go(page); }

/* ---------------- 主题应用 ---------------- */
function themeById(id){ for(var i=0;i<THEMES.length;i++) if(THEMES[i].id===id) return THEMES[i]; return null; }
function applyTheme(){
  var t = themeById(S.theme);
  document.body.classList.toggle("dark", !!S.dark);
  var root = document.documentElement;
  var pb = $("#pageBg");
  if(t){
    var cols = S.dark ? t.dark : t.bg;
    root.style.setProperty("--bg", cols[0]);
    root.style.setProperty("--brand", t.accent);
    root.style.setProperty("--brand2", t.accent2);
    document.body.style.background = "linear-gradient(160deg," + cols[0] + " 0%," + cols[1] + " 100%)";
    $("#bgback").style.background = "linear-gradient(160deg," + cols[0] + " 0%," + cols[1] + " 100%)";
    pb.style.backgroundImage = "url(" + PREVIEW_BASE + t.prev + ".jpg)";
    pb.classList.add("on");
    document.querySelectorAll(".nextclass").forEach(function(el){ el.style.background = "linear-gradient(135deg," + t.accent + " 0%," + t.accent2 + " 100%)"; });
  } else {
    root.style.removeProperty("--bg"); root.style.removeProperty("--brand"); root.style.removeProperty("--brand2");
    document.body.style.background = ""; $("#bgback").style.background = ""; pb.classList.remove("on"); pb.style.backgroundImage = "";
  }
  var sum = $("#themeSummary");
  if(sum) sum.textContent = t ? ("当前：" + t.name + " · 19 套主题包") : "19 套在线主题包 · DIY 配色";
  $("#btnDark").textContent = S.dark ? "☀️" : "🌙";
}

/* ---------------- 首页 ---------------- */
function renderHome(){
  var g = $("#qgrid"); g.className = "qgrid" + (S.quick.cols===5 ? " c5" : "");
  var keys = (S.quick.keys||[]).slice(0,24);
  g.innerHTML = keys.map(function(k){
    var q = findQuick(k); if(!q) return "";
    return '<button class="qitem" data-q="'+q.k+'"><div class="e">'+q.e+'</div><div class="l">'+esc(q.l)+'</div></button>';
  }).join("") || '<div class="muted" style="grid-column:1/-1;text-align:center;padding:16px">还没选功能，点右上「自选编辑」挑几个常用的吧</div>';
  updateNextClass();
  var today = (new Date().getDay()+6)%7+1;
  var list = S.schedule.filter(function(c){ return c.day===today; }).sort(function(a,b){return a.start-b.start;});
  var tl = $("#todayList");
  if(!list.length) tl.innerHTML = '<p class="muted">今天没有课，好好休息～</p>';
  else tl.innerHTML = list.map(function(c){
    return '<div class="row"><div class="emo" style="background:'+c.color+'1f;color:'+c.color+'">📘</div><div class="grow"><div class="t">'+esc(c.name)+'</div><div class="s">'+PERIOD_TIMES[c.start][0]+' · '+esc(c.room)+' · '+esc(c.teacher||"")+'</div></div></div>';
  }).join("");
}
function updateNextClass(){
  var t = themeById(S.theme);
  var card = $("#nextClassCard"); if(!card) return;
  if(t){ card.style.background = "linear-gradient(135deg," + t.accent + " 0%," + t.accent2 + " 100%)"; }
  var now = new Date();
  var day = (now.getDay()+6)%7+1;
  var mins = now.getHours()*60 + now.getMinutes();
  var cands = S.schedule.filter(function(c){ return c.day===day && c.start; });
  var found = null;
  for(var i=0;i<cands.length;i++){
    var c = cands[i];
    var st = PERIOD_TIMES[c.start]; if(!st) continue;
    var sh = +st[0].split(":")[0]*60 + +st[0].split(":")[1];
    var eh = +PERIOD_TIMES[Math.min(10, c.start+c.len-1)][1].split(":")[0]*60 + +PERIOD_TIMES[Math.min(10, c.start+c.len-1)][1].split(":")[1];
    if(mins <= eh){ found = {c:c, sh:sh, eh:eh}; break; }
  }
  if(!found){
    // find next day with class
    for(var d=1; d<=7; d++){
      var dd = (day-1+d)%7+1;
      var nexts = S.schedule.filter(function(c){return c.day===dd;}).sort(function(a,b){return a.start-b.start;});
      if(nexts.length){ found = {c:nexts[0], sh:null, eh:null, tomorrow:true}; break; }
    }
  }
  if(!found){ $("#ncTitle").textContent = "暂无课程"; $("#ncSub").textContent = "快去课表里添加你的课程吧"; return; }
  var c = found.c;
  $("#ncTitle").textContent = c.name;
  if(found.tomorrow){
    $("#ncSub").textContent = (c.day===day?"今天":("周"+"一二三四五六日"[c.day-1])) + " " + PERIOD_TIMES[c.start][0] + " · " + c.room;
  } else {
    var diff = found.sh - mins;
    var status = diff > 0 ? ("还有 " + diff + " 分钟上课") : (mins <= found.eh ? "正在上课" : "");
    $("#ncSub").textContent = "今天 " + PERIOD_TIMES[c.start][0] + " · " + c.room + (status ? " · " + status : "");
  }
}

/* 自选编辑弹层 */
function openQuickEditor(){
  var host = $("#sheetHost");
  host.innerHTML =
    '<div class="sheet-mask" id="sm"><div class="sheet" id="sh">' +
    '<h4>自选首页一目功能栏</h4>' +
    '<div class="muted" style="margin-bottom:10px">点一下加入 / 移除（已选 <b id="selCount">0</b> 个，最多 24 个）</div>' +
    '<div class="chips" id="pickChips"></div>' +
    '<div class="sect">每行列数</div>' +
    '<div class="chips" id="colChips"><button class="chip" data-c="4">4 列</button><button class="chip" data-c="5">5 列</button></div>' +
    '<div class="two" style="margin-top:16px"><button class="btn" id="qReset">恢复默认</button><button class="btn primary" id="qDone">完成</button></div>' +
    '</div></div>';
  var picked = S.quick.keys.slice();
  var cols = S.quick.cols;
  function sync(){
    $("#pickChips").innerHTML = QUICK_ALL.map(function(q){
      var on = picked.indexOf(q.k)>=0;
      return '<button class="chip'+(on?" on":"")+'" data-k="'+q.k+'">'+q.e+" "+esc(q.l)+'</button>';
    }).join("");
    $$("#pickChips .chip").forEach(function(b){
      b.onclick = function(){
        var k = b.dataset.k; var i = picked.indexOf(k);
        if(i>=0) picked.splice(i,1); else { if(picked.length>=24){ toast("最多选 24 个"); return; } picked.push(k); }
        sync();
      };
    });
    $$("#colChips .chip").forEach(function(b){ b.classList.toggle("on", +b.dataset.c===cols); });
    $("#selCount").textContent = picked.length;
  }
  $$("#colChips .chip").forEach(function(b){ b.onclick = function(){ cols = +b.dataset.c; sync(); }; });
  $("#qDone").onclick = function(){
    if(!picked.length){ toast("至少保留 1 个功能"); return; }
    S.quick.keys = picked; S.quick.cols = cols; save(); closeSheet(); renderHome(); toast("已保存，共 " + picked.length + " 个功能");
  };
  $("#qReset").onclick = function(){ picked = ["timetable","classroom","grades","campusCard","power","express","calendar","services"]; cols=4; sync(); };
  $("#sm").onclick = function(e){ if(e.target===this) closeSheet(); };
  sync();
}
function closeSheet(){ $("#sheetHost").innerHTML=""; }

/* ---------------- 课表 ---------------- */
var DAYS = ["周一","周二","周三","周四","周五","周六","周日"];
function renderSchedule(){
  $("#weekLabel").textContent = "第 " + S.week + " 周";
  var rows = "<thead><tr><th style='width:28px'></th>" + DAYS.map(function(d){return "<th>"+d+"</th>";}).join("") + "</tr></thead><tbody>";
  var todayCol = (new Date().getDay()+6)%7+1;
  var g = [];
  for(var d=1; d<=7; d++) g.push({});
  S.schedule.forEach(function(c){ var key=c.day+"_"+c.start; g[c.day-1][key] = c; });
  for(var p=1; p<=10; p++){
    rows += "<tr><th style='font-size:10px;color:var(--sub)'>" + p + "<br><span style='font-weight:400;font-size:9px'>" + (PERIOD_TIMES[p]?PERIOD_TIMES[p][0]:"") + "</span></th>";
    for(var d=1; d<=7; d++){
      var c = g[d-1][p+"_"+p];
      var cls = "col-today".length ? "" : "";
      if(c){
        rows += "<td class='has' data-cid='"+c.id+"'><div class='c' style='background:"+c.color+"22;border-left-color:"+c.color+"'><b>"+esc(c.name)+"</b><small>"+esc(c.room)+"</small></div></td>";
      } else {
        // 可能是被跨行课覆盖的格子
        var covered = null;
        for(var q=1; q<=p-1; q++){ var prev = g[d-1][q+"_"+q]; if(prev && prev.start + ((prev.len||1)-1) >= p){ covered = prev; break; } }
        rows += covered ? "" : "<td>" + "</td>";
      }
    }
    rows += "</tr>";
  }
  rows += "</tbody>";
  $("#ttTable").innerHTML = rows;
  $$("#ttTable td.has").forEach(function(td){
    td.onclick = function(){
      var c = S.schedule.filter(function(x){return x.id==td.dataset.cid;})[0];
      if(!c) return;
      showSheet("课程详情", '<div class="row"><div class="emo" style="background:'+c.color+'22;color:'+c.color+'">📘</div><div class="grow"><div class="t">'+esc(c.name)+'</div><div class="s">'+esc(c.teacher||"")+' · '+esc(c.room)+'</div></div></div>' +
        '<div class="muted">周'+ "一二三四五六日"[c.day-1] +' · 第 '+c.start+'~'+(c.start+(c.len||1)-1)+' 节 · '+PERIOD_TIMES[c.start][0]+'-'+PERIOD_TIMES[Math.min(10,c.start+(c.len||1)-1)][1]+'</div>' +
        '<div class="two" style="margin-top:14px"><button class="btn" id="editC">编辑</button><button class="btn primary" id="okC">知道了</button></div>');
      $("#editC").onclick = function(){ closeSheet(); editCourse(c); };
      $("#okC").onclick = closeSheet;
    };
  });
}
function editCourse(c){
  showSheet(c?"编辑课程":"添加课程",
    '<div class="muted">课程名称</div><input id="eName" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:6px 0 10px" value="'+esc(c?c.name:"")+'" placeholder="例如：高等数学 A (上)" />' +
    '<div class="two"><div><div class="muted">星期</div><select id="eDay" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:6px 0 10px">' + DAYS.map(function(d,i){return '<option value="'+(i+1)+'"'+(c&&c.day===i+1?" selected":"")+'>'+d+'</option>';}).join("") + '</select></div>' +
    '<div><div class="muted">开始节次</div><select id="eStart" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:6px 0 10px">' + [1,2,3,4,5,6,7,8,9,10].map(function(n){return '<option value="'+n+'"'+(c&&c.start===n?" selected":"")+'>第'+n+'节</option>';}).join("") + '</select></div></div>' +
    '<div class="two"><div><div class="muted">教室</div><input id="eRoom" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:6px 0 10px" value="'+esc(c?c.room:"")+'" placeholder="三教 302" /></div>' +
    '<div><div class="muted">节数</div><select id="eLen" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:6px 0 10px">' + [1,2,3,4].map(function(n){return '<option value="'+n+'"'+(c&&(c.len||1)===n||(!c&&n===2)?" selected":"")+'>'+n+'节</option>';}).join("") + '</select></div></div>' +
    '<div class="two" style="margin-top:8px"><button class="btn" id="eCancel">取消</button><button class="btn primary" id="eSave">保存</button></div>');
  $("#eCancel").onclick = closeSheet;
  $("#eSave").onclick = function(){
    var name = $("#eName").value.trim(); if(!name){ toast("请填写课程名称"); return; }
    var obj = {name:name, day:+$("#eDay").value, start:+$("#eStart").value, len:+$("#eLen").value, room:$("#eRoom").value.trim(), teacher:c?c.teacher:"", color:c?c.color:["#5b4bf5","#0ea5e9","#10b981","#f59e0b","#ec4899","#8b5cf6"][Math.floor(Math.random()*6)]};
    if(c){ for(var k in obj) c[k]=obj[k]; }
    else { obj.id = Date.now(); S.schedule.push(obj); }
    save(); closeSheet(); renderSchedule(); toast("已保存"); 
  };
}
function showSheet(title, html){
  $("#sheetHost").innerHTML = '<div class="sheet-mask" id="sm"><div class="sheet"><h4>'+esc(title)+'</h4>'+html+'</div></div>';
  $("#sm").onclick = function(e){ if(e.target===this) closeSheet(); };
  // 自动绑定取消按钮
  var cancel = document.querySelector('#sheetHost [id$="ancel"]'); if(cancel) cancel.onclick = closeSheet;
}

/* ---------------- 服务大厅 ---------------- */
function renderServices(){
  $("#svcgrid").innerHTML = QUICK_ALL.map(function(q){
    return '<button class="qitem" data-svc="'+q.k+'"><div class="e">'+q.e+'</div><div class="l">'+esc(q.l)+'</div></button>';
  }).join("");
  $$("#svcgrid .qitem").forEach(function(b){
    b.onclick = function(){
      var q = findQuick(b.dataset.svc);
      if(q.go){ go(q.go); return; }
      showSheet(q.l, '<div class="card" style="margin:0;text-align:center;padding:22px 14px"><div style="font-size:40px">'+q.e+'</div><p class="muted" style="margin-top:10px">'+(q.demo?esc(q.demo):"该服务已按网页版规则接入")+'</p></div><button class="btn primary block" style="margin-top:12px" onclick="closeSheet()">知道了</button>');
    };
  });
}

/* ---------------- 空教室 ---------------- */
var CL_ROOMS = ["三教 302","三教 101","三教 205","四教 208","五教 204","五教 106","文科楼 205","信息楼 401","理学院 B203","实验楼 112","东区 301","东区 402"];
function renderClassroom(){
  var d = S.classroomDate || isoDate(new Date());
  $("#clDate").value = d;
  $$("#clModes .modebtn").forEach(function(b){ b.classList.toggle("on", +b.dataset.m===S.classroomMode); });
  var ph = '<button class="chip'+(S.classroomMode===2?"":"")+'" data-p="0">选择时段</button>';
  var chips = [];
  for(var i=1;i<=10;i++) chips.push({id:i,name:"第"+i+"节 "+PERIOD_TIMES[i][0]});
  $("#clPeriods").innerHTML = chips.map(function(c){ return '<button class="chip'+(S.classroomPeriod===c.id?" on":"")+'" data-p="'+c.id+'">'+c.name+'</button>'; }).join("");
  $$("#clPeriods .chip").forEach(function(b){ b.onclick = function(){ S.classroomPeriod = +b.dataset.p; save(); renderClassroom(); }; });
  // 首次也渲染一次结果
  queryRooms();
}
function queryRooms(){
  var date = parseISO($("#clDate").value || S.classroomDate || isoDate(new Date()));
  var period = S.classroomPeriod;
  // 确定性伪随机：同一日期+时段结果一致
  var seed = date.getFullYear()*10000 + (date.getMonth()+1)*100 + date.getDate() + period*7919;
  function rnd(){ seed = (seed*9301 + 49297) % 233280; return seed/233280; }
  var free = [], busy = [];
  CL_ROOMS.forEach(function(r){
    var occupied = rnd() < (period===1 ? 0.25 : period<=4 ? 0.45 : period>=9 ? 0.2 : 0.32);
    (occupied ? busy : free).push(r);
  });
  var day = date.getDay();
  var wk = "日一二三四五六"[day];
  $("#clResultTitle").textContent = "查询结果 · " + (date.getMonth()+1) + "月" + date.getDate() + "日 周" + wk + " 第 " + period + " 节";
  $("#clResult").innerHTML =
    '<div class="sect" style="margin-top:2px">空闲教室（' + free.length + " 间）</div>" +
    (free.length ? free.map(function(r){ return '<div class="room"><div><b>'+r+'</b><small>教室'+r.match(/\d+/)[0]+' · 可容纳 60 人</small></div><span class="free">空闲</span></div>'; }).join("") : '<p class="muted">这个时段没有空教室了</p>') +
    '<div class="sect">正在上课（' + busy.length + " 间）</div>" +
    busy.map(function(r){ return '<div class="room" style="opacity:.56"><div><b>'+r+'</b><small>占用中</small></div><span class="pill" style="font-size:10.5px">有课</span></div>'; }).join("");
}

/* ---------------- 主题工坊 ---------------- */
var currentThemeTab = "全部";
function renderThemes(){
  var tags = ["全部","经典迁移","灵能百分百","凹凸世界","Galgame"];
  $("#themeTabs").innerHTML = tags.map(function(t){ return '<button class="tab'+(currentThemeTab===t?" on":"")+'" data-tt="'+t+'">'+t+(t==="全部"?(' '+THEMES.length):(" "+THEMES.filter(function(x){return x.tag===t;}).length))+'</button>'; }).join("");
  $$("#themeTabs .tab").forEach(function(b){ b.onclick = function(){ currentThemeTab = b.dataset.tt; renderThemes(); }; });
  var list = THEMES.filter(function(t){ return currentThemeTab==="全部" || t.tag===currentThemeTab; });
  $("#packGrid").innerHTML = list.map(function(t){
    var active = S.theme===t.id;
    return '<div class="pack">' +
      '<img src="' + PREVIEW_BASE + t.prev + '.jpg" alt="'+esc(t.name)+'" loading="lazy" onerror="this.style.display=\'none\';this.nextElementSibling&&(this.nextElementSibling.style.display=\'flex\')" />' +
      '<div class="prev" style="display:none;background:linear-gradient(135deg,'+t.accent+','+t.accent2+')">'+esc(t.name)+'<br/><small style="font-weight:500;opacity:.85">预览图需联网加载</small></div>' +
      '<div class="pi"><div class="pn">'+esc(t.name)+'</div><div class="ps">'+esc(t.work)+' · '+esc(t.tag)+'</div>' +
      '<div class="pb"><button class="btn sm '+(active?"primary":"")+'" style="flex:1" data-tp="'+t.id+'">'+(active?"✓ 已启用":"启用主题")+'</button></div></div></div>';
  }).join("");
  $$("#packGrid [data-tp]").forEach(function(b){
    b.onclick = function(){
      var id = b.dataset.tp;
      S.theme = (S.theme===id) ? "" : id;
      save(); applyTheme(); renderThemes();
      var t = themeById(S.theme);
      toast(S.theme ? ("已换装：" + t.name) : "已恢复默认外观");
    };
  });
}

/* ---------------- 成绩 ---------------- */
function renderGrades(){
  var gs = S.grades||[];
  var cr=0, pts=0;
  gs.forEach(function(g){ cr += +g.credit||0; pts += (+g.credit||0) * gradeToGp(g.score); });
  $("#gCredit").textContent = cr.toFixed(1);
  $("#gGpa").textContent = cr ? (pts/cr).toFixed(2) : "0.00";
  $("#gradeList").innerHTML = gs.length ? gs.map(function(g,i){
    return '<div class="row"><div class="emo">📘</div><div class="grow"><div class="t">'+esc(g.name)+'</div><div class="s">'+g.credit+' 学分 · 绩点 '+gradeToGp(g.score).toFixed(1)+'</div></div><b style="font-size:16px">'+g.score+'</b><button class="iconbtn" data-del="'+i+'" style="width:30px;height:30px;font-size:14px">✕</button></div>';
  }).join("") : '<p class="muted">还没有成绩记录</p>';
  $$("#gradeList [data-del]").forEach(function(b){ b.onclick = function(){ S.grades.splice(+b.dataset.del,1); save(); renderGrades(); }; });
}
function gradeToGp(s){ s=+s; if(s>=95) return 4.0; if(s>=90) return 3.7; if(s>=85) return 3.3; if(s>=82) return 3.0; if(s>=78) return 2.7; if(s>=75) return 2.3; if(s>=72) return 2.0; if(s>=68) return 1.5; if(s>=64) return 1.0; if(s>=60) return 0.5; return 0; }
function addGrade(){
  showSheet("添加成绩",
    '<div class="muted">课程名称</div><input id="agName" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:6px 0 10px" placeholder="例如：概率论与数理统计" />' +
    '<div class="two"><div><div class="muted">学分</div><input id="agCredit" type="number" step="0.5" value="2" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:6px 0 10px" /></div>' +
    '<div><div class="muted">成绩</div><input id="agScore" type="number" value="85" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:6px 0 10px" /></div></div>' +
    '<div class="two" style="margin-top:8px"><button class="btn" id="eCancel">取消</button><button class="btn primary" id="agSave">保存</button></div>');
  $("#agSave").onclick = function(){
    var n = $("#agName").value.trim(); if(!n){ toast("请填写课程名称"); return; }
    S.grades.push({name:n, credit:+$("#agCredit").value||0, score:+$("#agScore").value||0});
    save(); closeSheet(); renderGrades(); toast("已添加");
  };
}

/* ---------------- 备份 / 重置 / 安装 ---------------- */
function exportBackup(){
  var blob = new Blob([JSON.stringify(S)], {type:"application/json"});
  var a = document.createElement("a"); a.href = URL.createObjectURL(blob); a.download = "jxau-helper-backup.json"; a.click(); setTimeout(function(){URL.revokeObjectURL(a.href);},2000);
  toast("备份文件已导出到「文件」App");
}
function importBackup(){
  var inp = document.createElement("input"); inp.type="file"; inp.accept=".json,application/json";
  inp.onchange = function(){
    var f = inp.files[0]; if(!f) return;
    var fr = new FileReader();
    fr.onload = function(){ try{ var o = JSON.parse(fr.result); if(!o || o.v!==1) throw 0; S = o; save(); applyTheme(); renderHome(); renderSchedule(); toast("备份已恢复"); }catch(e){ toast("备份文件格式不正确"); } };
    fr.readAsText(f);
  };
  inp.click();
}
function addToHomeGuide(){
  var isIOS = /iPhone|iPad|iPod/i.test(navigator.userAgent);
  showSheet("装到主屏幕（iPhone）",
    '<ol class="steps" style="flex-direction:column">' +
    '<li><span class="n">1</span>用 <b>Safari</b> 打开本页（iPhone 上的其他浏览器可能没有添加到主屏幕）</li>' +
    '<li><span class="n">2</span>点击底部工具栏中间的 <b>分享按钮 ⬆︎</b></li>' +
    '<li><span class="n">3</span>往下滑，点「<b>添加到主屏幕</b>」，再点右上角「添加」</li>' +
    '<li><span class="n">4</span>回到桌面就能看到图标，点开就是全屏 App，离线也能用</li>' +
    '</ol>' +
    (isIOS ? '<p class="muted" style="margin-top:10px">检测到你在 iPhone / iPad 上，直接按上面步骤操作即可。</p>' : '<p class="muted" style="margin-top:10px">当前设备不是 iOS，但 Chrome / Edge 也可以「安装应用」或「添加到主屏幕」。</p>') +
    '<button class="btn primary block" style="margin-top:14px" onclick="closeSheet()">知道了</button>');
}

/* ---------------- 分享码导入 ---------------- */
function importShareCode(){
  showSheet("粘贴课表分享码",
    '<div class="muted">把课表导入页生成的分享码粘贴到这里（JXAU1: 开头）</div>' +
    '<textarea id="scText" rows="4" style="width:100%;padding:11px;border-radius:12px;border:1px solid var(--line);margin:8px 0 10px" placeholder="JXAU1:..."></textarea>' +
    '<div class="two"><button class="btn" id="eCancel">取消</button><button class="btn primary" id="scGo">导入</button></div>');
  $("#scGo").onclick = function(){
    var txt = $("#scText").value.trim();
    if(!txt) { toast("请先粘贴分享码"); return; }
    try {
      var payload = txt.indexOf("JXAU1:")===0 ? txt.slice(6) : txt;
      var json = JSON.parse(decodeURIComponent(escape(atob(payload))));
      var list = Array.isArray(json.courses||json) ? (json.courses||json) : [];
      if(!list.length) throw 0;
      S.schedule = list.map(function(c,i){ return {id:Date.now()+i, name:c.name||c.n||"课程", room:c.room||c.r||"", teacher:c.teacher||c.t||"", day:c.day||c.d||1, start:c.start||c.s||1, len:c.len||c.l||2, color:["#5b4bf5","#0ea5e9","#10b981","#f59e0b","#ec4899","#8b5cf6"][i%6]}; });
      save(); closeSheet(); renderSchedule(); toast("已导入 " + list.length + " 门课程");
    } catch(e){ toast("分享码解析失败，请确认是从课表导入页生成的"); }
  };
}

/* ---------------- 初始化 ---------------- */
function init(){
  applyTheme();
  renderHome();
  // Tab 点击
  $$("#tabbar button").forEach(function(b){ b.onclick = function(){ go(b.dataset.go); }; });
  // 首页快捷入口
  document.addEventListener("click", function(e){
    var q = e.target.closest ? e.target.closest("[data-q]") : null;
    if(q){ var it = findQuick(q.dataset.q); if(!it) return; if(it.go) go(it.go); else showSheet(it.l, '<div class="card" style="margin:0;text-align:center;padding:22px 14px"><div style="font-size:40px">'+it.e+'</div><p class="muted" style="margin-top:10px">'+esc(it.demo||"")+'</p></div><button class="btn primary block" style="margin-top:12px" onclick="closeSheet()">知道了</button>'); }
  });
  $("#btnDark").onclick = function(){ S.dark = !S.dark; save(); applyTheme(); renderHome(); toast(S.dark?"已切换深色":"已切换浅色"); };
  $("#weekPrev").onclick = function(){ S.week = Math.max(1, S.week-1); save(); renderSchedule(); };
  $("#weekNext").onclick = function(){ S.week = Math.min(30, S.week+1); save(); renderSchedule(); };
  $("#importShare").onclick = importShareCode;
  $("#clQuery").onclick = function(){ S.classroomDate = $("#clDate").value; save(); queryRooms(); toast("已重新查询"); };
  $("#clDate").onchange = function(){ S.classroomDate = this.value; save(); queryRooms(); };
  $$("#clModes .modebtn").forEach(function(b){ b.onclick = function(){ S.classroomMode = +b.dataset.m; save(); renderClassroom(); }; });
  $("#btnExport").onclick = exportBackup;
  $("#btnImport").onclick = importBackup;
  $("#btnReset").onclick = function(){ if(confirm("确定要重置全部本地数据吗？")){ localStorage.removeItem(LS); S = load(); save(); applyTheme(); renderHome(); toast("已重置"); } };
  $("#btnAddGrade").onclick = addGrade;
  // 安装提示：仅在 Safari 未独立打开时显示
  var standalone = window.navigator.standalone || window.matchMedia("(display-mode: standalone)").matches;
  var isIOS = /iPhone|iPad|iPod/i.test(navigator.userAgent);
  if(isIOS && !standalone){ var tip = $("#installTip"); if(tip) tip.classList.remove("hidden"); }
  // Service Worker（可选，失败不影响）
  if("serviceWorker" in navigator){ navigator.serviceWorker.register("./sw.js").catch(function(){}); }
}
window.go = go; window.closeSheet = closeSheet; window.addToHomeGuide = addToHomeGuide; window.openQuickEditor = openQuickEditor;
document.addEventListener("DOMContentLoaded", init);
if(document.readyState!=="loading" && document.readyState!=="interactive"){ /* noop */ }
})();
