package com.chill.box.city

import org.junit.Assert.*
import org.junit.Test

class TownTest {
    @Test fun largeTownCostsAndCenteredExpansion() {
        var t = Town(funds=0).build(0,25).town.build(63,42).town.copy(projects=3, pendingRefund=50)
        for (cost in listOf(450,950,1600,2500,3500,4600,5800,7100)) {
            val trade=t.copy(funds=100).expand()
            assertEquals(cost-100,trade.spend)
            val next=trade.town
            assertEquals(0,next.funds)
            assertEquals(t.n+2,next.n)
            assertEquals(t.album,next.album)
            assertEquals(t.projects,next.projects)
            assertEquals(t.pendingRefund,next.pendingRefund)
            for(i in next.cells.indices) {
                val x=i%next.n-1
                val y=i/next.n-1
                val expected=if(x in 0 until t.n && y in 0 until t.n) t.cells[y*t.n+x] else Lot()
                assertEquals(expected,next.cells[i])
            }
            t=next
        }
        assertEquals(576,t.cells.size)
        assertTrue(runCatching { t.expand() }.isFailure)
    }

    @Test fun quietRoadsKeepTheirConnectionRules() {
        for (road in 1..3) {
            val t = Town().build(0,road).town.build(1,35).town
            assertEquals(Need.ROAD,t.stats.needs[0])
            assertNull(t.cells[0].mapWarning(t.stats.needs[0]))
            assertEquals(Need.ROAD,t.cells[1].mapWarning(t.stats.needs[1]))
            assertEquals(Need.POWER,Lot(36).mapWarning(Need.POWER))
        }
    }

    @Test fun fullCapitalSupportsSaveAndGuestVisit() {
        val city=Town(n=24,cells=List(576) { i -> when {
            i==hall(24) -> Lot(63)
            i%8==1 -> Lot(15)
            i%4==2 -> Lot(1)
            else -> Lot(25,3,100)
        } })
        assertEquals(city,TownCode.load(TownCode.save(city)))
        val code=TownCode.encode(city)
        assertEquals(TownCode.maxLength,code.length)
        assertEquals(city.stats.output,TownCode.decode(code).stats.output,.001)
        assertTrue(runCatching { TownCode.decode(code+"0") }.isFailure)
    }

