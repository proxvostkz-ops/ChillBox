package com.chill.box.city

import com.chill.box.core.hostSafePadding
import com.chill.box.core.StarEconomy

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.chill.box.core.*
import kotlin.math.roundToInt

internal fun Plan.title(ru:Boolean)=if(ru)this.ru else en
internal fun Plan.label(ru:Boolean)=if(ru)hint else tip
internal fun Double.fmt()=String.format(java.util.Locale.ROOT,"%.1f",this)
internal fun titleOf(id:Int,ru:Boolean)=when(id){
    0->t("Свободный участок","Empty lot")
    63->t("Ратуша","City Hall")
    else->requireNotNull(townPlan(id)).title(ru)
}

@Composable internal fun Board(town:Town,modifier:Modifier,selected:Int=-1,ghost:Int=-1,reset:Int=0,onTile:(Int,Boolean)->Unit){
    val p=LocalAppPalette.current
    val painter=remember(p.visualStyle,p.theme){TownArt(p.visualStyle,p.theme,streaming=true)}
    val revision=remember(painter){mutableIntStateOf(0)}
    LaunchedEffect(painter){painter.prepareVisible { revision.intValue++ }}
    val n=town.n
    var zoom by remember(n,reset){mutableFloatStateOf(1f)}
    var drag by remember(n,reset){mutableStateOf(Offset.Zero)}
    val handler by rememberUpdatedState(onTile)
    fun fit(w:Float,h:Float)=minOf(w/(100*n+12),h/(50*n+128))
    fun locate(point:Offset,sz:IntSize,long:Boolean){
        val s=fit(sz.width.toFloat(),sz.height.toFloat())*zoom
        if(s<=0)return
        val x=(point.x-sz.width/2f-drag.x)/s/50
        val y=(point.y-sz.height/2f-drag.y)/s/25-1.6f+n-1
        val col=((y+x)/2).roundToInt()
        val row=((y-x)/2).roundToInt()
        if(col in 0 until n && row in 0 until n)handler(row*n+col,long)
    }
    Canvas(modifier.background(p.recessedFill,p.shape(22.dp))
        .pointerInput(n,reset){
            detectTransformGestures{center,pan,factor,_->
                val next=(zoom*factor).coerceIn(.55f,n*.625f)
                val a=center-Offset(size.width/2f,size.height/2f)
                val newDrag=a+(drag-a)*(next/zoom)+pan
                val scale=fit(size.width.toFloat(),size.height.toFloat())*next
                val edgeX=(n-1)*50*scale
                val edgeY=(n-1)*25*scale
                drag=Offset(newDrag.x.coerceIn(-edgeX,edgeX),
                    newDrag.y.coerceIn(-edgeY-40*scale,edgeY+40*scale))
                zoom=next
            }
        }.pointerInput(n,reset){
            detectTapGestures(onLongPress={locate(it,size,true)},onTap={locate(it,size,false)})
        }){
        // Read only during drawing, so a finished batch never recomposes the UI.
        revision.intValue
        val s=fit(size.width,size.height)*zoom
        if(s>0){
            val c=drawContext.canvas.nativeCanvas
            c.save()
            c.clipRect(0f,0f,size.width,size.height)
            painter.draw(c,town,s,size.width/2+drag.x,size.height/2+drag.y+40*s,selected,ghost)
            c.restore()
        }
    }
}

@Composable fun TownRoot(hub:HubSettingsViewModel,demoOnly:Boolean=false,exit:()->Unit){
    val store=hub.townStore
    val a=store.access
    val ctx=LocalContext.current
    val settings by hub.settings.collectAsState()
    val ru=settings.language==AppLanguage.RU
    val p=LocalAppPalette.current
    val demo=remember{Town()}
    var park by rememberSaveable{mutableIntStateOf(44)}
    val sample=remember(park){demo.starter(park)}
    LaunchedEffect(store){if (!demoOnly) hub.visitTown()}
    BackHandler(onBack=exit)
    TactileBackground{
        if(!demoOnly && (a.unlocked || hub.hasLocalTown())){
            TownWorld(hub,ru,park,readOnly=!a.unlocked,exit=exit)
        }else Column(Modifier.fillMaxSize().hostSafePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp), horizontalAlignment=Alignment.CenterHorizontally){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                TactileSecondaryButton(tr("← Назад","← Back"),onClick=exit,compact=true)
                TownPanel(Modifier.weight(1f).padding(horizontal=7.dp)){
                    Text("ChillTown",fontWeight=FontWeight.Black,fontSize=if(p.isRetro)15.sp else 19.sp,color=p.textPrimary)
                }
                if(settings.isMascotWidgetVisible) ChillMascotImage(MascotPose.PLAY_INVITE,58.dp)
            }
            Label(tr("Пломбирный переулок","Ice Cream Lane"),true)
            Label(tr("Где посадим деревья? Переставь сквер и посмотри, как изменится выпуск.","Where should the trees go? Move the park and watch the output."))
            Board(sample,Modifier.fillMaxWidth().heightIn(max=330.dp).aspectRatio(1.6f),park){_,_->}
            Strip{
                listOf(21,42,44).forEachIndexed{i,id->
                    TownChoice(if(ru)listOf("В стороне","У дачи","Между ними")[i] else listOf("Far away","By the house","Between them")[i],id==park){park=id}
                }
            }
            SharedHudPill(fillWidth=true){
                StudioStatusText(tr("▣ Пробный квартал  •  Выпуск ","▣ Try a block  •  Output ")+sample.stats.output.fmt(),
                    accent=false,fontSizeSp=14,maxLines=2)
            }
            Label(tr("ChillTown — градостроитель с 57 обычными и 8 коллекционными постройками от улицы до столицы 24×24. Все 8 головоломок навсегда бесплатны и без рекламы.",
                "ChillTown is a city builder with 57 regular buildings and 8 collectibles from a quiet lane to a 24×24 capital. All eight puzzles stay free and ad-free forever."))
            Label(tr("Premium сразу дарит +${StarEconomy.PREMIUM_GIFT} ⭐ и открывает город и облачные сохранения Google Диска.","Premium immediately grants +${StarEconomy.PREMIUM_GIFT} ⭐ and unlocks the city and Google Drive cloud saves."))
            PremiumCheckout(store)
        }
    }
}

