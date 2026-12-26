package com.chill.box.city

import kotlin.math.abs

internal data class Supply(val radius:Int,val capacity:Int)
internal val supply=mapOf(10 to Supply(3,4),11 to Supply(3,6),12 to Supply(2,3),
    14 to Supply(4,10),15 to Supply(6,256))
private val populationByType=intArrayOf(6,12,22,35,55,90,130,200)
internal fun residents(id:Int)=populationByType.getOrNull(id-25)?:0

internal data class Industry(val running:Int,val built:Int,val output:Double)
internal data class GridLoad(val count:Int,val used:Int,val limit:Int)
internal data class Destination(val count:Int,val people:Int,val links:Int)

// Coverage is based on occupied homes and functioning destinations.
// Each resident counts once per category, even if several facilities serve them.
internal class ActivityModel(val town:Town){
    private val stats=town.stats
    private val cells=town.cells
    private val active=stats.production.keys
    private val homes=active.filter{residents(cells[it].id)>0}
    val servedByRoad=homes.filter{it in stats.connections}.sumOf{residents(cells[it].id)}
    val housing= cells.sumOf{residents(it.id)}
    val sectors=listOf(1..8,9..15,16..24,25..32,33..40,41..47,48..54).map{ids->
        val lots=cells.indices.filter{cells[it].id in ids}
        Industry(lots.count{it in active},lots.size,lots.sumOf{stats.production[it]?:0.0})
    }
    val grid=supply.mapValues{(type,source)->
        val stations=stats.loads.filterKeys{cells[it].id==type}
        GridLoad(stations.size,stations.values.sum(),stations.size*source.capacity)
    }
    val supplied=stats.loads.values.sum()
    val waiting=stats.needs.values.count{it==Need.POWER}
    val destinations=listOf(16..24,33..40,41..43,44..47,48..54).map{ids->
        val places=active.filter{cells[it].id in ids}
        var links=0
        var people=0
        val n=town.n
        for(h in homes){
            val count=places.count{abs(h/n-it/n)+abs(h%n-it%n)<=2}
            links+=count
            if(count>0) people+=residents(cells[h].id)
        }
        Destination(places.size,people,links)
    }
}
