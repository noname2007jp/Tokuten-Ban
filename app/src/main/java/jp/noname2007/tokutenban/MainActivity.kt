package jp.noname2007.tokutenban

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val black = Color(0xFF111318)
private val dark = Color(0xFF20242C)
private val orange = Color(0xFFFF8500)
private val paper = Color(0xFFF2F0E9)
private val gold = Color(0xFFFFC928)
private val muted = Color(0xFF9DA3AD)

data class Game(val date:String, val event:String, val a:String, val b:String, val sets:List<Pair<Int,Int>>, val winner:String)
data class Store(val teams:List<String> = listOf("Aチーム","Bチーム","VBC","グリーンファイターズ","ブルースカイ","さくらクラブ","ひまわり","NEOバレー","ミラクルズ","ウィングス"),
 val active:List<String> = listOf("Aチーム","Bチーム","VBC","グリーンファイターズ","ブルースカイ"), val games:List<Game> = emptyList(),
 val rule:String="小学生3セット", val deuce:Boolean=true, val event:String="", val number:Int=1)
data class Match(val a:Int=0,val b:Int=0,val sets:List<Pair<Int,Int>> = emptyList(),val wa:Int=0,val wb:Int=0,val serve:Int=0)

private fun JSONArray?.strings():List<String> = if(this==null) emptyList() else (0 until length()).map{optString(it)}.filter{it.isNotBlank()}
private fun readStore(c:Context):Store {
 return try {
 val raw = c.getSharedPreferences("tokuten",0).getString("store",null) ?: return Store()
 val j=JSONObject(raw)
 val gs=j.optJSONArray("games") ?: JSONArray()
 val games=(0 until gs.length()).map { i ->
  val x=gs.getJSONObject(i); val sa=x.optJSONArray("sets") ?: JSONArray()
  val ss=(0 until sa.length()).map{k->val p=sa.getJSONArray(k);p.optInt(0) to p.optInt(1)}
  Game(x.optString("date"),x.optString("event"),x.optString("a"),x.optString("b"),ss,x.optString("winner"))
 }
 Store(j.optJSONArray("teams").strings().ifEmpty{Store().teams},j.optJSONArray("active").strings(),games,
  j.optString("rule","小学生3セット"),j.optBoolean("deuce",true),j.optString("event"),j.optInt("number",1))
} catch(_:Exception){Store()}
}
private fun writeStore(c:Context,s:Store){
 val j=JSONObject().put("teams",JSONArray(s.teams)).put("active",JSONArray(s.active)).put("rule",s.rule)
  .put("deuce",s.deuce).put("event",s.event).put("number",s.number)
 val gs=JSONArray();s.games.forEach{g->val x=JSONObject().put("date",g.date).put("event",g.event).put("a",g.a).put("b",g.b).put("winner",g.winner)
  val ss=JSONArray();g.sets.forEach{ss.put(JSONArray(listOf(it.first,it.second)))};x.put("sets",ss);gs.put(x)}
 j.put("games",gs);c.getSharedPreferences("tokuten",0).edit().putString("store",j.toString()).apply()
}
private fun target(rule:String,n:Int)=when(rule){"小学生3セット"->if(n==3)15 else 21;"一般3セット"->if(n==3)15 else 25;"一般5セット"->if(n==5)15 else 25;"カスタム15点"->15;else->25}
private fun dateNow()=SimpleDateFormat("yyyy/MM/dd",Locale.JAPAN).format(Date())

class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{App(this)}}}