    @Test fun iceCreamLane(){
        assertEquals(25.0,Town().starter(21).stats.output,.001)
        val t=Town().starter()
        assertEquals(29.6,t.stats.output,.001)
        assertEquals(0,t.funds)
        assertEquals(25.0,t.swap(44,21).stats.output,.001)
    }
    @Test fun everyPlanAndUpgrade(){
        assertEquals((1..LAST_TOWN_PLAN).toList(),catalog.map{it.id})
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
        assertEquals(t.stats.daily * 3,late.collect().funds)
        assertEquals(late, TownCode.load(TownCode.save(late)))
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
            if(n==16) assertEquals(359,code.length)
            if(n<MAX_TOWN_SIDE)t=t.expand().town else assertEquals(789,code.length)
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
    @Test fun powerUsesTheBetterSourceWhenBothHaveRoom() {
        val town = Town().change(20, Lot(10)).change(28, Lot(24)).change(36, Lot(15))
        val moved = town.swap(20, 36)
        assertEquals(36, town.stats.powerSource[28])
        assertEquals(20, moved.stats.powerSource[28])
        assertEquals(25, town.stats.bonus[28])
        assertEquals(120.0, moved.stats.production.getValue(28), .001)
    }

    @Test fun disconnectedRailDoesNotBoostAnUnlinkedDistrict() {
        val town = Town().change(0, Lot(6)).change(1, Lot(40))
        assertEquals(0, town.stats.bonus[1])
    }

    @Test fun roadRemovalReportsItsDependentBuildings() {
        val town = Town().change(28, Lot(1)).change(29, Lot(1)).change(30, Lot(23)).change(37, Lot(35))
        val impact = townImpact(town, town.remove(28).town)
        assertTrue(impact.stopped.containsAll(listOf(30, 37)))
    }

    @Test fun demolitionRefundCanBeCollectedAfterMakingRoom() {
        val town = Town(funds=0).build(0,25).town
        val overflow = requireNotNull(townPayment(town.remove(0),999_990))
        assertEquals(999_999,overflow.stars)
        assertEquals(50L,overflow.town.pendingRefund)
        val collected = requireNotNull(townPayment(collectTownRefund(overflow.town,999_900),999_900))
        assertEquals(999_950,collected.stars)
        assertEquals(0L,collected.town.pendingRefund)
        assertEquals(overflow.town,TownCode.load(TownCode.save(overflow.town)))
    }

    @Test fun projectsFundFirstExpansionAndCannotBeClaimedTwice() {
        var town = Town().starter().claimProject(TownProject.FIRST_BLOCK)
        val cottage = town.build(53,25)
        assertEquals(0,cottage.spend)
        val shop = cottage.town.build(52,16)
        assertEquals(0,shop.spend)
        town = shop.town.claimProject(TownProject.NEIGHBORS).claimProject(TownProject.COMMERCE)
        assertEquals(0,town.expand().spend)
        assertTrue(runCatching { town.claimProject(TownProject.FIRST_BLOCK) }.isFailure)
        assertEquals(town,TownCode.load(TownCode.save(town)))
    }

    @Test fun anActiveUpgradeIncreasesIncomeBeyondTheOldOutputCap() {
        val town = (0 until 24).fold(Town(funds=0)) { current, lot -> current.change(lot, Lot(40)) }
        assertTrue(town.stats.output > 2500.0)
        assertTrue(town.build(0,40).town.stats.daily > town.stats.daily)
    }

    @Test fun legacySaveKeepsItsCityAndDefaultsNewFields() {
        val town = Town().starter()
        val legacy = TownCode.save(town).split('|').take(7).joinToString("|")
        assertEquals(town,TownCode.load(legacy))
    }

    @Test fun wasteGrowsWithPopulationAndGreeneryAbsorbsIndustrialEmissions() {
        val grassless = townEcology(listOf(Lot(36,2)), 30)
        val greener = townEcology(listOf(Lot(36,2),Lot(55),Lot(56,2)), 30)
        assertEquals(2,grassless.householdWaste)
        assertEquals(3,townEcology(emptyList(),31).householdWaste)
        assertEquals(grassless.waste,greener.waste)
        assertEquals(0,greener.airPressure)
        assertTrue(greener.score > grassless.score)
    }

    @Test fun plantProcessesWasteOnlyWhenConnectedAndPowered() {
        val isolated = Town().change(20,Lot(WASTE_PLANT)).change(43,Lot(25))
        assertEquals(Need.ROAD,isolated.stats.needs[20])
        val disconnected = isolated.change(28,Lot(1))
        assertEquals(Need.POWER,disconnected.stats.needs[20])
        assertEquals(0,disconnected.stats.ecology.capacity)
        val working = disconnected.change(21,Lot(10))
        assertEquals(18,working.stats.ecology.capacity)
        assertEquals(1,working.stats.ecology.processed)
        assertEquals(0,working.stats.ecology.unprocessed)
        assertEquals(40,working.change(20,Lot(WASTE_PLANT,2)).stats.ecology.capacity)
        assertEquals(75,working.change(20,Lot(WASTE_PLANT,3)).stats.ecology.capacity)
    }

    @Test fun greenLotsAndWastePlantsPreserveLevelsInCityCodes() {
        var town = Town(funds=0).build(0,55).town.build(1,55).town.build(2,56).town
        val costs = mutableListOf<Int>()
        repeat(3) {
            val trade = town.build(3,WASTE_PLANT)
            costs.add(trade.spend)
            town = trade.town
        }
        assertEquals(listOf(1200,1680,2400),costs)
        assertEquals(town,TownCode.load(TownCode.save(town)))
        assertEquals(town.cells.map { it.copy(paid=0) },TownCode.decode(TownCode.encode(town)).cells)
    }

}
