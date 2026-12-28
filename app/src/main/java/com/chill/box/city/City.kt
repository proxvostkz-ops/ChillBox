package com.chill.box.city

import kotlin.math.abs
import kotlin.math.roundToInt

const val DAY = 86_400_000L
internal const val ACCRUAL_LIMIT = 3 * DAY
const val MAX_TOWN_SIDE = 24
val sizes = (8..MAX_TOWN_SIDE step 2).toList()
val land = listOf(450,950,1600,2500,3500,4600,5800,7100)
fun hall(n:Int) = (n/2-1)*(n+1)
internal fun Lot.mapWarning(need: Need?): Need? = if (id in 1..3 && need == Need.ROAD) null else need

data class Lot(val id:Int = 0, val lv:Int = 1, val paid:Int = 0) {
    val plan get() = townPlan(id)
    val total get() = (plan?.cost ?: 0) * when(lv){1->5;2->12;else->22}/5
    val upgrade get() = (plan?.cost ?: 0) * when(lv){1->7;2->10;else->0}/5
}
data class Town(
    val n:Int = 8,
    val cells:List<Lot> = List(64){ if(it==hall(8)) Lot(63) else Lot() },
    val funds:Int = 300,
    val at:Long = System.currentTimeMillis(),
    val elapsed:Long = 0L,
    val accrual:Long = 0L,
    val album:Set<Int> = emptySet(),
    val projects: Int = 0,
    val pendingRefund: Long = 0L
) {
    // Only the immutable layout determines production, coverage and demand.
    // Normal data-class copies (build, swap, expand) get a fresh calculation.
    private var metrics = lazy { evaluate(this) }
    val stats:Stats get() = metrics.value
    internal fun accounting(funds:Int=this.funds,at:Long=this.at,elapsed:Long=this.elapsed,
                            accrual:Long=this.accrual):Town =
        copy(funds=funds,at=at,elapsed=elapsed,accrual=accrual).also { it.metrics=metrics }
    fun settle(now:Long):Town {
        if(now<=at) return this
        val dt=if(stats.daily<=0) 0L else minOf((ACCRUAL_LIMIT-elapsed).coerceAtLeast(0L),(now-at).coerceAtLeast(0L))
        return accounting(at=now,elapsed=(elapsed+dt).coerceIn(0L,ACCRUAL_LIMIT),accrual=(accrual+stats.daily.toLong()*dt).coerceAtLeast(0L))
    }
    fun collect():Town {
        val amount=minOf((accrual/DAY).coerceIn(0L,999999L).toInt(),(999999-funds).coerceAtLeast(0))
        return if(amount<=0) this else accounting(funds=funds+amount,elapsed=0,accrual=(accrual-amount.toLong()*DAY).coerceAtLeast(0L))
    }
    fun change(i:Int,item:Lot)=copy(cells=cells.toMutableList().apply { set(i,item) },
        album=if(isPlan(item.id)) album + item.id else album)
    fun swap(a:Int,b:Int):Town {
        require(a!=hall(n) && b!=hall(n) && cells[a].id!=0)
        return change(a,cells[b]).change(b,cells[a])
    }
    fun build(i:Int,id:Int):Trade {
        val old=cells[i]
        require(id in 1..LAST_TOWN_PLAN && (old.id==0 || old.id==id && old.lv<3))
        require(!isTownLandmark(id) || old.id!=0 || cells.none{it.id==id})
        val item=if(old.id==0) Lot(id) else old.copy(lv=old.lv+1)
        val cost=item.total-old.total
        val stars=(cost-funds).coerceAtLeast(0)
        return Trade(change(i,item.copy(paid=old.paid+stars)).copy(funds=(funds-cost).coerceAtLeast(0)),stars)
    }
    fun street(from:Int,to:Int,id:Int):Trade {
        require(id in 1..3 && from in cells.indices && to in cells.indices)
        require(from/n==to/n || from%n==to%n)
        val step = (if(from/n==to/n) 1 else n) * if(to>=from) 1 else -1
        var trade=Trade(this)
        var i=from
        while(true){
            val before=cells[i].id
            require(before in 0..3)
            if(before==0){
                val piece=trade.town.build(i,id)
                trade=piece.copy(spend=piece.spend+trade.spend)
            }
            if(i==to)return trade
            i+=step
        }
    }
    fun remove(i:Int):Trade {
        val a=cells[i]
        require(isPlan(a.id))
        return Trade(change(i,Lot()).copy(funds=(funds+(a.total-a.paid)*7/10).coerceAtMost(999999)),-(a.paid*7/10))
    }
    fun expand():Trade {
        require(n in sizes && n < MAX_TOWN_SIDE)
        val cost=land[sizes.indexOf(n)]
        val next=MutableList((n+2)*(n+2)){Lot()}
        cells.forEachIndexed { i,v-> next[(i/n+1)*(n+2)+i%n+1]=v }
        return Trade(copy(n=n+2,cells=next,funds=(funds-cost).coerceAtLeast(0)),(cost-funds).coerceAtLeast(0))
    }
    internal fun claimProject(project: TownProject): Town {
        require(project.ready(this) && !project.claimed(this) && funds <= 999_999 - project.reward)
        return copy(funds = funds + project.reward, projects = projects or project.bit)
    }

    fun starter(park:Int=44):Town {
        require(cells.count{it.id>0}==1 && n==8 && funds>=300)
        return listOf(35 to 1,36 to 1,37 to 1,43 to 25,45 to 16,park to 42).fold(this){t,(i,id)->t.build(i,id).town}
    }
}
data class Trade(val town:Town,val spend:Int=0)