@Composable internal fun Catalog(town:Town,ru:Boolean,rewards:Map<Int,PrizeProgress>,close:()->Unit,select:(Plan)->Unit){
    var term by remember{mutableStateOf("")}
    var group by remember{mutableIntStateOf(0)}
    val categories=if(ru)listOf("Все","Дороги","Энергия","Торговля","Жильё","Заводы","Среда","Чудеса","Коллекция")
        else listOf("All","Transit","Utilities","Shops","Homes","Industry","Parks","Wonders","Collection")
    val ranges=listOf(1..LAST_TOWN_PLAN,1..8,9..15,16..24,25..32,33..40,41..47,48..54,collectibleIds)
    val context=LocalContext.current
    val p=LocalAppPalette.current
    val art=remember(p.visualStyle,p.theme){TownArt(p.visualStyle,p.theme)}
    TownDialog(close,wide=true){
        Column(Modifier.fillMaxWidth().fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                SharedIconButton(label="←",buttonSize=44.dp,onClick=close)
                Label(tr("Постройки · 65","Buildings · 65"),true)
            }
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(top=4.dp,bottom=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                item { Entry(term,tr("Поиск","Search")){term=it.take(60)} }
                item { Strip{categories.forEachIndexed{i,name->TownChoice(name,group==i){group=i}}} }
                item { HorizontalDivider(color=p.border.copy(alpha=0.32f),thickness=1.dp) }
                items(townPlans.filter{(group == 0 || it.id in ranges[group] || group == 2 && it.id == WASTE_PLANT || group == 6 && it.id in 55..56) &&
                    it.title(ru).contains(term.trim(),true)},key={it.id}){item->
                    val prize = rewards[item.id]
                    val exists=isTownLandmark(item.id) && town.cells.any{it.id==item.id}
                    TownPanel(Modifier.fillMaxWidth(),click={
                        if(prize?.level == 0) Toast.makeText(context,prize.status(ru),Toast.LENGTH_SHORT).show()
                        else if(exists)Toast.makeText(context,t("Уже построено","Already built"),Toast.LENGTH_SHORT).show() else select(item)
                    }){
                      Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Canvas(Modifier.size(50.dp)){
                            val c=drawContext.canvas.nativeCanvas
                            if (prize != null) { art.portrait(c,Lot(item.id,prize.level.coerceAtLeast(1)),size.width,size.height); return@Canvas }
                            c.save();c.translate(size.width/2,size.height*.74f)
                            val f=size.width/117
                            c.scale(f,f)
                            art.icon(c,item.id)
                            c.restore()
                        }
                        Column(Modifier.weight(1f).padding(start=6.dp)){
                            Label(item.title(ru),true)
                            if(exists)Label(tr("Уже есть","Already built"))
                            else if(prize != null) Label(if(prize.level == 0) tr("Пока закрыто","Locked") else tr("Поставить бесплатно","Place for free"))
                            else Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                ChillVectorIcon(ChillIconType.STAR,size=16.dp)
                                Text("${item.cost}   ·   +${item.base}",color=p.textPrimary,fontWeight=FontWeight.ExtraBold,fontSize=14.sp)
                            }
                            Label(item.label(ru))
                            if (prize != null) {
                                Label(prize.status(ru))
                                Label(tr("Рубежи", "Milestones") + " · " + prize.prize.goals.joinToString(" / "))
                            } else Label(tr("Уровни II и III","Levels II and III")+"  +"+Lot(item.id).upgrade+" / +"+Lot(item.id,2).upgrade)
                        }
                      }
                    }
                }
            }
        }
    }
}


@Composable internal fun PremiumCheckout(store: TownStore) {
    val a = store.access
    val ctx = LocalContext.current
    val act = generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }
        .filterIsInstance<Activity>()
        .firstOrNull()
    when (a.status) {
        PayStatus.TEST, PayStatus.MISSING -> {
            TestEntry(store)
        }
        PayStatus.READY, PayStatus.CANCELLED -> {
            if (a.status == PayStatus.CANCELLED) Label(tr("Оформление отменено", "Subscription cancelled"))
            a.yearlyPrice?.let { price ->
                Action(tr("⭐ Годовая • $price / год", "⭐ Yearly • $price / yr"), primary = true) {
                    act?.let { store.buy(it, SubscriptionPlan.YEARLY) }
                }
            }
            a.monthlyPrice?.let { price ->
                Action(tr("Месячная • $price / мес", "Monthly • $price / mo")) {
                    act?.let { store.buy(it, SubscriptionPlan.MONTHLY) }
                }
            }
        }
        PayStatus.PENDING -> Label(tr("Ждём подтверждения оплаты", "Payment pending"))
        PayStatus.OFFLINE, PayStatus.ERROR -> Label(tr("Магазин недоступен. Попробуй восстановить подписку позже.", "Store unavailable. Try restoring later."))
        else -> Label(tr("Проверяю подписку…", "Checking subscription…"))
    }
    if (a.status != PayStatus.TEST && a.status != PayStatus.MISSING) {
        Action(tr("Восстановить подписку", "Restore subscription")) { store.restore() }
    }
}
