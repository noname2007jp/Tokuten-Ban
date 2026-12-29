package jp.noname2007.tokutenban

import android.content.Context
import android.content.res.Configuration
import android.content.pm.ActivityInfo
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
import androidx.compose.ui.platform.LocalConfiguration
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
 val rule:String="小学生3セット", val deuce:Boolean=true, val event:String="", val number:Int=1, val design:String="オレンジ黒")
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
  j.optString("rule","小学生3セット"),j.optBoolean("deuce",true),j.optString("event"),j.optInt("number",1),j.optString("design","オレンジ黒"))
} catch(_:Exception){Store()}
}
private fun writeStore(c:Context,s:Store){
 val j=JSONObject().put("teams",JSONArray(s.teams)).put("active",JSONArray(s.active)).put("rule",s.rule)
  .put("deuce",s.deuce).put("event",s.event).put("number",s.number).put("design",s.design)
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
 SideEffect {
  val activity = ctx as? ComponentActivity
  activity?.requestedOrientation = if(page=="得点板") ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
 }
 var aName by remember{mutableStateOf("Aチーム")};var bName by remember{mutableStateOf("Bチーム")}
 var match by remember{mutableStateOf(Match())}
 var finalScore by remember{mutableStateOf<Pair<Int,Int>?>(null)}
 var finalResults by remember{mutableStateOf<List<Pair<Int,Int>>?>(null)}
 var awaitingNextSet by remember{mutableStateOf(false)}
 var matchFinished by remember{mutableStateOf(false)}
 var showEndConfirm by remember{mutableStateOf(false)}
 var showNumberDialog by remember{mutableStateOf(false)}
 var numberInput by remember{mutableStateOf(store.number.toString())}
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
   Box(Modifier.weight(1f).fillMaxWidth()){
    when(page){
     "得点板"->Box(Modifier.fillMaxSize()){
      Board(aName,bName,match,store,finalScore,finalResults,matchFinished,{picker=it},{point(it,1)},{point(it,-1)},{showEndConfirm=true},{numberInput=store.number.toString();showNumberDialog=true},{page="メニュー"})
     }
     "チーム管理"->Teams(store,::save)
     "試合履歴"->History(store.games)
     "成績分析"->Analysis(store)
     "得点ルール"->Settings(store,::save)
     "得点表示デザイン"->DisplayDesign(store,::save)
     else->Column(Modifier.fillMaxSize().padding(16.dp)){listOf("得点板","チーム管理","試合履歴","成績分析","得点ルール","得点表示デザイン").forEach{MenuRow(it){page=it}}}
    }
   }
   if(page!="得点板") {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val navItems = listOf("得点板","チーム管理","試合履歴","成績分析","得点ルール","得点表示デザイン")
    Row(Modifier.fillMaxWidth().height(if(isLandscape)40.dp else 64.dp).background(dark),verticalAlignment=Alignment.CenterVertically) {
     navItems.forEach { item ->
      Column(Modifier.weight(1f).fillMaxHeight().clickable{page=item}.padding(vertical=if(isLandscape)2.dp else 6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
       Text(when(item){"得点板"->"🏐";"チーム管理"->"👥";"試合履歴"->"📋";"成績分析"->"📊";"得点ルール"->"⚙️";else->"🎨"},fontSize=if(isLandscape)18.sp else 20.sp)
       if(!isLandscape) Text(if(item=="得点表示デザイン")"デザイン" else item,color=if(page==item)orange else Color.White,fontSize=10.sp,maxLines=1)
      }
     }
    }
   }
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
 if(showEndConfirm)AlertDialog(onDismissRequest={showEndConfirm=false},
  title={Text("試合終了の確認")},text={Text("この試合を終了して結果を保存しますか？")},
  confirmButton={TextButton(onClick={endMatch();showEndConfirm=false}){Text("試合終了")}},
  dismissButton={TextButton(onClick={showEndConfirm=false}){Text("続ける")}})
 if(showNumberDialog)AlertDialog(onDismissRequest={showNumberDialog=false},
  title={Text("試合番号の設定")},
  text={Column {
   Text("次の試合番号を入力してください。")
   OutlinedTextField(numberInput,{numberInput=it.filter{ch->ch.isDigit()}},label={Text("試合番号")},singleLine=true)
  }},
  confirmButton={TextButton(enabled=(numberInput.toIntOrNull() ?: 0)>0,onClick={val n=numberInput.toIntOrNull() ?: store.number;save(store.copy(number=n));showNumberDialog=false}){Text("設定")}},
  dismissButton={TextButton(onClick={save(store.copy(number=1));numberInput="1";showNumberDialog=false}){Text("第1試合に戻す")}})

}


@Composable fun Board(
 a:String,b:String,m:Match,s:Store,finalScore:Pair<Int,Int>?,finalResults:List<Pair<Int,Int>>?,matchFinished:Boolean,
 onTeam:(String)->Unit,plus:(Int)->Unit,minus:(Int)->Unit,
 onFinishRequest:()->Unit,onNumberClick:()->Unit,onMenu:()->Unit
){
 val results=if(m.sets.isNotEmpty())m.sets else finalResults.orEmpty()
 val completedScore=if(m.a==0&&m.b==0)finalScore else null
 val latestSetWinner=results.lastOrNull()?.let{if(it.first>it.second)0 else if(it.second>it.first)1 else -1} ?: -1
 val matchWinner=if(matchFinished){val aw=results.count{it.first>it.second};val bw=results.count{it.second>it.first};if(aw>bw)0 else if(bw>aw)1 else -1}else -1
 val showWinnerFrame=completedScore!=null
 val winnerA=showWinnerFrame&&(if(matchWinner>=0)matchWinner==0 else latestSetWinner==0)
 val winnerB=showWinnerFrame&&(if(matchWinner>=0)matchWinner==1 else latestSetWinner==1)
 BoxWithConstraints(Modifier.fillMaxSize().background(black).padding(7.dp)){
  val landscape=maxWidth>maxHeight
  if(landscape){
   Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
    ScoreSide(a,completedScore?.first?:m.a,m.serve==0,Modifier.weight(1f),plus={plus(0)},minus={minus(0)},teamClick={onTeam("A")},winner=winnerA,design=s.design)
    Column(Modifier.weight(0.92f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
     ResultsPanel(results,Modifier.weight(1f).fillMaxWidth(),onFinishRequest)
     MatchNumberPanel(s.number,m.sets.size+1,Modifier.fillMaxWidth().weight(0.55f),onNumberClick)
    }
    ScoreSide(b,completedScore?.second?:m.b,m.serve==1,Modifier.weight(1f),plus={plus(1)},minus={minus(1)},teamClick={onTeam("B")},winner=winnerB,design=s.design)
   }
  }else{
   Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(6.dp)){
    Row(Modifier.fillMaxWidth().weight(0.22f),horizontalArrangement=Arrangement.spacedBy(6.dp)){
     TeamPlate(a,Modifier.weight(1f),m.serve==0,winnerA){onTeam("A")}
     ResultsPanel(results,Modifier.weight(1.35f).fillMaxHeight(),onFinishRequest)
     TeamPlate(b,Modifier.weight(1f),m.serve==1,winnerB){onTeam("B")}
    }
    Row(Modifier.fillMaxWidth().weight(0.66f),horizontalArrangement=Arrangement.spacedBy(6.dp)){
     ScoreSide(a,completedScore?.first?:m.a,m.serve==0,Modifier.weight(1f),plus={plus(0)},minus={minus(0)},teamClick={onTeam("A")},showTeam=false,winner=winnerA,compactScore=true,design=s.design)
     MatchNumberPanel(s.number,m.sets.size+1,Modifier.weight(0.55f).fillMaxHeight(0.33f).align(Alignment.Top),onNumberClick)
     ScoreSide(b,completedScore?.second?:m.b,m.serve==1,Modifier.weight(1f),plus={plus(1)},minus={minus(1)},teamClick={onTeam("B")},showTeam=false,winner=winnerB,compactScore=true,design=s.design)
    }
   }
  }
  IconButton(onClick=onMenu,modifier=Modifier.align(Alignment.TopEnd).size(38.dp)){Icon(Icons.Default.Menu,null,tint=Color.White)}
 }
}
@Composable private fun ScoreSide(name:String,score:Int,serve:Boolean,modifier:Modifier,plus:()->Unit,minus:()->Unit,teamClick:()->Unit,showTeam:Boolean=true,winner:Boolean=false,compactScore:Boolean=false,design:String){
 Column(modifier,horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)){
  if(showTeam)TeamPlate(name,Modifier.fillMaxWidth().weight(0.20f),serve,winner,teamClick)
  if(compactScore)ScoreDigits(score,Modifier.fillMaxWidth().fillMaxHeight(0.33f),plus,design) else ScoreDigits(score,Modifier.fillMaxWidth().weight(1f),plus,design)
  Box(Modifier.fillMaxWidth().height(42.dp).background(dark,RoundedCornerShape(7.dp)).border(1.dp,Color.White,RoundedCornerShape(7.dp)).clickable{minus()},contentAlignment=Alignment.Center){
   Text("▽",color=paper,fontSize=27.sp,fontWeight=FontWeight.Black)
  }
 }
}
@Composable private fun ResultsPanel(results:List<Pair<Int,Int>>,modifier:Modifier,onClick:()->Unit){
 Column(modifier.background(paper,RoundedCornerShape(8.dp)).border(2.dp,Color.White,RoundedCornerShape(8.dp)).clickable{onClick()}.padding(5.dp),
  horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
   Text("セット結果",color=black,fontSize=11.sp,fontWeight=FontWeight.Bold,maxLines=1)
   Spacer(Modifier.width(3.dp))
   Text("(タップで終了)",color=black,fontSize=8.sp,fontWeight=FontWeight.Bold,maxLines=1)
  }
  Column(Modifier.fillMaxWidth().weight(1f,false).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(2.dp)){
   results.forEachIndexed{i,p->
    Column(horizontalAlignment=Alignment.CenterHorizontally){
     Text("第${i+1}セット",color=black,fontSize=12.sp,fontWeight=FontWeight.Bold,maxLines=1)
     Text("${if(p.first>p.second)"○" else "●"}  ${p.first}－${p.second}  ${if(p.first>p.second)"●" else "○"}",color=black,fontSize=16.sp,fontWeight=FontWeight.Black,maxLines=1)
    }
   }
  }
 }
}
@Composable private fun MatchNumberPanel(number:Int,setNumber:Int,modifier:Modifier,onClick:()->Unit){
 Column(modifier.background(paper,RoundedCornerShape(8.dp)).border(2.dp,Color.White,RoundedCornerShape(8.dp)).clickable{onClick()}.padding(4.dp),
  horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
  Text("第${number}試合",color=black,fontSize=16.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center)
  HorizontalDivider(Modifier.padding(vertical=4.dp),color=black,thickness=2.dp)
  Text("第${setNumber}セット",color=black,fontSize=15.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center)
  Text("タップで番号変更",color=Color.DarkGray,fontSize=9.sp)
 }
}

