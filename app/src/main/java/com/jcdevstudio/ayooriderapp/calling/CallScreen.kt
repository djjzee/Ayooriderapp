package com.jcdevstudio.ayooriderapp.calling

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jcdevstudio.ayooriderapp.R

private object CallColors {
    val purple=Color(0xFF974DE8)
    val deepPurple=Color(0xFF7028B8)
    val dark=Color(0xFF10111D)
    val darkControl=Color(0xFF292B3B)
    val light=Color(0xFFF7F8FC)
    val red=Color(0xFFEA3545)
}

@Composable
fun InternetCallScreen(dark:Boolean,onAnswer:()->Unit,onMinimize:()->Unit) {
    val state by CallEngine.view.collectAsState()
    var displaySeconds by remember { mutableLongStateOf(state.seconds) }
    LaunchedEffect(state.seconds,state.active,state.status){displaySeconds=state.seconds;while(state.active && state.status=="Connected"){kotlinx.coroutines.delay(1000);displaySeconds++}}
    var showMessages by rememberSaveable { mutableStateOf(false) }
    BackHandler { if(showMessages)showMessages=false else onMinimize() }
    val colors=if(dark)darkColorScheme(primary=CallColors.purple,background=CallColors.dark,surface=CallColors.darkControl)else lightColorScheme(primary=CallColors.deepPurple,background=CallColors.light)
    MaterialTheme(colorScheme=colors) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val token = CallApi.token(context)
        if (showMessages && token != null && state.service == "order" && state.bookingId > 0 && state.role in listOf("customer", "rider")) {
            com.jcdevstudio.ayooriderapp.ui.theme.AyooriderappTheme(themeMode=if(dark) com.jcdevstudio.ayooriderapp.ui.theme.AyooThemeMode.DARK else com.jcdevstudio.ayooriderapp.ui.theme.AyooThemeMode.LIGHT) { com.jcdevstudio.ayooriderapp.ui.RiderCallOrderChat(token, state.bookingId, state.name, onBack={showMessages=false}) }
        } else Surface(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                val mascotSize=if(maxHeight<480.dp)96.dp else (maxHeight*0.31f).coerceIn(144.dp,236.dp)
                Canvas(Modifier.fillMaxSize()) {
                    val center=androidx.compose.ui.geometry.Offset(size.width/2,size.height*0.38f)
                    drawCircle(Brush.radialGradient(listOf(CallColors.purple.copy(alpha=if(dark)0.14f else 0.08f),Color.Transparent),center,size.width*0.72f),radius=size.width*0.72f,center=center)
                    for(i in 0..2){val y=size.height*(0.68f+i*0.023f);val wave=Path().apply{moveTo(-20f,y);cubicTo(size.width*0.23f,y-110,size.width*0.38f,y+125,size.width*0.59f,y+25);cubicTo(size.width*0.78f,y-90,size.width*0.9f,y-95,size.width+20,y-70);lineTo(size.width+20,y-32);cubicTo(size.width*0.74f,y-40,size.width*0.65f,y+135,size.width*0.42f,y+45);cubicTo(size.width*0.19f,y-55,size.width*0.12f,y+15,-20f,y+22);close()};drawPath(wave,Brush.verticalGradient(listOf(CallColors.purple.copy(alpha=0.18f-i*0.04f),Color.Transparent),y-110,y+120))}
                }
                Column(Modifier.fillMaxSize().padding(horizontal=16.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth().height(80.dp),verticalAlignment=Alignment.CenterVertically) {
                        IconButton(onClick=onMinimize){Icon(painterResource(R.drawable.ic_call_back),"Minimize call")}
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){Text("AYOO",fontSize=30.sp,fontWeight=FontWeight.Black);Text("Internet Call",fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                        Spacer(Modifier.size(48.dp))
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                        Image(painterResource(R.drawable.ayoo_login_brand),"AYOO mascot",Modifier.size(mascotSize),contentScale=ContentScale.Fit)
                        Spacer(Modifier.height(14.dp))
                        Text(state.name.ifBlank{"AYOO Internet Call"},fontSize=28.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,maxLines=2,overflow=TextOverflow.Ellipsis)
                        Text(when(state.role){"admin"->"AYOO Support";"rider"->"Rider";"customer"->"Customer";else->"Private internet audio"},Modifier.padding(top=5.dp),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=17.sp)
                        Row(Modifier.padding(top=20.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                            if(state.active)Canvas(Modifier.size(26.dp,24.dp)){val heights=listOf(0.3f,0.65f,1f,0.72f,0.4f);heights.forEachIndexed{i,h->drawRoundRect(CallColors.purple,topLeft=androidx.compose.ui.geometry.Offset(i*size.width/5,size.height*(1-h)/2),size=androidx.compose.ui.geometry.Size(size.width/8,size.height*h),cornerRadius=androidx.compose.ui.geometry.CornerRadius(4f))}}
                            Text(if(state.status=="Connected")"%02d:%02d".format(displaySeconds/60,displaySeconds%60)else state.status,fontSize=21.sp,textAlign=TextAlign.Center)
                        }
                        Text(if(state.audioPaused)"Audio paused by another app" else if(state.bitrate==CallAudioPolicy.WEAK_BPS)"Weak connection · saving data" else "Data-saving voice",Modifier.padding(top=10.dp),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        if(state.notice.isNotBlank())Text(state.notice,Modifier.padding(top=4.dp),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,textAlign=TextAlign.Center)
                        Spacer(Modifier.height(24.dp))
                    }
                    if(state.canAnswer)Button(onClick=onAnswer,Modifier.fillMaxWidth().heightIn(min=52.dp).padding(bottom=8.dp),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF25866B))){Icon(painterResource(R.drawable.ic_call_answer),null);Spacer(Modifier.width(10.dp));Text("Answer")}
                    Row(Modifier.fillMaxWidth().padding(top=12.dp,bottom=24.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.Top) {
                        CallControl(if(state.muted)"Unmute" else "Mute",if(state.muted)R.drawable.ic_call_mic_off else R.drawable.ic_call_mic,enabled=state.active&&!state.canAnswer,selected=state.muted,dark=dark,onClick={CallEngine.mute()})
                        CallControl(if(state.canAnswer)"Decline" else if(state.active||state.starting)"Cancel" else "Close",R.drawable.ic_call_end,enabled=true,danger=true,dark=dark,onClick={if(state.active||state.starting)CallEngine.end(if(state.canAnswer)"decline" else if(state.status=="Calling…")"cancel" else "end")else onMinimize()})
                        CallControl("Speaker",R.drawable.ic_call_speaker,enabled=state.active&&!state.canAnswer,selected=state.speaker,dark=dark,onClick={CallEngine.speaker()})
                        CallControl("Message",R.drawable.ic_call_message,enabled=state.active && token!=null && state.service=="order" && state.bookingId>0 && state.role in listOf("customer","rider"),selected=showMessages,dark=dark,onClick={showMessages=true})
                    }
                }
            }
        }
    }
}

@Composable private fun RowScope.CallControl(label:String,icon:Int,enabled:Boolean,selected:Boolean=false,danger:Boolean=false,dark:Boolean,onClick:()->Unit){
    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
        val background=when{danger->CallColors.red;selected->CallColors.purple;dark->CallColors.darkControl;else->Color(0xFFE8E5F1)}
        FilledIconButton(onClick=onClick,enabled=enabled,modifier=Modifier.size(if(danger)72.dp else 62.dp),shape=CircleShape,colors=IconButtonDefaults.filledIconButtonColors(containerColor=background,contentColor=if(dark||selected||danger)Color.White else CallColors.deepPurple,disabledContainerColor=background.copy(alpha=0.4f),disabledContentColor=MaterialTheme.colorScheme.onSurface.copy(alpha=0.35f))){Icon(painterResource(icon),label,Modifier.size(28.dp))}
        Text(label,Modifier.padding(top=9.dp),fontSize=11.sp,maxLines=2,textAlign=TextAlign.Center)
    }
}

