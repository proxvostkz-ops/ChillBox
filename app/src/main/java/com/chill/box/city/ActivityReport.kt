package com.chill.box.city

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.chill.box.core.*
import kotlin.math.roundToInt

private data class Metric(val name:String,val amount:String,val value:String,val fraction:Float=0f)
private fun share(a:Int,b:Int)=if(b==0)0f else a.toFloat()/b
private fun percent(a:Int,b:Int)=if(b==0)"—" else "${(share(a,b)*100).roundToInt()}%"

@Composable private fun DataGrid(header:Metric,rows:List<Metric>,total:Metric?=null){
    val p=LocalAppPalette.current
    val scroll=rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxWidth().border(p.frameBorderDp(1.5.dp),p.border,p.shape(14.dp)).clip(p.shape(14.dp)).background(p.surfaceAlt)){
        val width=maxOf(maxWidth,276.dp*androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f))
        Column(Modifier.horizontalScroll(scroll).width(width)){
            @Composable fun line(row:Metric,strong:Boolean,odd:Boolean){
                val font=if(strong)FontWeight.Bold else FontWeight.Normal
                Row(Modifier.fillMaxWidth().background(if(strong)p.accentSageSoft else if(odd)p.surface else p.surfaceAlt)
                    .padding(horizontal=10.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically){
                    @Composable fun cell(text:String,mod:Modifier,align:TextAlign){
                        Text(text,modifier=mod,fontWeight=font,fontSize=13.sp,lineHeight=17.sp,
                            color=p.textPrimary,textAlign=align)
                    }
                    cell(row.name,Modifier.weight(1.65f),TextAlign.Start)
                    cell(row.amount,Modifier.weight(1f).padding(horizontal=3.dp),TextAlign.End)
                    Column(Modifier.weight(1f)){
                        cell(row.value,Modifier.fillMaxWidth(),TextAlign.End)
                        if(row.fraction>0){
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.fillMaxWidth().height(5.dp).clip(p.shape(5.dp)).background(p.textSecondary.copy(alpha=.2f))){
                                Box(Modifier.fillMaxHeight().fillMaxWidth(row.fraction.coerceIn(0f,1f)).background(p.accentSage))
                            }
                        }
                    }
                }
            }
            line(header,true,false)
            rows.forEachIndexed{i,row->line(row,false,i%2==1)}
            total?.let{line(it,true,false)}
        }
    }
}

