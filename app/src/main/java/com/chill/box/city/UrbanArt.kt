package com.chill.box.city

import kotlin.math.*

// A plot spans 100 by 100 ground units. Its two street fronts are projected
// onto the screen with x=u-v, y=(u+v)/2-z. Lighting comes from the left.
internal interface PlotSurface {
    fun face(color:Int,points:IntArray)
    fun stroke(color:Int,x:Int,y:Int,u:Int,v:Int,width:Float)
    fun oval(color:Int,x:Int,y:Int,rx:Int,ry:Int)
}
internal class UrbanArt(private val g:PlotSurface,private val night:Boolean=false,
    private val contrast:Boolean=false,private val bright:Boolean=false,private val fine:Boolean=true){
    private val ink=0x263c4b
    private val stone=0xd5cdbb
    private val trim=0xf5ebd5
    private val metal=0x617789
    private val tile=0xb85c42
    private val leaf=0x427654
    private val glass=0x467487
    private val copper=0x387c79
    private val amber=0xf7b555
    private val accents=intArrayOf(tile,copper,0xde9942,0x984545,0x4c6784,0x77678a)
    private fun shade(c:Int,k:Double):Int {
        fun ch(i:Int)=(((c shr i and 255)*k).toInt().coerceIn(0,255) shl i)
        return ch(16) or ch(8) or ch(0)
    }
    private fun f(c:Int,vararg p:Int)=g.face(c,p)
    private fun l(c:Int,x:Int,y:Int,u:Int,v:Int,w:Float=1f)=g.stroke(c,x,y,u,v,w)
    private fun o(c:Int,x:Int,y:Int,r:Int,h:Int=r)=g.oval(c,x,y,r,h)
    private fun plane(c:Int,a:Int,b:Int,u:Int,v:Int,z:Int){
        f(c,a-b,(a+b)/2-z,u-b,(u+b)/2-z,u-v,(u+v)/2-z,a-v,(a+v)/2-z)
    }
    private fun slab(c:Int,a:Int,b:Int,u:Int,v:Int,z:Int,h:Int){
        val top=z+h
        f(c,a-v,(a+v)/2-z,u-v,(u+v)/2-z,u-v,(u+v)/2-top,a-v,(a+v)/2-top)
        f(shade(c,if(contrast).48 else .71),u-v,(u+v)/2-z,u-b,(u+b)/2-z,u-b,(u+b)/2-top,u-v,(u+v)/2-top)
        plane(shade(c,1.13),a,b,u,v,top)
        if(contrast || bright){
            l(ink,a-v,(a+v)/2-top,u-v,(u+v)/2-top,1.4f)
            l(ink,u-v,(u+v)/2-top,u-b,(u+b)/2-top,1.4f)
        }
    }
    private fun block(c:Int,w:Int,z:Int,h:Int)=slab(c,-w,-w,w,w,z,h)
    private fun light(i:Int)=when{
        night && i%4!=0 -> if(i%3==0)0xffbd62 else 0xffe29a
        night -> 0x304561
        i%3==0 -> 0x70a0ad
        else -> glass
    }
    private fun tree(x:Int,y:Int,h:Int,color:Int=leaf){
        val r=h/4
        o(0x35202e31,x+4,y,r+3,r/2)
        l(0x593e31,x,y,x,y-h*2/3,3f)
        l(0x926443,x-1,y-1,x-2,y-h/2,1.1f)
        val top=y-h+r
        o(shade(color,.66),x+1,top+4,r,r+3)
        o(color,x-2,top,r,r+1)
        o(shade(color,1.24),x-r/3,top-r/2,r*2/3,r*2/3)
        if(fine)for(k in 0..43){
            val dx=(k*53+17)%(r*2)-r
            val dy=(k*k*7+13+k*3)%(r*2)-r
            if(dx*dx+dy*dy<=r*r)o(shade(color,1.11-(dx+dy)*.022),x+dx,top+dy,1+k%3)
        }
    }
    private fun person(x:Int,y:Int,c:Int){
        o(0x44243432,x+2,y,5,2)
        l(ink,x-1,y,x-1,y-6,1.5f);l(ink,x+2,y,x+1,y-6,1.5f)
        l(c,x,y-5,x,y-11,5f);o(0xd59c72,x,y-13,2)
        l(shade(c,.65),x+2,y-10,x+3,y-6,1.7f)
        l(shade(c,1.12),x-2,y-10,x-3,y-6,1.7f)
        o(0x473631,x,y-14,2,1)
    }
    private fun lamp(x:Int,y:Int){
        l(ink,x,y,x,y-27,2f)
        l(metal,x-1,y-1,x-1,y-26,.7f)
        l(ink,x-2,y-27,x+5,y-27,2f)
        if(night){o(0x33ffac42,x+3,y-25,9);o(0x44ffbc4a,x+3,y-25,5)}
        o(if(night)0xffe69d else trim,x+3,y-25,3,1)
    }
    private fun dial(x:Int,y:Int,r:Int){
        o(ink,x,y,r+2);o(amber,x,y,r);o(trim,x,y,r-1)
        for(i in 0..11){
            val a=i*PI/6
            o(ink,x+((r-3)*cos(a)).roundToInt(),y+((r-3)*sin(a)).roundToInt(),1)
        }
        l(ink,x,y,x-4,y-3,2f);l(ink,x,y,x+3,y-6,1.6f)
    }

    // Both exposed elevations have independent glass reflections and reveals.
    private fun facade(id:Int,w:Int,z:Int,floors:Int,wall:Int,shop:Boolean,tower:Boolean){
        val height=floors*18
        block(wall,w,z,height)
        val span=2*w
        val cols=if(tower)7 else if(w>=32)5 else if(w>=26)5 else 3
        for(s in -1..1 step 2){
            val dark=s==1
            val frame=if(dark)0x958e82 else trim
            fun patch(c:Int,x:Int,y:Int,width:Int,h:Int){
                val a=w-x/2-y-z
                val b=w-(x+width)/2-y-z
                f(c,s*x,a,s*(x+width),b,s*(x+width),b-h,s*x,a-h)
            }
            if(fine && id in 25..28)for(j in 1 until height step 3){
                patch(0x34493422,0,j,span,1)
                if(id==27 || id==28) for(i in (j%2)*4 until span step 8) patch(0x34493422,i,j,1,3)
            }
            for(j in 0 until floors){
                val y=j*18
                if(j>0){
                    patch(0x55203340,0,y-2,span,2)
                    patch(if(tower)metal else frame,0,y,span,1)
                }
                for(i in 0 until cols){
                    val a=1+i*(span-2)/cols
                    val b=1+(i+1)*(span-2)/cols
                    val width=b-a-2
                    val x=a+1
                    val lobby=j==0 && i==cols/2 && !dark
                    val full=tower || (j==0 && shop)
                    val bottom=if(lobby)0 else if(full)2 else 5
                    val dy=y+bottom
                    val h=15-bottom
                    val k=i*7+j*11+id+s
                    val c=if(lobby)ink else light(k)
                    patch(if(full)ink else frame,x-1,dy-1,width+2,h+2)
                    patch(ink,x,dy,width,h)
                    patch(if(dark && !night)shade(c,.72) else c,x,dy,width-1,h-1)
                    if(fine){
                        patch(if(night)0x55fffacb else 0x5cc3e7ef,x,dy+h/2,width-1,max(1,h/3))
                        patch(if(full)0x8524343d.toInt() else 0x92eddaca.toInt(),x,dy+h-4,width,1)
                        if(width>=5)patch(if(tower)ink else frame,x+width/2,dy,1,h)
                        if(!full && !lobby){
                            patch(0x6c2d2823,x-1,dy-2,width+2,1)
                            patch(frame,x-1,dy-1,width+2,1)
                        }
                        if(lobby)patch(amber,x+1,dy+6,1,2)
                    }
                }
                if(id in 28..31 && j>0 && (j+s+id)%2==0){
                    patch(0x8031323b.toInt(),4,y-1,span-8,3)
                    patch(frame,3,y+1,span-6,2)
                    patch(ink,4,y+7,span-8,1)
                    for(i in 4..span-4 step 3)patch(ink,i,y+3,1,4)
                    patch(leaf,span/2,y+3,7,3)
                }
            }
            patch(0x5c25222b,0,height-3,span,3)
            if(!tower)patch(frame,span-2,0,2,height)
        }
    }
    private fun pitched(w:Int,z:Int,c:Int){
        val r=w+3
        val rise=if(w>27)19 else 16
        // Ridge runs parallel to the lit elevation.
        val top= -z-rise
        f(shade(c,.72),-r,-r/2+top,0,-r-z,2*r,-z,r,r/2+top)
        f(shade(c,.6),0,r-z,2*r,-z,r,r/2+top)
        f(c,-2*r,-z,-r,-r/2+top,r,r/2+top,0,r-z)
        if(fine){
            for(k in 1..5){
                val x= -r-r*k/6
                val y= -r/2+top+(rise+r/2)*k/6
                l(shade(c,.72),x,y,x+2*r,y+r,1.1f)
                l(shade(c,1.13),x,y+1,x+2*r,y+r+1,.6f)
            }
            for(x in -r+3 until r step 6)
                l(0x4b512d1d,x,x/2+top,x-r,(x+r)/2-z,.8f)
        }
        l(shade(c,.56),-r*2,-z,0,r-z,3.8f)
        l(shade(c,1.3),-r*2,-z-1,0,r-z-1,1.1f)
        l(shade(c,1.24),-r,-r/2+top,r,r/2+top,2.2f)
        l(ink,0,r-z,r,r/2+top,2f);l(ink,r,r/2+top,r*2,-z,2f)
        o(ink,r,r/2-z-4,4);o(0x82acb0,r,r/2-z-4,2)
        slab(0x985e47,-15,1,-9,7,z+rise-5,13)
        slab(stone,-16,0,-8,8,z+rise+8,2)
        plane(ink,-14,2,-10,6,z+rise+10)
    }
    private fun flat(w:Int,z:Int,top:Int,green:Boolean=false){
        block(top,w+1,z,3)
        plane(if(green)leaf else 0x899396,2-w,2-w,w-2,w-2,z+3)
        if(fine)for(j in (4-w) until w-2 step 7)
            plane(0x3733474c,2-w,j,w-2,j+1,z+3)
        for(i in 0..1){
            val a=i*12-14
            slab(stone,a,-12,a+10,-3,z+3,5)
            o(metal,a+12,(a-7)/2-z-8,4,2)
            if(fine)l(ink,a+10,(a-7)/2-z-8,a+14,(a-7)/2-z-8,1f)
        }
        if(green)for(k in -1..1)tree(10*k-10,5*k+4-z,17)
        else{
            slab(metal,-10,5,12,11,z+3,2)
            plane(0x386383,-10,5,12,11,z+5)
            for(j in -10..12 step 5)plane(0x97babb,j,5,j+1,11,z+5)
        }
    }
    private fun canopy(w:Int,z:Int,color:Int){
        for(i in 0..9){
            val a= -2*w+3+i*(2*w-6)/10
            val b= -2*w+3+(i+1)*(2*w-6)/10
            val c=if(i%2==0)color else trim
            val y=w+a/2-z
            val v=w+b/2-z
            f(c,a,y,b,v,b-6,v+7,a-6,y+7)
            f(shade(c,.73),a-6,y+7,b-6,v+7,b-6,v+10,a-6,y+10)
        }
    }
    private fun building(id:Int,lv:Int){
        val house=id in 25..32
        val civic=id==63 || id==50 || id==44 || id==47
        val shop=id in 18..24 || id==45
        val modern=id==32 || id==38 || id==40 || id==24
        val mill=id in 33..39 || id==14 || id==13
        val w=when(id){50->16;32,25,26->22;18->19;63,7,23,24,47->34;else->26+id%4*2}
        val floors=lv-1+when(id){32->7;50->4;30,31,40->3;27,28,29,24,47,63,38,39->2;else->1}
        val wall=when(id){
            26->0xb08154
            27,28,36,19,6->0xc57f60
            29,31,63,44,47->0xe2d4bb
            25,21,20->0xf4dfaf
            45->0x9e5048
            else->if(modern)0x91acb8 else if(mill)0xa3a9a8 else 0xd4c6b4
        }
        val roof=when(id){25,27,19,21,33->tile;26,28,44->0x47576a;63,47,50->copper;else->accents[id%6]}
        val z=4+18*floors
        if(house || civic)tree(-57,-8,34+lv*4,0x679045)
        block(0x848780,w+1,0,4)
        facade(id,w,4,floors,wall,shop,modern)
        block(if(modern)metal else trim,w+1,z,2)
        if(id in 25..28 || id in 19..21 || id==33 || id==34 || id==6 || civic){
            pitched(w,z+3,roof)
        }else flat(w,z+2,if(modern)metal else stone,id==31 || id==40)
        if(mill && id !in 33..34 && id!=38){
            for(j in 0..(id%3)){
                val x=14-j*14
                val y= -z-6-j*3
                val h=35+lv*6
                l(ink,x,y,x,y-h,10f)
                l(0xc07154,x-1,y,x-1,y-h,7f)
                for(k in 1..2)l(trim,x-1,y-h+11*k,x-1,y-h+11*k-5,8f)
                l(0xe39672,x-3,y,x-3,y-h,1f)
                o(stone,x,y-h,6,3);o(ink,x,y-h,4,2)
            }
        }
        if(id==63 || id==50){
            val base=z+16
            block(stone,12,base,24)
            block(trim,14,base+23,3)
            val t= -base-26
            f(0x3f9483,-28,t,0,t-30,0,t+14)
            f(0x235960,0,t+14,0,t-30,28,t)
            l(amber,0,t-29,0,t-47,1.6f);o(amber,0,t-31,3)
            f(0xd25b39,1,t-46,22,t-41,1,t-36)
            dial(-11,t+19,9);dial(12,t+19,9)
        }
        if(civic && id!=50){
            for(i in 0..2)slab(stone,-16+i,w,16-i,w+10-i*3,0,1+i*2)
            for(x in -14..14 step 7){
                if(x==0)continue
                val y=(x+w+4)/2-4
                l(0x968577,x-w-4,y,x-w-4,y-18,4f)
                l(trim,x-w-5,y,x-w-5,y-18,2.5f)
            }
            slab(trim,-17,w,17,w+8,21,3)
        }else if(shop){
            canopy(w,22,if(id==19)tile else if(id==20)copper else roof)
            if(id==20 || id==19)for(k in 0..1){
                val x=k*19-45
                l(ink,x,33+x/2,x,25+x/2,2f)
                o(0x9b6846,x,25+x/2,7,4)
                o(trim,x,24+x/2,6,3)
            }
        }else if(!mill && !modern) slab(stone,-6,w,6,w+7,0,3)
        if(id==32){
            block(metal,13,z+5,12)
            block(0xbcd2dc,9,z+17,6)
            l(ink,0,-z-22,0,-z-41,2f);o(0xff5646,0,-z-42,2)
        }
        if(id==5 || id==6 || id==7 || id==8 || mill){
            for(j in 0..2){
                val a= -24+j*14
                val c=accents[(id+j)%6]
                slab(c,a,34,a+12,42,0,7)
                if(fine)for(k in 1..11 step 3){
                    val y=(a+k+42)/2
                    l(shade(c,.64),a+k-42,y,a+k-42,y-7,.7f)
                }
            }
        }else{
            tree(55,5,30+id%4*4,if(id%3==1)0x969040 else leaf)
            if(fine)person(15,35,roof)
        }
        if(civic || shop)lamp(-9,35)
    }

    private fun market(id:Int,lv:Int){
        val c=if(id==16)0xc85743 else copper
        for(k in 0 until if(id==22)3 else 1){
            val x=if(id==22) (k-1)*38 else 0
            val y=if(k==1)21 else 0
            val a=(x+2*y)/2
            val b=(2*y-x)/2
            val w=if(id==22)14 else 19
            slab(c,a-w,b-10,a+w,b+10,2,13)
            slab(trim,a-w-1,b-11,a+w+1,b+11,15,2)
            for(side in -1..1 step 2){
                val e=x+side*w-9
                val t=y+side*w/2+4
                l(ink,e,t-17,e,t-32,2f)
                if(id==16){o(ink,e,t,6);o(stone,e,t,4);o(ink,e,t,1)}
            }
            for(j in -1..1)l(stone,x+j*6-10,y+j*3-1,x+j*6-10,y+j*3-6,1f)
            for(i in 0..5){
                val u=a-w+i*w/3
                val v=a-w+(i+1)*w/3
                val color=if(i%2==0)c else trim
                slab(color,u,b-13,v,b+13,30+lv,3)
                val e=u-b-13
                l(shade(color,.8),e,(u+b+13)/2-30-lv,v-b-13,(v+b+13)/2-30-lv,4f)
                o(accents[i],u-b,(u+b)/2-18,3)
            }
        }
        if(id!=22){tree(-52,-7,41);tree(46,-11,33);lamp(35,16)}
        person(-19,22,amber)
        if(lv>=2 || fine)person(-7,24,metal)
    }
    private fun park(id:Int,lv:Int){
        plane(0xcfb993,-50,-6,50,6,0);plane(0xe6ce9f,-6,-50,6,50,0)
        for(k in -2..2){
            val x=k*24
            val y=abs(k)*6-19
            if(id!=41 && k!=0)tree(x,y,36+(k+2)*4+lv*3,if(k%2==0)leaf else 0x75934a)
        }
        if(id==43){
            l(tile,2,2,13,-30,3f);l(tile,13,-30,33,11,3f)
            l(metal,13,-30,40,-19,3f);l(ink,24,-25,24,0,1.5f);l(ink,30,-23,30,2,1.5f)
            l(amber,22,0,32,4,3f)
        }
        for(j in -2..2){
            val x=j*25
            val y=29-abs(j)*8
            o(0x467549,x,y,13,6)
            for(k in 0..(if(fine)16 else 5)){
                o(if(k%2==0)0x6f993c else 0x497b45,x+(k*7)%19-9,y-3+(k*3)%7-3,4,3)
                o(if(j%2==0)0xf6c864 else 0xe5826e,x+(k*7)%19-10,y-5+(k*3)%7-3,2)
            }
        }
        if(id==46 || id==42){tree(-55,8,42,0x728b37);tree(50,8,48)}
        lamp(-32,8);person(-8,4,0xba5541)
        if(id==41 || id==46)person(6,7,metal)
    }
    private fun infrastructure(id:Int,lv:Int){
        when(id){
            4->{
                slab(metal,-28,-12,28,9,0,3)
                for(j in -2..2){
                    val x=j*12
                    l(ink,x+10,x/2-5,x+10,x/2-31,2f)
                    l(ink,x-8,x/2+4,x-8,x/2-22,1.5f)
                }
                slab(copper,-29,-13,29,11,26,3)
                slab(0xb4794b,-21,-4,16,4,5,2)
                person(-25,9,tile);lamp(34,8)
            }
            9->{
                for(s in -1..1 step 2){
                    l(ink,s*25,7,s*17,-47,4f)
                    l(metal,s*23,5,-s*17,-40,2f)
                }
                l(metal,0,13,0,-32,3f)
                val y= -40-5*lv
                o(ink,0,y,29,13)
                f(0x447884,-29,y,29,y,29,y-29,-29,y-29)
                for(x in -28..28 step 2){
                    val d=(sqrt((841-x*x).toDouble())*.42).toInt()
                    l(shade(0x5d9caa,1-x*.012),x,y+d,x,y-27+d,2.2f)
                }
                o(trim,0,y-28,30,13);o(0x8098a1,0,y-30,26,11)
                o(metal,0,y-40,7,3)
                for(k in 0..9)l(stone,-21,y+5*k,-15,y+5*k+2,1.5f)
            }
            10->{
                for(k in -1..1){
                    val a=k*24
                    slab(metal,a-9,-25,a+9,15,0,19)
                    for(j in -2..2)l(ink,a-15+j*3,(a+15+j*3)/2-3,a-15+j*3,(a+15+j*3)/2-16,1.3f)
                    for(j in -1..1){
                        val x=a-j*12
                        l(ink,x,(a+j*12)/2-19,x,(a+j*12)/2-30,3f)
                        o(amber,x,(a+j*12)/2-30,3,2)
                    }
                }
            }
            11->{
                for(k in -1..1){
                    val b=k*27
                    for(j in -2..1){
                        val a=j*18
                        slab(metal,a,b,a+2,b+2,0,9)
                        val u=a-b
                        val v=(a+b)/2
                        f(0x245480,u+9,v-21,u+26,v-13,u+7,v+11,u-10,v+3)
                        for(q in 0..3)l(0x86bbcc,u+9-q*6,v-21+q*8,u+26-q*6,v-13+q*8,1.1f)
                        for(q in 0..2)l(0x8ec5de,u+9+q*8,v-21+q*4,u-10+q*8,v+3+q*4,1f)
                    }
                }
            }
            12->{
                val y= -77-lv*11
                block(stone,9,0,4)
                f(0xc2c8c8,-6,0,6,0,3,y,-3,y)
                l(trim,-3,-3,-2,y,3f)
                for(k in 0..2){
                    val a=k*PI*2/3+.15
                    val x=(cos(a)*54).toInt()
                    val b=(sin(a)*54).toInt()
                    f(trim,0,y,x/3-b/11,y+b/3+x/11,x,y+b,x/3,y+b/3)
                    l(metal,x,y+b,x/3,y+b/3,1.2f)
                    l(tile,x,y+b,x*9/10,y+b*9/10,2.5f)
                }
                o(metal,0,y,6);o(trim,-1,y-1,4)
            }
        }
    }
    private fun landmark(id:Int,lv:Int){
        block(stone,32,0,5)
        when(id){
            15,51,53->{
                val r=if(id==53)48 else 37
                val y= -24-lv*6
                val c=when(id){53->0x4d9779;51->0xb2bfc7;else->0x378699}
                block(metal,28,5,-y-5)
                o(ink,0,y,r+3,r/2)
                o(shade(c,.74),0,y-8,r,r)
                o(c,-5,y-12,r-5,r-5)
                o(shade(c,1.24),-12,y-21,r/2,r/2)
                for(k in -3..3){
                    var x0=0;var y0=y-8-r
                    for(j in 1..12){
                        val a=j*PI/18
                        val x1=(sin(a)*k*r/3).roundToInt()
                        val y1=y-8-(cos(a)*r).roundToInt()
                        l(if(k<0)trim else metal,x0,y0,x1,y1,1.4f)
                        x0=x1;y0=y1
                    }
                }
                if(id==51){l(ink,0,y-10,38,y-61,12f);l(stone,-3,y-10,35,y-61,5f)}
                else if(id==15)for(k in 0..2)l(0x70eada,-18+k*10,12+k*5,-11+k*10,16+k*5,3f)
            }
            48,49->{
                o(metal,0,-5,49,24);o(trim,0,-7,48,23);o(0x51a3b8,0,-7,43,20)
                block(stone,12,6,14)
                if(id==48){
                    for(k in -3..3){
                        val a= -39-8*lv+abs(k)*6
                        for(j in 0..14){
                            val x=k*j
                            val y=a+(j-5)*(j-5)/3
                    if(j>0)l(0x73ddfaff,k*(j-1),a+(j-6)*(j-6)/3,x,y,2f)
                    o(if(j%2==0)0xcdf4f5 else 0x79c8dd,x,y,1)
                        }
                    }
                    o(trim,0,-29,18,8);o(glass,0,-31,14,6)
                }else{
                    f(0xa87846,-12,-13,-19,-42,0,-58,18,-37,12,-14)
                    f(0xd29853,-26,-73,-9,-61,7,-61,24,-73,20,-43,0,-29,-20,-43)
                    f(0xf9d590,-20,-43,0,-35,20,-43,0,-26)
                    o(ink,-10,-48,2);o(ink,10,-48,2);o(ink,0,-36,3)
                }
            }
            52->{
                val y= -64-lv*7
                for(s in -1..1 step 2)l(metal,s*31,6,0,y,5f)
                for(j in 0..47){
                    val a=j*PI/24
                    val x=(cos(a)*52).roundToInt()
                    val h=y+(sin(a)*52+cos(a)*14).roundToInt()
                    val b=a+PI/24
                    l(ink,x,h,(cos(b)*52).roundToInt(),y+(sin(b)*52+cos(b)*14).roundToInt(),2.5f)
                    if(j%4==0){
                        l(metal,0,y,x,h,1.5f)
                        o(accents[(j/4)%6],x,h+5,7,8)
                        o(ink,x,h+4,6,4);o(trim,x-2,h+2,2,1)
                    }
                }
                o(amber,0,y,10);o(ink,0,y,6)
            }
            54->{
                val y= -77-12*lv
                for(k in -1..1 step 2){
                    l(metal,k*18,-7,k*18,y+18,12f)
                    l(trim,k*18-2,-7,k*18-2,y+18,6f)
                }
                f(trim,-12,-8,-12,y,0,y-32,12,y,12,-8)
                f(0x9bb0bf,5,-8,5,y,0,y-32,12,y,12,-8)
                f(tile,-12,y,0,y-32,12,y)
                o(glass,0,y+22,7)
                for(j in 0..2)l(ink,-12,-12-6*j,12,-12-6*j,2.4f)
            }
        }
    }
    private fun car(swap:Boolean,body:Int){
        fun box(c:Int,a:Int,b:Int,u:Int,v:Int,z:Int,h:Int){
            if(swap)slab(c,b,a,v,u,z,h) else slab(c,a,b,u,v,z,h)
        }
        box(0x55243b48,-17,1,19,19,0,1)
        box(body,-17,3,16,17,2,6)
        box(ink,-10,4,9,16,8,5)
        box(body,-9,4,8,16,13,1)
        box(0x678696,9,5,10,15,9,4)
        box(0x8aabb7,-8,16,-3,17,9,3)
        box(0x73929f,0,16,7,17,9,3)
        for(x in -10..10 step 20){
            val u=if(swap)17-x else x-17
            o(ink,u,(x+17)/2-3,3,4);o(metal,u,(x+17)/2-3,2)
        }
        for(j in 4..13 step 9)box(trim,15,j,17,j+3,5,2)
    }
    private fun road(id:Int,links:Int,lv:Int){
        val asphalt=when(id){1->0x998c7c;2->0x535e67;else->0x59696b}
        for(pad in 1 downTo 0){
            val w=if(pad==1)31 else 20
            val c=if(pad==1)stone else asphalt
            plane(c,-w,-w,w,w,0)
            if(links and 1!=0)plane(c,-50,-w,0,w,0)
            if(links and 2!=0)plane(c,0,-w,50,w,0)
            if(links and 4!=0)plane(c,-w,-50,w,0,0)
            if(links and 8!=0)plane(c,-w,0,w,50,0)
        }
        if(id==1 && fine){
            for(i in -48..48 step 6)for(j in -48..48 step 6){
                if((abs(i)<20 && (abs(j)<20 || links and (if(j<0)4 else 8)!=0)) ||
                    (abs(j)<20 && links and (if(i<0)1 else 2)!=0))
                    plane(if((i+j)%12==0)0xad9f8d else 0xa69987,i-2,j-2,i+3,j+3,0)
            }
        }else if(id!=1){
            for(k in 0..3)if(links and (1 shl k)!=0){
                val s=if(k%2==0)-1 else 1
                for(j in 28..45 step 13){
                    if(k<2)plane(trim,j*s,-1,(j+7)*s,1,0)
                    else plane(trim,-1,j*s,1,(j+7)*s,0)
                }
                if(links!=3 && links!=12 && (k==3 || k==1)) for(i in -16..16 step 6){
                    if(k==3)plane(stone,i,22,i+3,29,0) else plane(stone,22,i,29,i+3,0)
                }
            }
        }
        if(id==3){tree(-64,0,35+lv*3);lamp(59,4)}
        if(id!=1 && (links==3 || links==12)){
            if(lv==2)car(links==12,0xb45a45)
            if(lv==3)car(links==12,0xd6d3c6)
            if(lv!=2)person(4,27,if(lv==3)metal else tile)
        }
    }
    fun render(id:Int,lv:Int,links:Int=3){
        if(id in 1..3){road(id,links,lv);return}
        val garden=id in 25..28 || id in 41..43 || id==46 || id==12
        if(!garden){
            plane(0xb8b9ae,-44,-44,44,44,0)
            plane(0xcac8b9,-42,-42,42,42,0)
            if(fine)for(k in -40..40 step 8){
                plane(0x30637072,k,-42,k+1,42,0)
                plane(0x30637072,-42,k,42,k+1,0)
            }
        }else if(id in 25..28){
            plane(stone,-6,12,6,50,0)
            for(j in 0..4)slab(leaf,14+j*5,39,19+j*5,44,0,6)
        }
        if(id !in 41..43 && id!=46){
            for(k in 1..3)o(0x1c162933,9+k*2,4,60-k*4,25-k*2)
            if(id !in 16..17 && id!=12)f(0x2422363f,-33,8,23,-20,80,-2,26,25)
        }
        when(id){
            4, in 9..12->infrastructure(id,lv)
            16,17,22->market(id,lv)
            in 41..43,46->park(id,lv)
            15,48,49,51,52,53,54->landmark(id,lv)
            else->building(id,lv)
        }
    }
}