@Composable fun App(ctx:Context){
 var store by remember{mutableStateOf(readStore(ctx))}
 var page by remember{mutableStateOf("得点板")}
 var aName by remember{mutableStateOf("Aチーム")};var bName by remember{mutableStateOf("Bチーム")}
 var match by remember{mutableStateOf(Match())}
 var finalScore by remember{mutableStateOf<Pair<Int,Int>?>(null)}
 var finalResults by remember{mutableStateOf<List<Pair<Int,Int>>?>(null)}
 var awaitingNextSet by remember{mutableStateOf(false)}
 var matchFinished by remember{mutableStateOf(false)}
 var picker by remember{mutableStateOf<String?>(null)}
 var custom by remember{mutableStateOf("")};var keep by remember{mutableStateOf(true)}
 fun save(s:Store){store=s;writeStore(ctx,s)}

 fun finishGame(){
  val n=match.sets.size+1;val t=target(store.rule,n)
  val win=if(store.deuce){when{match.a>=t&&match.a-match.b>=2->0;match.b>=t&&match.b-match.a>=2->1;else->-1}}else{when{match.a>=t->0;match.b>=t->1;else->-1}}
  if(win<0)return
  finalScore=match.a to match.b
  val ss=match.sets+(match.a to match.b)
  match=match.copy(a=0,b=0,sets=ss,wa=match.wa+if(win==0)1 else 0,wb=match.wb+if(win==1)1 else 0,serve=1-match.serve)
  awaitingNextSet=true
  val need=if(store.rule=="一般5セット")3 else 2
  if(match.wa>=need||match.wb>=need){
   val winner=if(match.wa>match.wb)aName else bName
   val g=Game(dateNow(),store.event,aName,bName,ss,winner)
   save(store.copy(games=listOf(g)+store.games,number=store.number+1))
   finalResults=ss;match=Match();matchFinished=true
  }
 }
 fun point(side:Int,delta:Int){
  if(awaitingNextSet){finalScore=null;awaitingNextSet=false;return}
  if(matchFinished)return
  finalScore=null
  match=if(side==0)match.copy(a=(match.a+delta).coerceAtLeast(0)) else match.copy(b=(match.b+delta).coerceAtLeast(0))
  if(delta>0)finishGame()
 }
 fun endMatch(){
  if(!matchFinished){
   val ss=if(match.a+match.b>0)match.sets+(match.a to match.b) else match.sets
   if(ss.isNotEmpty()){val w=when{match.wa>match.wb->aName;match.wb>match.wa->bName;match.a>match.b->aName;match.b>match.a->bName;else->"引き分け"}
    save(store.copy(games=listOf(Game(dateNow(),store.event,aName,bName,ss,w))+store.games,number=store.number+1))}
  }
  match=Match();finalScore=null;finalResults=null;awaitingNextSet=false;matchFinished=false
 }
 MaterialTheme(colorScheme=darkColorScheme(primary=orange,background=black,surface=dark)){
  Column(Modifier.fillMaxSize().background(black).statusBarsPadding()){
   if(page!="得点板") Row(Modifier.fillMaxWidth().background(dark).padding(12.dp),verticalAlignment=Alignment.CenterVertically){
    IconButton(onClick={page="得点板"}){Icon(Icons.Default.ArrowBack,contentDescription="得点板へ戻る",tint=Color.White)}
    Text(page,Modifier.weight(1f),color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
   }
   when(page){
    "得点板"->Box(Modifier.fillMaxSize()){
     Board(aName,bName,match,store,finalScore,finalResults,{picker=it},{point(it,1)},{point(it,-1)},{endMatch()},{page="メニュー"})
    }
    "チーム管理"->Teams(store,::save)
    "試合履歴"->History(store.games)
    "成績分析"->Analysis(store)
    "得点ルール"->Settings(store,::save)
    else->Column(Modifier.fillMaxSize().padding(16.dp)){listOf("得点板","チーム管理","試合履歴","成績分析","得点ルール").forEach{MenuRow(it){page=it}}}
   }
   if(page!="得点板") NavigationBar(containerColor=dark){listOf("得点板","チーム管理","試合履歴","成績分析","得点ルール").forEach{NavigationBarItem(selected=page==it,onClick={page=it},icon={Text(when(it){"得点板"->"🏐";"チーム管理"->"👥";"試合履歴"->"📋";"成績分析"->"📊";else->"🏐"})},label={Text(it,fontSize=10.sp)})}}
  }
 }
 if(picker!=null) {
  val otherTeam=if(picker=="A")bName else aName
  val duplicateCustom=custom.trim().isNotEmpty()&&custom.trim()==otherTeam
  AlertDialog(onDismissRequest={picker=null},title={Text(if(picker=="A")"Aチーム選択" else "Bチーム選択")},
   text={Column(Modifier.fillMaxWidth()){
    Text("今回参加するチーム",fontWeight=FontWeight.Bold)
    LazyColumn(Modifier.heightIn(max=210.dp)){items(store.active){name->
     val unavailable=name==otherTeam
     Column {
      Text(name,Modifier.fillMaxWidth().then(if(unavailable)Modifier else Modifier.clickable{if(picker=="A")aName=name else bName=name;picker=null}).padding(10.dp),
       color=if(unavailable)muted else black,fontSize=18.sp)
      Divider()
     }
    }}
    Spacer(Modifier.height(8.dp));OutlinedTextField(custom,{custom=it},label={Text("チーム名を直接入力")},singleLine=true)
    if(duplicateCustom)Text("相手チームと同じ名前は指定できません。",color=Color(0xFFFF8A80),fontSize=12.sp)
    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(keep,{keep=it});Text("登録チームにも追加",fontSize=12.sp)}
   }},
   confirmButton={TextButton(enabled=custom.trim().isNotEmpty()&&!duplicateCustom,onClick={val n=custom.trim();if(picker=="A")aName=n else bName=n;if(keep)save(store.copy(teams=(store.teams+n).distinct(),active=(store.active+n).distinct()));custom="";picker=null}){Text("入力名で決定")}},
   dismissButton={TextButton(onClick={picker=null}){Text("閉じる")}})
 }
}