@Composable internal fun ActivityReport(town:Town,visiting:Boolean,ru:Boolean,close:()->Unit){
    val model=remember(town){ActivityModel(town)}
    val s=town.stats
    var tab by rememberSaveable{mutableIntStateOf(0)}
    fun txt(a:String,b:String)=if(ru)a else b
    val titles=if(ru)listOf("Экономика","Энергия","Жители","Экология") else listOf("Economy","Energy","People","Ecology")
    TownDialog(close,wide=true){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            TownHeading(txt("Показатели города","City statistics"),ChillIconType.NUMBERS,Modifier.weight(1f))
            TactileSecondaryButton(text=txt("Закрыть","Close"),compact=true,onClick=close)
        }
        val p=LocalAppPalette.current
        BoxWithConstraints(Modifier.fillMaxWidth()){
            val count=if(maxWidth>=464.dp*androidx.compose.ui.platform.LocalDensity.current.fontScale)4 else 2
            Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
                for(start in titles.indices step count){
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        for(i in start until start+count)TownChoice(titles[i],i==tab,Modifier.weight(1f).fillMaxHeight()){tab=i}
                    }
                }
            }
        }
        HorizontalDivider(color=p.border.copy(alpha=0.32f),thickness=1.dp)
            key(tab){
                Column(Modifier.weight(1f,fill=false).clipToBounds().verticalScroll(rememberScrollState()).padding(top=2.dp,bottom=8.dp),
                    verticalArrangement=Arrangement.spacedBy(10.dp)){
                    when(tab){
                        0->{
                            val names=if(ru)listOf("Транспорт","Коммунальные службы","Торговля","Жильё","Производство","Среда и культура","Достопри\u00ADмечатель\u00ADности")
                                else listOf("Transport","Utilities","Commerce","Housing","Industry","Parks & culture","Landmarks")
                            Label(txt("Выпуск по отраслям","Output by sector"),true)
                            DataGrid(Metric(txt("Отрасль","Sector"),txt("В работе","Active"),txt("Выпуск","Output")),
                                model.sectors.mapIndexed{i,v->Metric(names[i],"${v.running} / ${v.built}",v.output.fmt(),
                                    if(s.output>0)(v.output/s.output).toFloat() else 0f)},
                                Metric(txt("Всего","Total"),"${model.sectors.sumOf{it.running}} / ${model.sectors.sumOf{it.built}}",s.output.fmt()))
                            Label(txt("Включены дороги и все бонусы. Полосы показывают долю в выпуске города.",
                                "Includes roads and all bonuses. Bars show the share of city output."))
                            if(!visiting)Label(txt("Казна  ","Funds  ")+town.funds+txt("   •   В сутки  +","   •   Per day  +")+s.daily+
                                txt("\nК получению  ","\nAvailable  ")+(town.accrual/DAY),true)
                        }
                        1->{
                            Label(txt("Нагрузка на сеть","Power grid load"),true)
                            DataGrid(Metric(txt("Источник","Source"),txt("Станций","Plants"),txt("Занято","In use")),
                                model.grid.map{(id,g)->
                                    val unlimited=id==15
                                    Metric(titleOf(id,ru),g.count.toString(),when{
                                        g.count==0->"—"
                                        unlimited->g.used.toString()
                                        else->"${g.used} / ${g.limit}"
                                    },if(unlimited)0f else share(g.used,g.limit))
                                })
                            Label(txt("Подключено зданий  ","Powered buildings  ")+model.supplied+
                                txt("\nПростаивают без энергии  ","\nIdle for lack of power  ")+model.waiting,true)
                            Label(txt("Занятые подключения указаны из числа доступных. Реактор питает все здания в радиусе 6 клеток. Свободная станция может быть слишком далеко.",
                                "Usage shows connected buildings against capacity. A reactor powers all buildings within 6 tiles. A free station may be out of range."))
                        }
                        2->{
                            Label(txt("Жителей  ","Residents  ")+s.population+" / "+model.housing+
                                txt("\nС доступом к дорогам  ","\nWith road access  ")+model.servedByRoad,true)
                            val names=if(ru)listOf("Покупки","Производство","Прогулки и игры","Учёба и досуг","Достопри\u00ADмечатель\u00ADности")
                                else listOf("Shopping","Industry","Play & walks","Learning & leisure","Landmarks")
                            DataGrid(Metric(txt("Рядом с домом","Near home"),txt("Жителей","People"),txt("Доля","Share")),
                                model.destinations.mapIndexed{i,d->Metric(names[i],d.people.toString(),percent(d.people,s.population),share(d.people,s.population))})
                            Label(txt("Считаем жителей, у которых в пределах двух клеток есть хотя бы одно работающее место этого типа. В каждой строке человек учтён один раз.",
                                "Residents with a working destination within two tiles of home. Each resident counts once per row."))
                            DataGrid(Metric(txt("Активность","Activity"),txt("Мест","Places"),txt("Связей","Links")),
                                model.destinations.mapIndexed{i,d->Metric(names[i],d.count.toString(),d.links.toString())})
                            Label(txt("Связь — пара «жилой дом и доступное место». Это возможные маршруты, а не счётчик визитов.",
                                "Each link pairs an occupied home with a nearby destination. These are potential routes, not recorded visits."))
                        }
                        else -> {
                            val eco = s.ecology
                            Label(txt("Экология ", "Ecology ") + eco.score + "/100", true)
                            DataGrid(Metric(txt("Отходы", "Waste"), txt("В сутки", "Per day"), txt("Доля", "Share")), listOf(
                                Metric(txt("От жителей", "From homes"), eco.householdWaste.toString(), percent(eco.householdWaste, eco.waste)),
                                Metric(txt("От предприятий", "From businesses"), eco.businessWaste.toString(), percent(eco.businessWaste, eco.waste)),
                                Metric(txt("Переработано", "Processed"), eco.processed.toString(), percent(eco.processed, eco.waste), share(eco.processed, eco.waste)),
                                Metric(txt("Осталось", "Unprocessed"), eco.unprocessed.toString(), percent(eco.unprocessed, eco.waste)),
                            ), Metric(txt("Всего", "Total"), eco.waste.toString(), "—"))
                            Label(txt("Мощность завода в сутки ", "Processing capacity per day ") + eco.capacity)
                            Label(txt("Выбросы ", "Emissions ") + eco.emissions + txt(" · Поглощение зеленью ",
                                " · Absorbed by greenery ") + minOf(eco.emissions, eco.greenery) + "/" + eco.greenery)
                            Label(txt("Каждые 15 жителей дают одну единицу отходов в сутки с округлением вверх. Торговля и заводы добавляют свои отходы.",
                                "Every 15 residents generate one waste unit per day, rounded up. Shops and factories add their own waste."))
                            Label(txt("Отходы перерабатывает подключённый завод. Деревья и парки поглощают выбросы. Каждая единица остатка отходов снижает экологию на 2 балла, каждая единица выбросов сверх поглощения — на 1.",
                                "A connected and powered plant processes waste. Trees and parks absorb emissions. Each unprocessed waste unit costs 2 ecology points, and each remaining emission unit costs 1."))
                        }
                    }
                }
            }
    }
}
