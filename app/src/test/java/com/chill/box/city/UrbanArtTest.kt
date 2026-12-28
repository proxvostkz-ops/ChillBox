package com.chill.box.city

import org.junit.Assert.*
import org.junit.Test

class UrbanArtTest {
    private class Bounds:PlotSurface {
        var count=0
        fun point(x:Int,y:Int){
            require(x in -100..100 && y in -240..52){"Outside layer ($x,$y)"}
            count++
        }
        override fun face(color:Int,points:IntArray){
            require(points.size>=6 && points.size%2==0)
            for(i in points.indices step 2)point(points[i],points[i+1])
        }
        override fun stroke(color:Int,x:Int,y:Int,u:Int,v:Int,width:Float){
            require(width>0)
            point(x,y);point(u,v)
        }
        override fun oval(color:Int,x:Int,y:Int,rx:Int,ry:Int){
            require(rx>0 && ry>0)
            point(x-rx,y-ry);point(x+rx,y+ry)
        }
    }
    @Test fun buildingsAndRoadsFitAtEveryLevel(){
        for(fine in listOf(true,false))for(lv in 1..3)for(id in (1..LAST_TOWN_PLAN)+63+collectibleIds){
            for(mask in 0..(if(id<=3)15 else 0)){
                val bounds=Bounds()
                UrbanArt(bounds,night=!fine,contrast=true,fine=fine).render(id,lv,mask)
                assertTrue(bounds.count>0)
            }
        }
    }
}
