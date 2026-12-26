package com.chill.box.city

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.chill.box.core.*
import kotlinx.coroutines.*

@Composable
internal fun TownWorld(hub:HubSettingsViewModel,ru:Boolean,park:Int,exit:()->Unit){
    val ctx=LocalContext.current
    val cfg=LocalConfiguration.current
    val isWideModal=cfg.screenWidthDp>=580 && cfg.screenWidthDp>cfg.screenHeightDp
    val isShortH=cfg.screenHeightDp<520
    val palette=LocalAppPalette.current
    val scope=rememberCoroutineScope()
    val stars by hub.stars.collectAsState()
    val townName by hub.townName.collectAsState()
    val settings by hub.settings.collectAsState()
    var saved by remember{mutableStateOf(runCatching{hub.readTown()}.getOrNull())}
    val original=saved
    if(original==null){
        Sheet(tr("Город не прочитан","Save unavailable"),exit){
            Label(tr("Сохранение оставлено без изменений.","Your save has been left intact."))
        }
        return
    }
    var now by remember{mutableLongStateOf(System.currentTimeMillis())}
    LifecycleResumeEffect(Unit){now=System.currentTimeMillis();onPauseOrDispose{}}
    var guest by remember{mutableStateOf<Town?>(null)}
    val visiting=guest!=null
    val town=guest?:remember(original,now){original.settle(now)}
    val stats=town.stats
    var selected by remember{mutableIntStateOf(-1)}
    var move by remember{mutableIntStateOf(-1)}
    var road by remember{mutableIntStateOf(0)}
    var reset by remember{mutableIntStateOf(0)}
    var panel by remember{mutableStateOf("")}
    var proposal by remember{mutableStateOf<Trade?>(null)}
    var title by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    val lot=town.cells.getOrNull(selected)?:Lot()
    val fresh=town.n==8 && town.funds>=300 && town.cells.count{it.id!=0}==1
    fun notice(s:String)=Toast.makeText(ctx,s,Toast.LENGTH_SHORT).show()
    fun clear(){
        panel="";move=-1;road=0;proposal=null;selected=-1
    }
    fun back(){
        if(busy)return
        if(move>=0 || road!=0 || panel!="")clear()
        else if(visiting){guest=null;reset++;clear()} else exit()
    }
    fun offer(s:String,trade:Trade){
        title=s;proposal=trade;panel="confirm"
    }
    fun commit(trade:Trade,claim:Boolean=false){
        if(busy || visiting)return
        busy=true
        val latest=original.settle(System.currentTimeMillis())
        val next=if(claim) Trade(latest.collect()) else trade.copy(town=trade.town.accounting(
            at=latest.at,elapsed=latest.elapsed,accrual=latest.accrual))
        scope.launch{
            val ok=runCatching{hub.commitTown(original,next)}.getOrDefault(false)
            if(ok){
                saved=next.town
                if(original.n!=next.town.n)reset++
                if(settings.isMascotWidgetVisible && next.town.stats.rating>original.stats.rating)
                    notice(t("🦊 Вот это ход! Рейтинг вырос до ","🦊 Nice move! Rating up to ")+next.town.stats.rating)
            }else{
                saved=runCatching{hub.readTown()}.getOrNull()
                notice(t("Не удалось сохранить. Проверь баланс и доступ.","Save failed. Check your balance and access."))
            }
            clear();busy=false
        }
    }
    fun report(){
        now=maxOf(System.currentTimeMillis(),original.at)
        selected=-1
        move=-1
        road=0
        proposal=null
        panel="report"
    }
    fun tap(i:Int,long:Boolean){
        if(busy)return
        val cell=town.cells.getOrNull(i)?:return
        val id=cell.id
        if(road!=0){
            val path=runCatching{town.street(selected,i,road)}.getOrNull()
            if(path==null) notice(t("Выбери прямую без зданий","Choose a straight path without buildings"))
            else offer(titleOf(road,ru),path)
            return
        }
        selected=i
        when {
            visiting -> if(id==63)report() else panel="info"
            move>=0 -> when(i){
                hall(town.n)->notice(t("Ратуша остаётся на месте","City Hall stays here"))
                move->clear()
                else->runCatching{town.swap(move,i)}.onSuccess{swapped->
                    offer(if(id==0)t("Перенести","Move") else t("Поменять местами","Swap"),Trade(swapped))
                }.onFailure{clear()}
            }
            long && id in 1..54 -> move=i
            id==0->panel="catalog"
            id==63->report()
            else->panel="info"
        }
    }
    BackHandler{back()}
    Box(Modifier.fillMaxSize()){
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Strip{
            DockAction(if(visiting)tr("← Домой","← Home") else tr("← Игры","← Games"),enabled=!busy){back()}
            TownPanel(click=if(!visiting && !busy){{panel="rename"}} else null){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    ChillVectorIcon(ChillIconType.HOME,size=18.dp)
                    Label(if(visiting)tr("В гостях","Visiting") else townName,true)
                    if(!visiting) ChillVectorIcon(ChillIconType.USER_EDIT,size=14.dp,tint=palette.textSecondary)
                }
            }
            if(!visiting)TownPanel(click = LocalOpenStarPanel.current){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    Label(tr("Казна ","Funds ")+town.funds)
                    ChillVectorIcon(ChillIconType.STAR,size=16.dp)
                    Label(stars.toString(),true)
                }
            }
        }
        TownPanel(Modifier.fillMaxWidth()){
            Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(8.dp)){
                StudioStatusText("▣ ${town.n}×${town.n}",false,13)
                StudioStatusText("🏆 ${stats.rating}/100",false,13)
                StudioStatusText(tr("Выпуск ","Output ")+stats.output.fmt(),false,13)
                StudioStatusText(tr("Жителей ","People ")+stats.population,false,13)
            }
        }
        Board(town,Modifier.weight(1f).fillMaxWidth(),selected,move,reset,::tap)
        StudioStatusText(when{
            visiting->tr("Можно осмотреть любую постройку","Tap any building to inspect it")
            road!=0->tr("Коснись конца прямой дороги или той же клетки","Tap the end of a straight road or the same tile")
            move>=0->tr("Выбери место для переноса или обмена","Choose a lot to move or swap")
            busy->tr("Сохраняю…","Saving…")
            else->tr("Коснись участка для стройки. Удерживай для переноса.","Tap to build. Hold a building to move it.")
        },accent=false,fontSizeSp=13,maxLines=3,modifier=Modifier.fillMaxWidth())
        Strip{
            if(move>=0 || road!=0)DockAction(tr("Отмена","Cancel")){clear()}
            else {
                if(fresh && !visiting)DockAction(tr("▣ Первый квартал","▣ First block"),true,!busy){
                    offer(t("3 дороги, дача, сквер и тележка с мороженым","3 roads, cottage, park and ice cream cart"),Trade(town.starter(park)))
                }
                DockAction(tr("🏠 Ратуша","🏠 City Hall"),!fresh,!busy){report()}
                DockAction(tr("🔢 Показатели","🔢 Statistics"),enabled=!busy){now=System.currentTimeMillis();panel="activity"}
                if(!visiting && town.n<16)DockAction(tr("⬆️ Расширить","⬆️ Expand"),enabled=!busy){
                    val n=town.n+2
                    offer(t("Новые участки","New land")+" · $n×$n",town.expand())
                }
                DockAction(tr("🎯 Обзор","🎯 Recenter")){reset++}
                if(!visiting)DockAction(tr("В гости","Visit & share"),enabled=!busy){panel="share"}
            }
        }
    }
    val close={if(!busy)clear()}
    when(panel){
        "catalog"->Catalog(town,ru,close){plan->
            if(plan.id<=3){ road=plan.id;panel="" }
            else runCatching{town.build(selected,plan.id)}.onSuccess{offer(plan.title(ru),it)}.onFailure{clear()}
        }
        "info"->Sheet(titleOf(lot.id,ru),close,ChillIconType.GRID_BLOCKS,wide=isWideModal){
            lot.plan?.let{plan->
                val painter=remember(palette.visualStyle,palette.theme){TownArt(palette.visualStyle,palette.theme)}
                val hasNeed=selected in stats.needs
                val previewH=when{
                    isShortH->112.dp
                    hasNeed->128.dp
                    else->148.dp
                }
                val previewBlock:@Composable ()->Unit={
                    if(hasNeed){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            Board(town,Modifier.weight(1f).height(previewH),selected){_,_->}
                            Canvas(Modifier.weight(1f).height(previewH).background(palette.recessedFill,palette.shape(16.dp))){
                                painter.portrait(drawContext.canvas.nativeCanvas,lot,size.width,size.height)
                            }
                        }
                    }else{
                        Canvas(Modifier.fillMaxWidth().height(previewH).background(palette.recessedFill,palette.shape(16.dp))){
                            painter.portrait(drawContext.canvas.nativeCanvas,lot,size.width,size.height)
                        }
                    }
                }
                val detailsBlock:@Composable ()->Unit={
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Label(tr("Уровень ","Level ")+lot.lv+" / 3")
                        if(residents(lot.id)>0)Label(tr("Жителей  ","Residents  ")+if(hasNeed)0 else residents(lot.id))
                        stats.loads[selected]?.let{count->
                            Label(tr("Питает зданий  ","Buildings powered  ")+count)
                        }
                        stats.production[selected]?.let{amount->
                            Label(tr("Вклад в выпуск  ","Output contribution  ")+amount.fmt(),true)
                        }
                        Label(plan.label(ru))
                        val reason=stats.needs[selected]
                        if(reason!=null) Label(if(ru)reason.ru else reason.en,true)
                        else Label(tr("Базовый выпуск ","Base output ")+plan.base+"  ·  "+tr("Бонус ","Bonus ")+(stats.bonus[selected]?:0)+"%")
                    }
                }
                if(isWideModal){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Top){
                        Box(Modifier.weight(1.05f)){ previewBlock() }
                        Box(Modifier.weight(1f)){ detailsBlock() }
                    }
                }else{
                    previewBlock()
                    detailsBlock()
                }
                if(!visiting){
                    if(lot.lv<3)Action(tr("⬆️ Улучшить","⬆️ Upgrade")+" · ${lot.upgrade}",true){
                        runCatching{town.build(selected,lot.id)}.onSuccess{offer(plan.title(ru)+" → ${lot.lv+1}",it)}.onFailure{clear()}
                    }
                    Action(tr("↪️ Перенести","↪️ Move")){panel="";move=selected}
                    Action(tr("🔨 Снести • вернуть 70%","🔨 Demolish • 70% refund")){
                        runCatching{town.remove(selected)}.onSuccess{offer(t("Снести","Demolish")+" · "+plan.title(ru),it)}.onFailure{clear()}
                    }
                }
            }
        }
        "confirm"->proposal?.let{trade->
            val result=trade.town.stats
            Sheet(
                title=title,
                close=close,
                wide=isWideModal,
                footer={
                    Action(tr("Подтвердить","Confirm"),true,!busy && stars-trade.spend in 0..999999){commit(trade)}
                }
            ){
                val previewH=if(isShortH)116.dp else 148.dp
                val summaryBlock:@Composable ()->Unit={
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Label(tr("Казна города","City funds")+"   ${town.funds} → ${trade.town.funds}")
                        Label(tr("Общие звёзды","Shared stars")+"   $stars → ${stars-trade.spend} ★",true)
                        Label(tr("Выпуск ","Output ")+stats.output.fmt()+" → "+result.output.fmt())
                        Label(tr("Рейтинг ","Rating ")+stats.rating+" → "+result.rating)
                        result.needs[selected]?.let{Label(if(ru)it.ru else it.en,true)}
                        if(trade.spend>stars)Label(tr("Не хватает звёзд. Загляни в головоломки!","Earn more stars in the puzzles!"))
                    }
                }
                if(isWideModal){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.Top){
                        Board(trade.town,Modifier.weight(1f).height(previewH),selected){_,_->}
                        Box(Modifier.weight(1f)){ summaryBlock() }
                    }
                }else{
                    Board(trade.town,Modifier.fillMaxWidth().height(previewH),selected){_,_->}
                    summaryBlock()
                }
            }
        }
        "activity"->ActivityReport(town,visiting,ru,close)
        "report"->Sheet(tr("Ратуша","City Hall"),close,ChillIconType.HOME){
            Action(tr("🔢 Показатели города","🔢 City statistics"),true){panel="activity"}
            Label(tr("Работает ","Active ")+stats.active+" / "+stats.built+tr("   •   У дорог ","   •   Connected ")+stats.linked)
            Label(tr("С бонусом ","Boosted ")+stats.positive+tr("   •   Видов ","   •   Types ")+stats.types)
            if(!visiting){
                Label(tr("Казна за сутки  +","Daily funds  +")+stats.daily,true)
                Label(tr("Доход копится до 24 часов. Сначала тратится казна, затем звёзды из игр. Казна работает только в городе.",
                    "Earnings accrue for up to 24 hours. Spend city funds first, then puzzle stars. Funds stay in town."))
                Action(tr("🎁 Забрать ","🎁 Collect ")+(town.accrual/DAY),true,!busy && town.accrual>=DAY && town.funds<999999){commit(Trade(town),true)}
                Action(tr("👤 Переименовать город","👤 Rename city")){panel="rename"}
                Action(tr("🏆 Альбом ","🏆 Album ")+town.album.countOneBits()+" / 54"){panel="album"}
            }
            Label(tr("Соедини дороги с Ратушей по сторонам клеток. Касайся зданий с отметкой, чтобы узнать, чего им не хватает. Для 100 баллов нужно хотя бы 50 работающих построек, разные районы и выгодное соседство.",
                "Connect roads to City Hall along tile edges. Inspect flagged buildings to see what they need. Reach 100 with at least 50 working buildings, diverse districts and good neighbours."))
            stats.needs.entries.groupBy{it.value}.forEach{(k,v)->
                val targetIdx=v.firstOrNull()?.key
                if(targetIdx!=null) Action((if(ru)k.ru else k.en)+" × "+v.size+"  ›"){
                    selected=targetIdx
                    reset++
                    panel="info"
                }
            }
        }
        "rename"->Sheet(tr("Название города","City name"),close,ChillIconType.USER_EDIT){
            var draft by remember(townName){mutableStateOf(townName)}
            var errMsg by remember{mutableStateOf<String?>(null)}
            Label(tr(
                "Придумай своё название для города (2–24 символа). Нецензурная лексика и оскорбления запрещены на кириллице и латинице.",
                "Choose a custom name for your city (2–24 characters). Profanity and insults are blocked in both Cyrillic and Latin."
            ))
            Entry(draft,tr("Например: Солнечный берег","e.g. Sun Valley")){
                draft=it.take(24)
                errMsg=null
            }
            if(errMsg!=null){
                androidx.compose.material3.Text(
                    text=errMsg!!,
                    color=palette.accentRose,
                    fontSize=androidx.compose.ui.unit.TextUnit(13f,androidx.compose.ui.unit.TextUnitType.Sp),
                    fontWeight=androidx.compose.ui.text.font.FontWeight.Bold
                )
            }
            Action(tr("Сохранить название","Save name"),true,!busy){
                when(hub.setTownName(draft)){
                    ProfanityFilter.NameValidationError.NONE->{
                        notice(t("Город переименован!","City renamed!"))
                        clear()
                    }
                    ProfanityFilter.NameValidationError.TOO_SHORT->
                        errMsg=t("Слишком короткое название (минимум 2 символа).","Name is too short (min 2 characters).")
                    ProfanityFilter.NameValidationError.TOO_LONG->
                        errMsg=t("Слишком длинное название (максимум 24 символа).","Name is too long (max 24 characters).")
                    ProfanityFilter.NameValidationError.INVALID_CHARS->
                        errMsg=t("Допустимы только буквы, цифры, пробел, дефис и кавычки.","Only letters, numbers, spaces, hyphens, and quotes are allowed.")
                    ProfanityFilter.NameValidationError.PROFANITY->
                        errMsg=t("Недопустимое название: обнаружена нецензурная лексика или оскорбление.","Inappropriate name: profanity or insult detected.")
                }
            }
            if(townName!="ChillTown"){
                Action(tr("Сбросить на ChillTown","Reset to ChillTown")){
                    hub.setTownName("ChillTown")
                    notice(t("Возвращено название ChillTown","Reset to ChillTown"))
                    clear()
                }
            }
        }
        "album"->Sheet(tr("Альбом","Album"),close,ChillIconType.TROPHY){
            catalog.forEach{item->
                val built=town.album and (1L shl item.id)!=0L
                Row(Modifier.fillMaxWidth().background(if(built)palette.accentSageSoft else palette.recessedFill,
                    palette.shape(12.dp)).padding(10.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(9.dp)){
                    ChillVectorIcon(if(built)ChillIconType.STAR else ChillIconType.GRID_BLOCKS,size=17.dp)
                    Label((if(built)"✓  " else "○  ")+item.title(ru))
                }
            }
        }
        "share"->Sheet(tr("В гости","Visit & share"),close,ChillIconType.USER_EDIT){
            var code by remember{mutableStateOf("")}
            Action(tr("Копировать код города","Copy town code")){
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("ChillTown",TownCode.encode(town)))
                notice(t("Код скопирован","Code copied"))
            }
            Action(tr("Отправить открытку","Share postcard"),enabled=!busy){
                busy=true
                scope.launch{
                    runCatching{
                        val intent=withContext(Dispatchers.Default){TownArt(palette.visualStyle,palette.theme).postcard(ctx,town,ru,settings.isMascotWidgetVisible,townName)}
                        ctx.startActivity(intent)
                    }.onFailure{notice(t("Не удалось открыть отправку","Share unavailable"))}
                    busy=false
                }
            }
            Label(tr("Вставь код друга для просмотра. Твой город и баланс сохранятся.","Paste a friend's code for a read-only visit. Your town and balance stay safe."))
            Entry(code,tr("Код города","Town code")){code=it.trim().take(360)}
            Action(tr("Заглянуть","Visit"),true,!busy && code.isNotBlank()){
                runCatching{TownCode.decode(code)}.onSuccess{guest=it;reset++;clear()}
                    .onFailure{notice(t("Проверь код города","Check the town code"))}
            }
        }
    }
    }
}
