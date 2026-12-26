package com.chill.box.city

import org.junit.Assert.*
import org.junit.Test

class ActivityTest {
    @Test fun outputSharesIncludeRoadsAndCitywideBonuses(){
        val t=Town().starter().build(18,49).town.build(25,54).town.build(10,1).town
        val m=ActivityModel(t)
        assertEquals(t.stats.output,m.sectors.sumOf{it.output},.000001)
        assertEquals(3,m.sectors.first().running)
        assertEquals(4,m.sectors.first().built)
        assertEquals(2,m.sectors.last().running)
        assertEquals(0,m.waiting)
        assertEquals(6,m.servedByRoad)
    }
    @Test fun householdsCountOncePerCategoryAndInactiveHomesStayEmpty(){
        val t=Town().starter().build(51,42).town.build(0,30).town
        val m=ActivityModel(t)
        assertEquals(96,m.housing)
        assertEquals(6,t.stats.population)
        assertEquals(Destination(2,6,2),m.destinations[2])
        assertEquals(6,m.destinations.first().people)
        assertEquals(0,ActivityModel(t.swap(45,7)).destinations.first().people)
    }
    @Test fun stationPrioritisesMandatoryConnections(){
        var t=Town().build(26,36).town
        assertEquals(1,ActivityModel(t).waiting)
        t=t.build(18,10).town
        for(i in listOf(9,10,11,17,19,25))t=t.build(i,25).town
        val m=ActivityModel(t)
        assertEquals(0,m.waiting)
        assertEquals(GridLoad(1,4,4),m.grid[10])
        assertTrue(26 in t.stats.production)
        assertEquals(4,m.supplied)
        assertEquals(1,ActivityModel(t.swap(18,63)).waiting)
    }
    @Test fun emptyTownHasNoInventedActivity(){
        val m=ActivityModel(Town())
        assertEquals(0,m.supplied)
        assertEquals(0,m.housing)
        assertTrue(m.destinations.all{it==Destination(0,0,0)})
        assertTrue(m.sectors.all{it==Industry(0,0,0.0)})
    }
    @Test fun fullCityReportSurvivesSaveAndGuestVisit(){
        val t=Town().expand().town.expand().town.expand().town.expand().town
        val full=t.copy(cells=t.cells.mapIndexed{i,l->if(l.id==63)l else Lot(1+i%47,3)})
        val m=ActivityModel(full)
        val guest=ActivityModel(TownCode.decode(TownCode.encode(full)))
        assertEquals(m.sectors,guest.sectors)
        assertEquals(m.destinations,guest.destinations)
        assertEquals(m.grid,guest.grid)
        assertEquals(255,m.sectors.sumOf{it.built})
        assertEquals(full.stats.output,m.sectors.sumOf{it.output},.00001)
    }
}