@Composable fun Board(a:String,b:String,m:Match,s:Store,finalScore:Pair<Int,Int>?,finalResults:List<Pair<Int,Int>>?,onTeam:(String)->Unit,plus:(Int)->Unit,minus:(Int)->Unit,endMatch:()->Unit,onMenu:()->Unit){
 val results=if(m.sets.isNotEmpty())m.sets else finalResults.orEmpty()
 val completedScore=if(m.a==0&&m.b==0)finalScore else null
 BoxWithConstraints(Modifier.fillMaxSize().background(black).padding(horizontal=7.dp, vertical=6.dp)){
  val gap=5.dp
  Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(gap)){
   Row(Modifier.fillMaxWidth().weight(0.19f),horizontalArrangement=Arrangement.spacedBy(gap)){
    TeamPlate(a,Modifier.weight(1f),m.serve==0){onTeam("A")}
    Column(Modifier.weight(1.22f).fillMaxHeight().background(paper,RoundedCornerShape(8.dp)).border(2.dp,Color(0xFF777777),RoundedCornerShape(8.dp)).padding(horizontal=5.dp, vertical=3.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceEvenly){
     if(results.isEmpty())Text("セット結果",color=black,fontSize=14.sp,fontWeight=FontWeight.Bold)
     Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)){
      results.forEachIndexed{i,p->
       Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.fillMaxWidth()){
        Text("第${i+1}セット",color=black,fontSize=14.sp,fontWeight=FontWeight.Bold,maxLines=1)
        Text("${if(p.first>p.second)"○" else "●"}  ${p.first}－${p.second}  ${if(p.first>p.second)"●" else "○"}",color=black,fontSize=18.sp,fontWeight=FontWeight.Black,maxLines=1)
       }
      }
     }
    }
    TeamPlate(b,Modifier.weight(1f),m.serve==1){onTeam("B")}
   }
   Row(Modifier.fillMaxWidth().weight(0.215f),horizontalArrangement=Arrangement.spacedBy(gap)){
    ScoreDigits(completedScore?.first ?: m.a,Modifier.weight(2f))
    Column(Modifier.weight(1.12f).fillMaxHeight().background(paper,RoundedCornerShape(8.dp)).border(2.dp,Color(0xFF777777),RoundedCornerShape(8.dp)).padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
     Text("第${s.number}試合",color=black,fontSize=12.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center)
     HorizontalDivider(Modifier.padding(vertical=4.dp),color=black,thickness=2.dp)
     Text("第${m.sets.size+1}\nセット",color=black,fontSize=15.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center,lineHeight=17.sp)

    }
    ScoreDigits(completedScore?.second ?: m.b,Modifier.weight(2f))
   }
   Spacer(Modifier.weight(0.215f).fillMaxWidth())
   Row(Modifier.fillMaxWidth().weight(0.19f),horizontalArrangement=Arrangement.spacedBy(gap)){
    ScoreAction("+1",gold,Modifier.weight(1f).fillMaxHeight()){plus(0)}
    ScoreAction("−1",paper,Modifier.weight(1f).fillMaxHeight()){minus(0)}
    ScoreAction("+1",gold,Modifier.weight(1f).fillMaxHeight()){plus(1)}
    ScoreAction("−1",paper,Modifier.weight(1f).fillMaxHeight()){minus(1)}
   }
   Row(Modifier.fillMaxWidth().weight(0.16f),horizontalArrangement=Arrangement.spacedBy(gap)){
    Action("試合終了",Modifier.fillMaxWidth().fillMaxHeight(),endMatch)
   }
  }
  IconButton(onClick=onMenu,modifier=Modifier.align(Alignment.TopEnd).padding(1.dp).size(40.dp)){Icon(Icons.Default.Menu,null,tint=Color.White)}
 }
}
@Composable fun ScoreDigits(n:Int,mod:Modifier){
 val digits=n.coerceAtLeast(0).toString().padStart(2,'0').takeLast(2)
 Row(mod.fillMaxHeight(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
  digits.forEach{d->Box(Modifier.weight(1f).fillMaxHeight().background(orange,RoundedCornerShape(8.dp)).border(2.dp,Color(0xFFB65C00),RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){
   Text(d.toString(),color=black,fontSize=94.sp,fontWeight=FontWeight.Black,maxLines=1)
  }}
 }
}
@Composable fun TeamPlate(name:String,mod:Modifier,serve:Boolean,click:()->Unit){Column(mod.fillMaxHeight().background(paper,RoundedCornerShape(8.dp)).border(2.dp,Color.Gray,RoundedCornerShape(8.dp)).clickable{click()}.padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text(name,color=black,fontSize=17.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center,maxLines=2);Text(if(serve)"◀ 🏐" else "🏐 ▶",color=black,fontSize=14.sp)}}
@Composable fun Score(n:Int,mod:Modifier){Box(mod.fillMaxHeight().background(orange,RoundedCornerShape(7.dp)).border(2.dp,Color(0xFFB65C00),RoundedCornerShape(7.dp)),contentAlignment=Alignment.Center){Text(n.toString(),color=black,fontSize=100.sp,fontWeight=FontWeight.Black)}}
@Composable fun ScoreAction(t:String,c:Color,m:Modifier,click:()->Unit){Box(m.height(66.dp).background(c,RoundedCornerShape(8.dp)).clickable{click()},contentAlignment=Alignment.Center){Text(t,color=black,fontSize=32.sp,fontWeight=FontWeight.Black)}}
@Composable fun Action(t:String,m:Modifier,click:()->Unit){Box(m.height(55.dp).border(1.dp,muted,RoundedCornerShape(8.dp)).clickable{click()},contentAlignment=Alignment.Center){Text(t,color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)}}
@Composable fun MenuRow(t:String,click:()->Unit){Text(t,Modifier.fillMaxWidth().padding(vertical=6.dp).background(dark,RoundedCornerShape(8.dp)).clickable{click()}.padding(16.dp),color=Color.White,fontSize=18.sp)}

@Composable fun Teams(s:Store,save:(Store)->Unit){
 var newName by remember{mutableStateOf("")}
 Column(Modifier.fillMaxSize().padding(14.dp)){
  Text("登録チーム",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold);Text("チェックしたチームが試合画面の選択候補になります。",color=muted,fontSize=12.sp)
  Row(verticalAlignment=Alignment.CenterVertically){OutlinedTextField(newName,{newName=it},Modifier.weight(1f),label={Text("チーム名を追加")},singleLine=true);TextButton(onClick={val n=newName.trim();if(n.isNotEmpty())save(s.copy(teams=(s.teams+n).distinct(),active=(s.active+n).distinct()));newName=""}){Text("追加")}}
  LazyColumn{items(s.teams){t->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Checkbox(s.active.contains(t),{v->save(s.copy(active=if(v)(s.active+t).distinct() else s.active-t))});Text(t,Modifier.weight(1f),color=Color.White,fontSize=16.sp);TextButton(onClick={save(s.copy(teams=s.teams-t,active=s.active-t))}){Text("削除",color=Color(0xFFFF8A80))}};HorizontalDivider(color=Color.DarkGray)}}
 }
}
@Composable fun Settings(s:Store,save:(Store)->Unit){
 var showResetConfirm by remember{mutableStateOf(false)}
 Column(Modifier.fillMaxSize().padding(16.dp)){
  Text("得点ルール",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(8.dp));Text("得点ルール",color=muted)
  listOf("小学生3セット","一般3セット","一般5セット","カスタム15点").forEach{r->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(s.rule==r,{save(s.copy(rule=r))});Text(r,color=Color.White)}}
  Row(verticalAlignment=Alignment.CenterVertically){Checkbox(s.deuce,{save(s.copy(deuce=it))});Text("デュースあり（2点差）",color=Color.White)}
  var event by remember(s.event){mutableStateOf(s.event)}
  OutlinedTextField(event,{event=it},Modifier.fillMaxWidth(),label={Text("大会名（任意）")})
  Button(onClick={save(s.copy(event=event))}){Text("大会名を保存")}
  Text("試合番号：第${s.number}試合",color=Color.White,modifier=Modifier.padding(top=16.dp))
  OutlinedButton(onClick={showResetConfirm=true},modifier=Modifier.padding(top=6.dp)){Text("試合番号を第1試合に戻す")}
  Text("データはこの端末内に保存されます。",color=muted,fontSize=12.sp)
 }
 if(showResetConfirm)AlertDialog(onDismissRequest={showResetConfirm=false},
  title={Text("試合番号のリセット")},
  text={Text("試合番号を第1試合に戻しますか？保存済みの試合履歴は削除されません。")},
  confirmButton={TextButton(onClick={save(s.copy(number=1));showResetConfirm=false}){Text("リセット")}},
  dismissButton={TextButton(onClick={showResetConfirm=false}){Text("キャンセル")}})
}
@Composable fun History(games:List<Game>){
 Column(Modifier.fillMaxSize().padding(14.dp)){Text("試合履歴",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
  if(games.isEmpty())Text("試合終了時に結果が保存されます。",color=muted,modifier=Modifier.padding(top=12.dp))
  LazyColumn{items(games){g->Column(Modifier.fillMaxWidth().padding(vertical=5.dp).background(dark,RoundedCornerShape(8.dp)).padding(12.dp)){
   Text("${g.date}  ${g.event}",color=muted,fontSize=11.sp);Text("${g.a}  vs  ${g.b}",color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Bold)
   Text(g.sets.mapIndexed{i,p->"第${i+1}セット ${p.first}-${p.second}"}.joinToString("　"),color=Color.White,fontSize=12.sp);Text("勝者：${g.winner}",color=gold,fontWeight=FontWeight.Bold)
  }}}
 }
}
@Composable fun Analysis(s:Store){
 var selected by remember{mutableStateOf("全チーム")}
 Column(Modifier.fillMaxSize().padding(12.dp)){Text("成績分析",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
  Row(Modifier.horizontalScroll(rememberScrollState())){(listOf("全チーム")+s.teams).forEach{FilterChip(selected==it,{selected=it},label={Text(it,fontSize=11.sp)},modifier=Modifier.padding(end=4.dp))}}
  val names=if(selected=="全チーム")s.teams else listOf(selected)
  LazyColumn{items(names){team->
   val gs=s.games.filter{it.a==team||it.b==team};val w=gs.count{it.winner==team};val l=gs.count{it.winner!=team&&it.winner!="引き分け"}
   val sw=gs.sumOf{g->g.sets.count{p->if(g.a==team)p.first>p.second else p.second>p.first}}
   val sl=gs.sumOf{g->g.sets.count{p->if(g.a==team)p.first<p.second else p.second<p.first}}
   val pf=gs.sumOf{g->g.sets.sumOf{p->if(g.a==team)p.first else p.second}};val pa=gs.sumOf{g->g.sets.sumOf{p->if(g.a==team)p.second else p.first}}
   Column(Modifier.fillMaxWidth().padding(vertical=5.dp).background(dark,RoundedCornerShape(8.dp)).padding(11.dp)){
    Text(team,color=gold,fontSize=18.sp,fontWeight=FontWeight.Bold)
    Text("試合 ${gs.size}　勝 ${w}　敗 ${l}　勝率 ${if(gs.isEmpty())"—" else String.format(Locale.JAPAN,"%.1f%%",w*100.0/gs.size)}",color=Color.White,fontSize=13.sp)
    Text("セット ${sw}勝-${sl}敗　取得率 ${if(sw+sl==0)"—" else String.format(Locale.JAPAN,"%.1f%%",sw*100.0/(sw+sl))}",color=Color.White,fontSize=13.sp)
    Text("得点 ${pf}　失点 ${pa}　得失点差 ${pf-pa}",color=Color.White,fontSize=13.sp)
    val rivals=gs.groupBy{if(it.a==team)it.b else it.a}
    if(rivals.isNotEmpty()){Text("対戦成績",color=muted,fontSize=12.sp);rivals.forEach{(r,rg)->Text("$r：${rg.count{it.winner==team}}勝 ${rg.count{it.winner!=team}}敗",color=Color.White,fontSize=12.sp)}}
    Text("直近5試合：${gs.take(5).joinToString(" ") { if(it.winner==team)"○" else "●" }.ifBlank{"—"}}",color=muted,fontSize=12.sp)
   }
  }}
  Text("保存試合数：${s.games.size}",color=muted,fontSize=11.sp)
 }
}
