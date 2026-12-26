package com.chill.box.city

import org.junit.Assert.*
import org.junit.Test

class TownTest {
    @Test fun iceCreamLane(){
        assertEquals(25.0,Town().starter(21).stats.output,.001)
        val t=Town().starter()
        assertEquals(29.6,t.stats.output,.001)
        assertEquals(0,t.funds)
        assertEquals(25.0,t.swap(44,21).stats.output,.001)
    }
    @Test fun everyPlanAndUpgrade(){
        assertEquals((1..54).toList(),catalog.map{it.id})
        catalog.forEach{item->
            var t=Town(funds=0)
            for(lv in 1..3){
                val trade=t.build(0,item.id)
                assertEquals(item.cost*listOf(5,7,10)[lv-1]/5,trade.spend)
                t=trade.town
                assertEquals(lv,t.cells[0].lv)
                assertEquals(t,TownCode.load(TownCode.save(t)))
                assertTrue(t.stats.output>=0)
            }
            assertTrue(runCatching{t.build(0,item.id)}.isFailure)
        }
    }
    @Test fun noConversionFromMunicipalFundsToStars(){
        val trade=Town(funds=55).build(0,25)
        assertEquals(30,trade.spend)
        val sale=trade.town.remove(0)
        assertEquals(-21,sale.spend)
        assertEquals(38,sale.town.funds)
        assertEquals(0,Town().starter().remove(43).spend)
    }
    @Test fun capIncomeEvenOnClockRollback(){
        val t=Town(at=10).starter()
        val late=t.settle(10+5*DAY)
        assertEquals(late,late.settle(1))
        assertEquals(late.accrual,late.settle(10+10*DAY).accrual)
        assertEquals(t.stats.daily,late.collect().funds)
        assertEquals(0L,late.collect().accrual)
    }
    @Test fun codeAndExpansion(){
        var t=Town().starter().build(0,48).town
        for(n in sizes){
            assertEquals(63,t.cells[hall(n)].id)
            assertEquals(t,TownCode.load(TownCode.save(t)))
            val code=TownCode.encode(t)
            assertEquals(t.cells.map{it.copy(paid=0)},TownCode.decode(code).cells)
            assertEquals(0,TownCode.decode(code).funds)
            assertTrue(runCatching{TownCode.decode(code.dropLast(1)+"?")}.isFailure)
            assertTrue(runCatching{t.build(1,48)}.isFailure)
            if(n<16)t=t.expand().town else assertEquals(359,code.length)
        }
    }
    @Test fun needsRoadThenWater(){
        val t=Town().build(29,30).town
        assertEquals(Need.ROAD,t.stats.needs[29])
        val r=t.build(28,1).town
        assertEquals(Need.WATER,r.stats.needs[29])
        assertTrue(r.build(30,9).town.stats.needs.isEmpty())
    }
    @Test fun straightRoadChargesOnlyNewLots(){
        val t=Town(funds=40).build(2,1).town
        val path=t.street(4,0,1)
        assertEquals(35,path.spend)
        assertEquals(5,path.town.cells.count{it.id==1})
        assertEquals(1,t.street(0,16,1).town.cells[16].id)
        assertTrue(runCatching{t.street(0,9,1)}.isFailure)
        assertTrue(runCatching{t.street(24,29,1)}.isFailure)
    }
    @Test fun referenceDistrict(){
        val cells=listOf(25,42,16,25,0,25,42,16,25,41,1,1,1,1,1,1,1,1,1,1,25,42,26,19,1,19,26,42,16,25,17,25,17,20,1,20,17,25,17,41,1,1,1,1,63,1,1,1,1,1,33,21,33,21,1,33,21,33,21,33,21,33,21,33,1,21,33,21,33,41,1,1,1,1,1,1,1,1,1,1,27,43,27,0,0,9,25,0,0,0,0,0,0,0,0,0,0,0,0,0).map{Lot(it)}
        val stats=Town(10,cells).stats
        assertEquals(50,stats.active)
        assertEquals(100,stats.rating)
        assertEquals(932.06,stats.output,.01)
    }
}