internal const val STAR_WALLET_LIMIT = 999_999
internal data class TownPayment(val town: Town, val stars: Int)
internal enum class TownCommit { SAVED, ACCESS, CONFLICT, STARS, STORAGE }

// A refund remains collectible if there is no room in the shared wallet.
internal fun townPayment(trade: Trade, stars: Int): TownPayment? {
    val next = stars.toLong() - trade.spend
    if (next < 0) return null
    val overflow = (next - STAR_WALLET_LIMIT).coerceAtLeast(0L)
    return TownPayment(
        if (overflow == 0L) trade.town else trade.town.copy(
            pendingRefund = Math.addExact(trade.town.pendingRefund, overflow)
        ), next.coerceAtMost(STAR_WALLET_LIMIT.toLong()).toInt()
    )
}

internal fun collectTownRefund(town: Town, stars: Int): Trade {
    val amount = minOf(town.pendingRefund, (STAR_WALLET_LIMIT - stars).coerceAtLeast(0).toLong()).toInt()
    return Trade(town.copy(pendingRefund = town.pendingRefund - amount), -amount)
}

internal enum class TownProject(val reward: Int, val ru: String, val en: String, val goalRu: String, val goalEn: String) {
    FIRST_BLOCK(150, "Первый квартал", "First Block",
        "Подключи дом к Ратуше и запусти торговую точку.", "Connect a home to City Hall and open a shop."),
    NEIGHBORS(200, "Добрые соседи", "Good Neighbors",
        "Посели хотя бы 12 жителей и построй сквер.", "Welcome at least 12 residents and build a park."),
    COMMERCE(250, "Оживлённая улица", "Busy Street",
        "Получи бонус соседства у двух торговых точек.", "Give two shops a neighborhood bonus.");

    val bit: Int get() = 1 shl ordinal
    fun claimed(town: Town): Boolean = town.projects and bit != 0
    fun ready(town: Town): Boolean {
        val stats = town.stats
        return when (this) {
            FIRST_BLOCK -> stats.connections.any { it in stats.production && residents(town.cells[it].id) > 0 } &&
                stats.production.keys.any { town.cells[it].id in 16..24 }
            NEIGHBORS -> stats.population >= 12 && stats.production.keys.any { town.cells[it].id == 42 }
            COMMERCE -> stats.bonus.count { (i, bonus) -> town.cells[i].id in 16..24 && bonus > 0 } >= 2
        }
    }
}

internal data class TownImpact(val stopped: List<Int>, val reduced: List<Int>)
internal fun townImpact(before: Town, after: Town): TownImpact {
    if (before.n != after.n) return TownImpact(emptyList(), emptyList())
    val retained = before.cells.indices.filter { i -> before.cells[i].id == after.cells[i].id && i in before.stats.production }
    return TownImpact(
        retained.filter { it !in after.stats.production },
        retained.filter { i -> i in after.stats.production &&
            after.stats.production.getValue(i) + 0.0001 < before.stats.production.getValue(i) },
    )
}
enum class Need(val ru:String,val en:String) {
    ROAD("Нужна дорога к Ратуше","Connect to City Hall"),
    WATER("Нужна водонапорная башня","Needs a water tower"),
    PARK("Нужен сквер рядом","Needs an adjacent park"),
    POWER("Не хватает энергии","Needs power"),
    HUB("Нужен хаб или ж/д станция","Needs logistics or rail")
}
data class Stats(val built:Int,val active:Int,val linked:Int,val population:Int,val output:Double,
    val rating:Int,val daily:Int,val needs:Map<Int,Need>,val bonus:Map<Int,Int>,val positive:Int,val types:Int,
    val connections:Set<Int>,val loads:Map<Int,Int>,val production:Map<Int,Double>,val powerSource:Map<Int,Int> = emptyMap(),val ecology:TownEcology = TownEcology())

