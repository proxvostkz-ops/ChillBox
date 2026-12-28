package com.chill.box.city

import com.chill.box.core.CampaignSnapshot
import com.chill.box.core.HubGame
import com.chill.box.hub.*
import org.junit.Assert.*
import org.junit.Test

class CollectiblesTest {
    @Test fun migrateOldAlbumWithoutLosingDemolishedBuildings() {
        val old = Town().starter().copy(album = setOf(1, 2, 42, 57))
        val bits = old.album.fold(0L) { a, id -> a or (1L shl id) }
        val raw = TownCode.save(old).split("|").toMutableList()
        raw[5] = bits.toString()
        for (count in listOf(7,9)) assertEquals(old, TownCode.load(raw.take(count).joinToString("|")))
        assertTrue(TownCode.encode(old).startsWith("CBTOWN1-"))
    }
    @Test fun allDesignsRoundTripAndCannotCollideWithCityHall() {
        assertEquals(65, townPlans.map { it.id }.distinct().size)
        assertEquals(HubGame.entries.toSet(), prizes.map { it.game }.toSet())
        var base = Town()
        for (size in sizes) {
            if (base.n != size) base = base.expand().town
            for (grade in 1..3) {
                var town = base
                for ((index,prize) in prizes.withIndex()) {
                    town = town.placePrize(index,PrizeProgress(prize,prize.goals[grade-1])).town
                    assertEquals(grade,town.cells[index].lv)
                }
                assertEquals(63,town.cells[hall(size)].id)
                val share = TownCode.encode(town)
                assertTrue(share.startsWith("CBTOWN2-"))
                assertEquals(town.cells,TownCode.decode(share).cells)
                assertEquals(town,TownCode.load(TownCode.save(town)))
                assertTrue(runCatching { TownCode.decode(share.replace("CBTOWN2","CBTOWN1")) }.isFailure)
            }
        }
    }
    @Test fun decorativeOnlyAndNoDuplicates() {
        val base = Town().starter()
        val p = prizes.first()
        assertTrue(runCatching { base.placePrize(0,PrizeProgress(p,49)) }.isFailure)
        assertTrue(runCatching { base.build(0,p.id) }.isFailure)
        val t = base.placePrize(0,PrizeProgress(p,50)).town
        val earned = PrizeProgress(p,200)
        assertTrue(runCatching { t.placePrize(1,earned) }.isFailure)
        assertTrue(runCatching { t.placePrize(hall(t.n),earned) }.isFailure)
        val moved = t.placePrize(0,earned).town.swap(0,2)
        assertEquals(3,moved.cells[2].lv)
        assertEquals(base.stats.daily,moved.stats.daily)
        assertEquals(base.stats.output,moved.stats.output,0.0)
        assertEquals(base.stats.rating,moved.stats.rating)
        val remove = moved.remove(2)
        assertEquals(0,remove.spend)
        assertEquals(base.funds,remove.town.funds)
        assertTrue(p.id in remove.town.album)
    }
    @Test fun noCreditForCurrentSkippedOrUnrelatedModes() {
        val p = prizes.first { it.game == HubGame.MATCH_THREE }
        fun level(number: Int, s: CampaignSnapshot) = p.progress(DashboardGame(p.game,listOf(
            DashboardMode.Score("","",999999),campaignPosition("","",number,200,s)))).level
        assertEquals(0,level(50,CampaignSnapshot()))
        assertEquals(1,level(51,CampaignSnapshot()))
        assertEquals(0,level(51,CampaignSnapshot(skippedLevels=listOf(4))))
        assertEquals(2,level(4,CampaignSnapshot(skippedLevels=listOf(4),inSkippedCleanup=true)))
        assertEquals(3,level(200,CampaignSnapshot(allLevelsCompleted=true)))
        for(prize in prizes.filter { it.points }) for ((index,goal) in prize.goals.withIndex()) {
            val modes = listOf(DashboardMode.Score("","",0),DashboardMode.Score("","",goal))
            assertEquals(index+1,prize.progress(DashboardGame(prize.game,modes)).level)
        }
    }
}
