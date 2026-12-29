package com.chill.box.city

import com.chill.box.core.hostSafePadding
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.chill.box.core.*
import kotlinx.coroutines.*

@Composable
internal fun TownWorld(hub:HubSettingsViewModel,ru:Boolean,park:Int,readOnly:Boolean=false,exit:()->Unit){
    val ctx=LocalContext.current
    val cfg=LocalConfiguration.current
    val isWideModal=cfg.screenWidthDp>=580 && cfg.screenWidthDp>cfg.screenHeightDp
    val isShortH=cfg.screenHeightDp<520
    val palette=LocalAppPalette.current
    val scope=rememberCoroutineScope()
    val stars by hub.stars.collectAsState()
    val townName by hub.townName.collectAsState()
    val settings by hub.settings.collectAsState()
    val openCloud = LocalCloud.current
    var saved by remember{mutableStateOf(runCatching{hub.readTown()}.getOrNull())}
    val original=saved
    if(original==null){
        Sheet(tr("Город не прочитан","Save unavailable"),exit){
            Label(tr("Сохранение оставлено без изменений.","Your save has been left intact."))
            if (!readOnly) Action(tr("Открыть копии Google Диска", "Open Google Drive backups"), true) { openCloud() }
        }
        return
    }
    var now by remember{mutableLongStateOf(System.currentTimeMillis())}
    LifecycleResumeEffect(Unit){now=System.currentTimeMillis();onPauseOrDispose{}}
    var guest by remember{mutableStateOf<Town?>(null)}
    val visiting=guest!=null
    val editable=!visiting && !readOnly
    val town=guest?:remember(original,now){original.settle(now)}
    val stats=town.stats
    val rewards = remember(ctx) {
        val games = com.chill.box.hub.readDashboardProgress(ctx).associateBy { it.game }
        prizes.associate { it.id to it.progress(games.getValue(it.game)) }
    }
    var selected by remember{mutableIntStateOf(-1)}
    var move by remember{mutableIntStateOf(-1)}
    var road by remember{mutableIntStateOf(0)}
    var reset by remember{mutableIntStateOf(0)}
    var panel by remember{mutableStateOf("")}
    var proposal by remember{mutableStateOf<Trade?>(null)}
    var title by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    LaunchedEffect(panel, editable) {
        while (editable && (panel == "report" || panel == "activity")) {
            now = System.currentTimeMillis()
            delay(15_000)
        }
    }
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
        if(busy || !editable)return
        busy=true
        val latest=original.settle(System.currentTimeMillis())
        val next=if(claim) Trade(latest.collect()) else trade.copy(town=trade.town.accounting(
            at=latest.at,elapsed=latest.elapsed,accrual=latest.accrual))
        scope.launch{
            val result=runCatching{hub.commitTown(original,next)}.getOrDefault(TownCommit.STORAGE)
            if(result == TownCommit.SAVED){
                saved=runCatching{hub.readTown()}.getOrDefault(next.town)
                if(original.n!=next.town.n)reset++
                if(settings.isMascotWidgetVisible && next.town.stats.rating>original.stats.rating)
                    notice(t("🦊 Вот это ход! Рейтинг вырос до ","🦊 Nice move! Rating up to ")+next.town.stats.rating)
            }else{
                saved=runCatching{hub.readTown()}.getOrNull()
                notice(when (result) {
                    TownCommit.ACCESS -> t("Для стройки нужен активный Premium.", "Building requires active Premium.")
                    TownCommit.CONFLICT -> t("Город обновился. Проверь изменения и повтори.", "The town changed. Review it and try again.")
                    TownCommit.STARS -> t("Для этой сделки не хватает звёзд.", "There are not enough stars for this trade.")
                    else -> t("Город не записался. Повтори попытку.", "The town could not be saved. Try again.")
                })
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
            !editable -> when { id==63 -> report(); id!=0 -> panel="info" }
            move>=0 -> when(i){
                hall(town.n)->notice(t("Ратуша остаётся на месте","City Hall stays here"))
                move->clear()
                else->runCatching{town.swap(move,i)}.onSuccess{swapped->
                    offer(if(id==0)t("Перенести","Move") else t("Поменять местами","Swap"),Trade(swapped))
                }.onFailure{clear()}
            }
            long && isPlan(id) -> move=i
            id==0->panel="catalog"
            id==63->report()
            else->panel="info"
        }
    }
    BackHandler{back()}
    Box(Modifier.fillMaxSize()){
    Column(Modifier.fillMaxSize().hostSafePadding().padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        // The dock and status get their natural height first. In short windows
        // only the summary can scroll, leaving the map and its gestures independent.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
            val summaryLimit = maxHeight * .58f
            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Column(Modifier.fillMaxWidth().heightIn(max=summaryLimit).verticalScroll(rememberScrollState()),
                    verticalArrangement=Arrangement.spacedBy(4.dp)){
                    BoxWithConstraints(Modifier.fillMaxWidth()){
                        val scale=androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                        val digits=town.funds.toString().length+stars.toString().length
                        val split=!visiting && maxWidth < (365+digits*10).dp*scale
                        @Composable fun balances(mod:Modifier){
                            TownPanel(mod,click=LocalOpenStarPanel.current){
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                                    horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    Row(Modifier.weight(1f),verticalAlignment=Alignment.CenterVertically,
                                        horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                        Label(tr("Казна","Funds"))
                                        Label(town.funds.toString(),true)
                                    }
                                    ChillVectorIcon(ChillIconType.STAR,size=16.dp)
                                    Label(stars.toString(),true)
                                }
                            }
                        }
                        Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                DockAction(if(visiting)tr("← Домой","← Home") else tr("← Игры","← Games"),enabled=!busy){back()}
                                TownPanel(Modifier.weight(1f),click=if(editable && !busy){{panel="rename"}} else null){
                                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                        ChillVectorIcon(ChillIconType.HOME,size=18.dp)
                                        androidx.compose.material3.Text(if(visiting)tr("В гостях","Visiting") else townName,
                                            Modifier.weight(1f,fill=false),color=palette.textPrimary,
                                            style=androidx.compose.material3.MaterialTheme.typography.titleMedium,
                                            maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                        if(!visiting) ChillVectorIcon(ChillIconType.USER_EDIT,size=14.dp,tint=palette.textSecondary)
                                    }
                                }
                                if(!visiting && !split) balances(Modifier.width((128+digits*11).dp*scale))
                            }
                            if(split) balances(Modifier.fillMaxWidth())
                        }
                    }
                    TownPanel(Modifier.fillMaxWidth()){
                        BoxWithConstraints(Modifier.fillMaxWidth()){
                            val metrics=listOf("▣ ${town.n}×${town.n}","🏆 ${stats.rating}/100",
                                tr("Выпуск ","Output ")+stats.output.fmt(),tr("Жителей ","People ")+stats.population,
                                tr("Экология ","Ecology ")+stats.ecology.score+"/100")
                            val width=maxWidth/androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                            Column(verticalArrangement=Arrangement.spacedBy(2.dp)){
                                for(group in metrics.chunked(if(width>=540.dp)5 else if(width>=286.dp)3 else 2)){
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
                                        for(item in group)StudioStatusText(item,false,13,maxLines=3,modifier=Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                Board(town,Modifier.weight(1f).fillMaxWidth(),selected,move,reset,::tap)
            }
        }
        StudioStatusText(when{
            readOnly->tr("Режим просмотра. Стройка доступна с Premium.","Viewing mode. Building requires Premium.")
            visiting->tr("Можно осмотреть любую постройку","Tap any building to inspect it")
            road!=0->tr("Коснись конца прямой дороги или той же клетки","Tap the end of a straight road or the same tile")
            move>=0->tr("Выбери место для переноса или обмена","Choose a lot to move or swap")
            busy->tr("Сохраняю…","Saving…")
            else->tr("Коснись участка для стройки. Удерживай для переноса.","Tap to build. Hold a building to move it.")
        },accent=false,fontSizeSp=13,maxLines=3,modifier=Modifier.fillMaxWidth())
        if(move>=0 || road!=0) {
            TactileSecondaryButton(text=tr("Отмена","Cancel"),modifier=Modifier.fillMaxWidth(),onClick={clear()})
        } else {
            if(fresh && editable) Action(tr("▣ Первый квартал","▣ First block"),true,!busy){
                offer(t("3 дороги, дача, сквер и тележка с мороженым","3 roads, cottage, park and ice cream cart"),Trade(town.starter(park)))
            }
            TownActionBar(editable, town.n < MAX_TOWN_SIDE, busy, isShortH) { tool ->
                when(tool) {
                    TownTool.HALL -> report()
                    TownTool.STATS -> { now=System.currentTimeMillis(); panel="activity" }
                    TownTool.LAND -> {
                        val n=town.n+2
                        offer(t("Новые участки","New land")+" · $n×$n",town.expand())
                    }
                    TownTool.CENTER -> reset++
                    TownTool.VISIT -> panel="share"
                }
            }
        }
    }
    val close={if(!busy)clear()}
    when(panel){
        "catalog"->Catalog(town,ru,rewards,close){plan->
            if(plan.id<=3){ road=plan.id;panel="" }
            else runCatching{rewards[plan.id]?.let { town.placePrize(selected,it) } ?: town.build(selected,plan.id)}.onSuccess{offer(plan.title(ru),it)}.onFailure{clear()}
        }
        "info"->Sheet(titleOf(lot.id,ru),close,ChillIconType.GRID_BLOCKS,wide=isWideModal){
            lot.plan?.let{plan->
                val prize = rewards[lot.id]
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
                                painter.portrait(drawContext.canvas.nativeCanvas,lot,size.width,size.height,stats.needs[selected])
                            }
                        }
                    }else{
                        Canvas(Modifier.fillMaxWidth().height(previewH).background(palette.recessedFill,palette.shape(16.dp))){
                            painter.portrait(drawContext.canvas.nativeCanvas,lot,size.width,size.height,stats.needs[selected])
                        }
                    }
                }
                val detailsBlock:@Composable ()->Unit={
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Label(tr("Уровень ","Level ")+lot.lv+" / 3")
                        if(residents(lot.id)>0)Label(tr("Жителей  ","Residents  ")+if(hasNeed)0 else residents(lot.id))
                        stats.powerSource[selected]?.let { source ->
                            Label(tr("Источник энергии ", "Power source ") + titleOf(town.cells[source].id, ru) +
                                " · " + (source / town.n + 1) + "×" + (source % town.n + 1))
                        }
                        stats.loads[selected]?.let{count->
                            Label(tr("Питает зданий  ","Buildings powered  ")+count)
                        }
                        stats.production[selected]?.let{amount->
                            Label(tr("Вклад в выпуск  ","Output contribution  ")+amount.fmt(),true)
                        }
                        Label(plan.label(ru))
                        val air = greenCapacity(lot)
                        if (air > 0) Label(tr("Поглощает выбросов ", "Emissions absorbed ") + air)
                        if (lot.id == WASTE_PLANT) Label(tr("Переработка в сутки ", "Waste capacity per day ") +
                            (if (hasNeed) 0 else wasteCapacity(lot.lv)))
                        if (lot.id in 5..8 && selected !in stats.connections) {
                            Label(tr("Подключи к Ратуше, чтобы включить бонус.", "Connect to City Hall to enable the bonus."), true)
                        }
                        val reason=stats.needs[selected]
                        if(reason!=null) Label(if(ru)reason.ru else reason.en,true)
                        else if(prize != null) {
                            Label(tr("Декорация • Не требует энергии", "Decoration • No power required"))
                            if (editable) Label(prize.status(ru))
                        }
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
                if(editable){
                    if(prize != null && prize.level > lot.lv) {
                        Action(tr("Новый облик", "New design") + " · " + prize.level, true) {
                            offer(plan.title(ru),town.placePrize(selected,prize))
                        }
                    }
                    if(prize == null && lot.lv<3)Action(tr("⬆️ Улучшить","⬆️ Upgrade")+" · ${lot.upgrade}",true){
                        runCatching{town.build(selected,lot.id)}.onSuccess{offer(plan.title(ru)+" → ${lot.lv+1}",it)}.onFailure{clear()}
                    }
                    Action(tr("↪️ Перенести","↪️ Move")){panel="";move=selected}
                    Action(if(prize != null) tr("Вернуть в коллекцию","Return to collection") else tr("🔨 Снести • вернуть 70%","🔨 Demolish • 70% refund")){
                        runCatching{town.remove(selected)}.onSuccess{offer(if(prize != null) plan.title(ru) else t("Снести","Demolish")+" · "+plan.title(ru),it)}.onFailure{clear()}
                    }
                }
            }
        }
        "confirm"->proposal?.let{trade->
            val result=trade.town.stats
            val payment = townPayment(trade, stars)
            val impact = remember(original, trade.town) { townImpact(original, trade.town) }
            Sheet(
                title=title,
                close=close,
                wide=isWideModal,
                footer={
                    Action(tr("Подтвердить","Confirm"),true,!busy && payment != null){commit(trade)}
                }
            ){
                val previewH=if(isShortH)116.dp else 148.dp
                val summaryBlock:@Composable ()->Unit={
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Label(tr("Казна города","City funds")+"   ${town.funds} → ${trade.town.funds}")
                        Label(tr("Общие звёзды","Shared stars")+"   "+stars+" → "+(payment?.stars ?: stars)+" ★",true)
                        if (trade.town.n > town.n) {
                            val added = trade.town.cells.size - town.cells.size
                            Label(tr("Новые участки  +","New lots  +")+added,true)
                        }
                        Label(tr("Выпуск ","Output ")+stats.output.fmt()+" → "+result.output.fmt())
                        Label(tr("Рейтинг ","Rating ")+stats.rating+" → "+result.rating)
                        Label(tr("Казна в сутки ", "Funds per day ")+stats.daily+" → "+result.daily,true)
                        Label(tr("Экология ", "Ecology ")+stats.ecology.score+" → "+result.ecology.score+" / 100")
                        if (stats.ecology.capacity != result.ecology.capacity) Label(
                            tr("Мощность переработки ", "Waste processing capacity ") +
                                stats.ecology.capacity + " → " + result.ecology.capacity)
                        if (stats.ecology.unprocessed != result.ecology.unprocessed) Label(
                            tr("Отходы без переработки ", "Unprocessed waste ") +
                                stats.ecology.unprocessed + " → " + result.ecology.unprocessed)
                        if (impact.stopped.isNotEmpty()) Label(tr("Остановятся ", "Will stop: ") +
                            impact.stopped.joinToString { titleOf(town.cells[it].id, ru) }, true)
                        if (impact.reduced.isNotEmpty()) Label(tr("Снизят выпуск ", "Lower output: ") +
                            impact.reduced.joinToString { titleOf(town.cells[it].id, ru) })
                        result.needs[selected]?.let{Label(if(ru)it.ru else it.en,true)}
                        val overflow = (payment?.town?.pendingRefund ?: town.pendingRefund) - town.pendingRefund
                        if (overflow > 0) Label(tr("Возврат отложен до появления места в кошельке. ",
                            "Refund held until there is room in the wallet. ") + overflow + " ⭐")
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
            Action(tr("Список построек", "Building list")) { panel="lots" }
            Label(tr("Работает ","Active ")+stats.active+" / "+stats.built+tr("   •   У дорог ","   •   Connected ")+stats.linked)
            Label(tr("С бонусом ","Boosted ")+stats.positive+tr("   •   Видов ","   •   Types ")+stats.types)
            if(editable){
                Label(tr("Казна за сутки  +","Daily funds  +")+stats.daily,true)
                Label(tr("Доход копится до 72 часов. Сначала тратится казна, затем звёзды из игр. Казна работает только в городе.",
                    "Earnings accrue for up to 72 hours. Spend city funds first, then puzzle stars. Funds stay in town."))
                Action(tr("🎁 Забрать ","🎁 Collect ")+(town.accrual/DAY),true,!busy && town.accrual>=DAY && town.funds<999999){commit(Trade(town),true)}
                if (town.pendingRefund > 0) Action(tr("Забрать возврат ", "Collect refund ") + town.pendingRefund + " ⭐",
                    enabled = !busy && stars < STAR_WALLET_LIMIT) { commit(collectTownRefund(town, stars)) }
                Action(tr("Городские проекты", "City projects"), true) { panel="projects" }
                CloudStatusLabel()
                Action(tr("Копии Google Диска", "Google Drive backups")) { clear(); openCloud() }
                Action(tr("👤 Переименовать город","👤 Rename city")){panel="rename"}
                Action(tr("🏆 Альбом ","🏆 Album ")+town.album.size+" / "+townPlans.size){panel="album"}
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
        "lots"->Sheet(tr("Список построек", "Building list"),close,ChillIconType.GRID_BLOCKS) {
            var onlyNeeds by remember { mutableStateOf(false) }
            var page by remember { mutableIntStateOf(0) }
            val lots = remember(town.cells, stats.needs, onlyNeeds) {
                town.cells.indices.filter { i -> isPlan(town.cells[i].id) && (!onlyNeeds || i in stats.needs) }
            }
            val lastPage = ((lots.size - 1).coerceAtLeast(0)) / 12
            val shown = page.coerceAtMost(lastPage)
            Action(if (onlyNeeds) tr("Показать все", "Show all") else tr("Только с проблемами", "Only with problems")) {
                onlyNeeds = !onlyNeeds
                page = 0
            }
            if (lots.isEmpty()) Label(tr("Таких построек пока нет.", "No matching buildings."))
            for (slot in lots.drop(shown * 12).take(12)) {
                val item = town.cells[slot]
                val coordinate = (slot / town.n + 1).toString() + "×" + (slot % town.n + 1)
                val need = stats.needs[slot]?.let { " · " + if (ru) it.ru else it.en }.orEmpty()
                Action(titleOf(item.id,ru) + " · " + coordinate + need) {
                    selected=slot
                    panel="info"
                }
            }
            if (lastPage > 0) {
                Strip {
                    DockAction(tr("Назад", "Previous"), enabled=shown>0) { page=shown-1 }
                    Label((shown+1).toString() + " / " + (lastPage+1))
                    DockAction(tr("Дальше", "Next"), enabled=shown<lastPage) { page=shown+1 }
                }
            }
        }
        "projects"->Sheet(tr("Городские проекты", "City projects"),close,ChillIconType.TROPHY) {
            for (project in TownProject.entries) {
                Label(if (ru) project.ru else project.en, true)
                Label(if (ru) project.goalRu else project.goalEn)
                val claimed = project.claimed(town)
                Action(if (claimed) tr("Получено", "Collected") else tr("В казну +", "Collect +") + project.reward,
                    enabled = editable && !busy && !claimed && project.ready(town) && town.funds <= 999_999 - project.reward) {
                    commit(Trade(town.claimProject(project)))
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
            townPlans.forEach{item->
                val built=item.id in town.album
                Row(Modifier.fillMaxWidth().background(if(built)palette.accentSageSoft else palette.recessedFill,
                    palette.shape(12.dp)).padding(10.dp),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(9.dp)){
                    ChillVectorIcon(if(built)ChillIconType.STAR else ChillIconType.GRID_BLOCKS,size=17.dp)
                    Label((if(built)"✓  " else "○  ")+item.title(ru))
                }
            }
        }
        "share"->Sheet(tr("В гости","Visit & share"),close,ChillIconType.USER_EDIT){
            val portrait = LocalOutfit.current.portrait(MascotPose.GREETING)
            var code by remember{mutableStateOf("")}
            Action(tr("Копировать код города","Copy town code")){
                ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("ChillTown",TownCode.encode(town)))
                notice(t("Код скопирован","Code copied"))
            }
            Action(tr("Отправить открытку","Share postcard"),enabled=!busy){
                busy=true
                scope.launch{
                    runCatching{
                        val intent=withContext(Dispatchers.Default){TownArt(palette.visualStyle,palette.theme).postcard(ctx,town,ru,settings.isMascotWidgetVisible,townName,portrait)}
                        ctx.startActivity(intent)
                    }.onFailure{notice(t("Не удалось открыть отправку","Share unavailable"))}
                    busy=false
                }
            }
            Label(tr("Вставь код друга для просмотра. Твой город и баланс сохранятся.","Paste a friend's code for a read-only visit. Your town and balance stay safe."))
            Entry(code,tr("Код города","Town code")){code=it.trim().take(TownCode.maxLength + 1)}
            Action(tr("Заглянуть","Visit"),true,!busy && code.isNotBlank()){
                runCatching{TownCode.decode(code)}.onSuccess{guest=it;reset++;clear()}
                    .onFailure{notice(t("Проверь код города","Check the town code"))}
            }
        }
    }
    }
}