fun evaluate(t:Town):Stats {
    val n=t.n
    val v=t.cells
    val all=v.indices.filter{v[it].id in 1..LAST_TOWN_PLAN}
    val buildings=all.filter{v[it].id>=4}
    fun dist(a:Int,b:Int)=abs(a/n-b/n)+abs(a%n-b%n)
    val roads=mutableSetOf(hall(n))
    val queue=ArrayDeque(roads)
    while(queue.isNotEmpty()){
        val i=queue.removeFirst()
        for(j in intArrayOf(i-1,i+1,i-n,i+n)) if(j in v.indices && dist(i,j)==1 && v[j].id in 1..3 && roads.add(j)) queue.add(j)
    }
    val reachable=BooleanArray(v.size)
    for(i in roads) {
        if(i%n>0) reachable[i-1]=true
        if(i%n+1<n) reachable[i+1]=true
        if(i>=n) reachable[i-n]=true
        if(i+n<v.size) reachable[i+n]=true
    }
    val linked=buildings.filterTo(mutableSetOf()){reachable[it]}
    val stops=linked.filter{v[it].id==4}
    linked+=buildings.filter{i->v[i].id in 25..32 && stops.any{dist(i,it)<=2}}
    val needs=mutableMapOf<Int,Need>()
    all.filter{v[it].id<=3 && it !in roads}.forEach{needs[it]=Need.ROAD}
    for(i in buildings){
        val id=v[i].id
        when {
            (id in 23..24 || id in 29..30 || id==32 || id in 35..39 || id==WASTE_PLANT) && i !in linked -> needs[i]=Need.ROAD
            id==30 && buildings.none{v[it].id==9 && dist(i,it)<=2}->needs[i]=Need.WATER
            id==32 && buildings.none{v[it].id==42 && dist(i,it)==1}->needs[i]=Need.PARK
            id==39 && linked.none{v[it].id in 6..7}->needs[i]=Need.HUB
        }
    }
    // Assign capacity to required consumers first, re-routing overlapping suppliers when needed.
    val sources=buildings.filter{v[it].id in supply}
    fun sourceBonus(id: Int) = when (id) { 15 -> 25; 14 -> 20; 10 -> 15; else -> 0 }
    val routes = buildings.associateWith { i -> sources.filter { j -> dist(i,j) <= supply.getValue(v[j].id).radius }
        .sortedWith(compareByDescending<Int> { sourceBonus(v[it].id) }.thenBy { dist(i,it) }.thenBy { it }) }
    val loads=sources.associateWith{mutableListOf<Int>()}
    val power=mutableMapOf<Int,Int>()
    val visited=IntArray(v.size)
    fun assign(i:Int,token:Int):Boolean {
        for (j in routes.getValue(i)) {
            if (visited[j] == token || loads.getValue(j).size >= supply.getValue(v[j].id).capacity) continue
            visited[j] = token
            loads.getValue(j).add(i)
            power[i] = j
            return true
        }
        for (j in routes.getValue(i)) {
            if (visited[j] == token) continue
            visited[j] = token
            val load = loads.getValue(j)
            val replaced = load.indexOfFirst { assign(it, token) }
            if (replaced < 0) continue
            load[replaced] = i
            power[i] = j
            return true
        }
        return false
    }
    for(i in buildings) if(i !in needs && (v[i].id in 36..38 || v[i].id==24 || v[i].id==32 || v[i].id==WASTE_PLANT) && !assign(i,i+1)) needs[i]=Need.POWER
    for(i in buildings) if(v[i].id==39 && i !in needs) assign(i,i+1)
    for(i in buildings) if(i !in needs && v[i].id !in supply && i !in power && v[i].id!=39) assign(i,i+1)
    val live=all.filter{it !in needs}
    val positions=live.groupBy{v[it].id}
    val ids=positions.keys
    val active=IntArray(v.size)
    for(i in live) active[i]=v[i].id
    val near=IntArray(4)
    val working=buildings.filter{it !in needs}
    val noisy=working.filterTo(mutableSetOf()){v[it].id==36}
    for(i in working) if(v[i].id==42) noisy.firstOrNull{dist(i,it)==1}?.let{noisy.remove(it)}
    val bonuses=mutableMapOf<Int,Int>()
    val production=mutableMapOf<Int,Double>()
    val modifier=1+(if(49 in ids)0.05 else 0.0)+(if(54 in ids)0.1 else 0.0)+(if(linked.any { v[it].id == 7 })0.05 else 0.0)
    var output=0.0
    for(i in live){
        val a=v[i]
        val id=a.id
        near[0]=if(i%n>0)active[i-1] else 0
        near[1]=if(i%n+1<n)active[i+1] else 0
        near[2]=if(i>=n)active[i-n] else 0
        near[3]=if(i+n<v.size)active[i+n] else 0
        fun next(vararg types:Int)=types.any{it in near}
        fun range(kind:Int,r:Int)=positions[kind]?.any{it!=i && dist(i,it)<=r && (kind !in 5..8 || it in linked)}==true
        val house=id in 25..32
        val shop=id in 16..24
        val home=near.any{it in 25..32}
        val street=near.any{it in 1..3}
        var b=when(id){
            12->if(next(42,31))20 else 0
            16->if(next(42,48,43))30 else 0
            17->if(home||next(4))25 else 0
            18->if(home||next(44,3))20 else 0
            19->if(home||next(20))20 else 0
            20->if(next(19,45,47))25 else 0
            21->if(next(33,34,22))20 else 0
            22->if(near.count{it==17||it==19}>=2)25 else 0
            23->15*near.count{it==30}
            25->if(next(41,42))25 else 0
            26->if(next(42,19))20 else 0
            27->if(street||next(43))15 else 0
            28->if(next(20,3,22))20 else 0
            29->if(next(44))20 else 0
            30->if(next(42))25 else 0
            31->if(next(12))20 else 0
            32->25
            33->if(next(22,21))20 else 0
            34->if(street||next(9))20 else 0
            35->if(next(19,22))25 else 0
            37->if(positions[6]?.any { it in linked && dist(i,it)==1 } == true)20 else 0
            38->if(next(47,7))25 else 0
            39->(if(i in power)30 else 0)+(if(54 in ids)30 else 0)
            else->0
        }
        if(id!=39) b+=sourceBonus(power[i]?.let { v[it].id } ?: 0)
        if(id in 33..40 && next(2)) b+=5
        if((house||id==20)&&next(3)) b+=10
        if(shop && range(5,3)) b+=15
        if(id in 33..40 && range(6,3)) b+=20
        if((id==22||id==24)&&range(8,4)) b+=25
        if((house||id==42)&&next(9)) b+=15
        if(shop&&range(24,2)) b+=20
        if((id in 33..40||id==47)&&range(40,3)) b+=20
        if((house||id==17)&&next(41)) b+=12
        if(house&&range(42,2)) b+=15
        if((house||id==16)&&next(43)) b+=20
        if((house||id==18)&&range(44,2)) b+=15
        if((id==19 || id==20 || id==24)&&range(45,2)) b+=25
        if(house&&range(46,3)) b+=20
        if((id==38 || id==40 || id==44)&&next(47)) b+=25
        if(id>=4&&range(48,2)) b+=15
        if((shop||id in 41..47)&&range(50,3)) b+=15
        if((id==47 || id==40 || id==11)&&next(51)) b+=20
        if((id in 16..18||id==42)&&range(52,4)) b+=25
        if(house && id!=31 && 53 !in ids && !range(46,3)) for(j in noisy) if(dist(i,j)==1)
            b-=if(live.any{v[it].id==13&&dist(it,j)<=3})5 else 10
        bonuses[i]=b.coerceIn(-30,90)
        val local=catalog[id-1].base*(when(a.lv){1->1.0;2->1.35;else->1.75})*(1+bonuses.getValue(i)/100.0)
        production[i]=local*modifier
        output+=local
    }
    output*=modifier
    val count=working.size
    val total=buildings.size.coerceAtLeast(1)
    val balance=listOf(25..32,16..24,33..40,41..47).map{group->
        minOf(1.0,working.count{v[it].id in group}/(0.12*count.coerceAtLeast(1)))
    }.average()
    val pos=working.count{bonuses.getValue(it)>0}
    val types=ids.count{it>=4}
    val score=25.0*linked.size/total+20.0*count/total+20*balance+
        20*minOf(1.0,pos/(0.6*count.coerceAtLeast(1)))+15*minOf(1.0,types/12.0)
    val rating=if(count==0)0 else minOf(50+count,score.roundToInt(),if(score<99.99999)99 else 100)
    val outputFactor = if (output <= 2500.0) output / 2500.0 else 1.0 + 0.5 * (1.0 - 2500.0 / output)
    val upgradeIncome = working.sumOf { v[it].lv - 1 }
    val population = working.sumOf { residents(v[it].id) }
    val ecology = townEcology(working.map(v::get), population)
    val ecoPercent = when {
        ecology.score >= 90 -> 110
        ecology.score >= 75 -> 105
        ecology.score >= 50 || count < 12 -> 100
        ecology.score >= 30 -> 95
        else -> 90
    }
    val baseIncome = 12 + minOf(count, 100) + 115 * rating / 100.0 * outputFactor
    val daily = if (count == 0) 0 else (baseIncome * ecoPercent / 100).toInt() + upgradeIncome
    return Stats(buildings.size,count,linked.size,population,
        output,rating,daily,needs,bonuses,pos,types,linked,loads.mapValues{it.value.size},production,power,
        ecology)
}