@Composable fun ScoreDigits(n:Int,mod:Modifier,onPlus:()->Unit,design:String){
 val digits=n.coerceAtLeast(0).toString().padStart(2,'0').takeLast(2)
 val scoreBg=when(design){"デジタル表示"->Color(0xFF06131A);"黒板とチョーク"->Color(0xFF174B3D);else->orange}
 val scoreFg=when(design){"デジタル表示"->Color(0xFF67F5E2);"黒板とチョーク"->Color(0xFFF4F0D8);else->black}
 val border=if(design=="オレンジ黒"||design=="以前の状態に戻す")Color(0xFFB65C00) else Color.White
 Row(mod.fillMaxHeight().clickable{onPlus()},horizontalArrangement=Arrangement.spacedBy(3.dp)){
  digits.forEach{d->BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().background(scoreBg,RoundedCornerShape(8.dp)).border(2.dp,border,RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){
   val font=(maxHeight.value*0.72f).coerceAtMost(maxWidth.value*0.95f).coerceIn(18f,110f)
   Text(d.toString(),color=scoreFg,fontSize=font.sp,fontWeight=FontWeight.Black,maxLines=1,fontFamily=if(design=="デジタル表示")androidx.compose.ui.text.font.FontFamily.Monospace else androidx.compose.ui.text.font.FontFamily.Default)
  }}
 }
}
@Composable fun TeamPlate(name:String,mod:Modifier,serve:Boolean,winner:Boolean=false,click:()->Unit){Column(mod.fillMaxHeight().background(paper,RoundedCornerShape(8.dp)).border(if(winner)4.dp else 2.dp,if(winner)Color.Red else Color.White,RoundedCornerShape(8.dp)).clickable{click()}.padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text(name,color=black,fontSize=17.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center,maxLines=2);Text(if(serve)"◀ 🏐" else "🏐 ▶",color=black,fontSize=14.sp)}}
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
 var event by remember(s.event){mutableStateOf(s.event)}
 BoxWithConstraints(Modifier.fillMaxSize()){
  val landscape=maxWidth>maxHeight
  if(landscape){
   Row(Modifier.fillMaxWidth().heightIn(min=maxHeight).verticalScroll(rememberScrollState()).padding(horizontal=18.dp, vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(24.dp)){
    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)){
     Text("得点ルール",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
     listOf("小学生3セット","一般3セット","一般5セット","カスタム15点").forEach{r->
      Row(verticalAlignment=Alignment.CenterVertically){
       RadioButton(s.rule==r,{save(s.copy(rule=r))})
       Text(r,color=Color.White,fontSize=14.sp)
      }
     }
     Row(verticalAlignment=Alignment.CenterVertically){
      Checkbox(s.deuce,{save(s.copy(deuce=it))})
      Text("デュースあり（2点差）",color=Color.White,fontSize=14.sp)
     }
    }
    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)){
     Text("大会・試合番号",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.Bold)
     OutlinedTextField(event,{event=it},Modifier.fillMaxWidth(),label={Text("大会名（任意）")},singleLine=true)
     Button(onClick={save(s.copy(event=event))},contentPadding=PaddingValues(horizontal=14.dp,vertical=6.dp)){Text("大会名を保存")}
     Text("試合番号：第${s.number}試合",color=Color.White,fontSize=14.sp)
     OutlinedButton(onClick={showResetConfirm=true},contentPadding=PaddingValues(horizontal=12.dp,vertical=5.dp)){Text("試合番号を第1試合に戻す",fontSize=12.sp)}
     Text("データはこの端末内に保存されます。",color=muted,fontSize=11.sp)
    }
   }
  }else{
   Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)){
    Text("得点ルール",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(8.dp));Text("得点ルール",color=muted)
    listOf("小学生3セット","一般3セット","一般5セット","カスタム15点").forEach{r->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(s.rule==r,{save(s.copy(rule=r))});Text(r,color=Color.White)}}
    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(s.deuce,{save(s.copy(deuce=it))});Text("デュースあり（2点差）",color=Color.White)}
    OutlinedTextField(event,{event=it},Modifier.fillMaxWidth(),label={Text("大会名（任意）")})
    Button(onClick={save(s.copy(event=event))}){Text("大会名を保存")}
    Text("試合番号：第${s.number}試合",color=Color.White,modifier=Modifier.padding(top=16.dp))
    OutlinedButton(onClick={showResetConfirm=true},modifier=Modifier.padding(top=6.dp)){Text("試合番号を第1試合に戻す")}
    Text("データはこの端末内に保存されます。",color=muted,fontSize=12.sp)
   }
  }
 }
 if(showResetConfirm)AlertDialog(onDismissRequest={showResetConfirm=false},
  title={Text("試合番号のリセット")},
  text={Text("試合番号を第1試合に戻しますか？保存済みの試合履歴は削除されません。")},
  confirmButton={TextButton(onClick={save(s.copy(number=1));showResetConfirm=false}){Text("リセット")}},
  dismissButton={TextButton(onClick={showResetConfirm=false}){Text("キャンセル")}})
}
@Composable fun DisplayDesign(s:Store,save:(Store)->Unit){
 BoxWithConstraints(Modifier.fillMaxSize()){
  val landscape=maxWidth>maxHeight
  if(landscape){
   Row(Modifier.fillMaxWidth().heightIn(min=maxHeight).verticalScroll(rememberScrollState()).padding(horizontal=18.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(24.dp),verticalAlignment=Alignment.CenterVertically){
    Column(Modifier.weight(1f)){
     Text("得点表示デザイン",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
     Spacer(Modifier.height(8.dp))
     Text("変更されるのは左右の得点表示部分だけです。その他の枠やボタンは従来のデザインのままです。",color=muted,fontSize=12.sp)
    }
    Column(Modifier.weight(1f)){
     listOf("オレンジ黒","デジタル表示","黒板とチョーク").forEach{d->
      Row(Modifier.fillMaxWidth().clickable{save(s.copy(design=d))}.padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
       RadioButton(s.design==d,{save(s.copy(design=d))})
       Text(when(d){"オレンジ黒"->"1. 以前の状態に戻す";"デジタル表示"->"2. デジタル表示";else->"3. 黒板とチョーク"},color=Color.White,fontSize=14.sp)
      }
     }
    }
   }
  }else{
   Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)){
    Text("得点表示デザイン",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Text("変更されるのは左右の得点表示部分だけです。チーム枠、セット結果枠、試合・セット番号枠、減点ボタンなどは従来のデザインのままです。",color=muted,fontSize=13.sp)
    Spacer(Modifier.height(16.dp))
    listOf("オレンジ黒","デジタル表示","黒板とチョーク").forEach{d->
     Row(Modifier.fillMaxWidth().clickable{save(s.copy(design=d))}.padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
      RadioButton(s.design==d,{save(s.copy(design=d))})
      Text(when(d){"オレンジ黒"->"1. 以前の状態に戻す";"デジタル表示"->"2. デジタル表示";else->"3. 黒板とチョーク"},color=Color.White)
     }
    }
   }
  }
 }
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
