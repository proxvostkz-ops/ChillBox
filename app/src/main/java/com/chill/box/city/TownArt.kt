package com.chill.box.city

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext
import android.content.Intent
import android.graphics.*
import androidx.core.content.FileProvider
import com.chill.box.core.*
import java.io.File
import kotlin.math.*

// Cached transparent layers are scoped to one board. Rasterize at a higher
// resolution only when additional details can actually be seen.
private class PlotPaint(val canvas:Canvas,val night:Boolean,val pixel:Boolean,val saturated:Boolean):PlotSurface{
    private val p=Paint().apply{isAntiAlias=!pixel}
    private val path=Path()
    private fun color(c:Int){
        val base=if(c ushr 24==0) c or (255 shl 24) else c
        p.color=when{
            night && (c==0xffbd62 || c==0xffe29a || c==0xffe69d || c==0x33ffac42 || c==0x44ffbc4a)->base
            night ->Color.argb(Color.alpha(base),Color.red(base)*45/100,Color.green(base)*60/100,(Color.blue(base)*77/100+23).coerceAtMost(255))
            saturated ->{
                val avg=(Color.red(base)+Color.green(base)+Color.blue(base))/3
                fun tone(v:Int)=(v+(v-avg)/3).coerceIn(0,255)
                Color.argb(Color.alpha(base),tone(Color.red(base)),tone(Color.green(base)),tone(Color.blue(base)))
            }
            else->base
        }
    }
    override fun face(color:Int,points:IntArray){
        color(color)
        path.rewind()
        path.moveTo(points[0].toFloat(),points[1].toFloat())
        for(i in 2 until points.size step 2)path.lineTo(points[i].toFloat(),points[i+1].toFloat())
        path.close()
        canvas.drawPath(path,p)
    }
    override fun stroke(color:Int,x:Int,y:Int,u:Int,v:Int,width:Float){
        color(color);p.strokeWidth=width
        canvas.drawLine(x.toFloat(),y.toFloat(),u.toFloat(),v.toFloat(),p)
    }
    override fun oval(color:Int,x:Int,y:Int,rx:Int,ry:Int){
        color(color)
        if(pixel)canvas.drawRect((x-rx).toFloat(),(y-ry).toFloat(),(x+rx).toFloat(),(y+ry).toFloat(),p)
        else canvas.drawOval((x-rx).toFloat(),(y-ry).toFloat(),(x+rx).toFloat(),(y+ry).toFloat(),p)
    }
}

class TownArt(val style:VisualStyle,val theme:GameTheme,private val streaming:Boolean=false){
    private val night=theme==GameTheme.DARK
    private val contrast=theme==GameTheme.HIGH_CONTRAST
    private val pixel=style==VisualStyle.RETRO_8BIT||style==VisualStyle.ARCADE_16BIT
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val blit=Paint().apply{isFilterBitmap=!pixel}
    private val unpoweredBlit = Paint(blit).apply {
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
    }
    private val rect=RectF()
    private val path=Path()
    private val grass=if(night)0x30584d else 0x91b379
    private val ink=if(night)0x152339 else 0x304555
    private val gold=0xffbd46
    private val layers=object:android.util.LruCache<Int,Bitmap>(16*1024*1024){
        override fun sizeOf(key:Int,value:Bitmap)=value.allocationByteCount
    }
    private fun c(v:Int)=v or (255 shl 24)
    private fun shade(v:Int,f:Float)=Color.rgb((Color.red(v)*f).toInt(),(Color.green(v)*f).toInt(),(Color.blue(v)*f).toInt())
    private fun Canvas.shape(color:Int,vararg a:Int){
        path.rewind()
        path.moveTo(a[0].toFloat(),a[1].toFloat())
        for(i in 2 until a.size step 2)path.lineTo(a[i].toFloat(),a[i+1].toFloat())
        path.close()
        p.color=c(color)
        drawPath(path,p)
    }
    private fun Canvas.disk(x:Int,y:Int,r:Int,color:Int){
        p.color=c(color)
        drawCircle(x.toFloat(),y.toFloat(),r.toFloat(),p)
    }
    private fun Canvas.line(x:Int,y:Int,u:Int,v:Int,w:Int,col:Int){
        p.color=c(col);p.strokeWidth=w.toFloat()
        drawLine(x.toFloat(),y.toFloat(),u.toFloat(),v.toFloat(),p)
    }
    // Hold every visible model at the selected resolution, even on a dense
    // 24×24 map. Repeated buildings share a layer regardless of their tile.
    private var previousCells:List<Lot>?=null
    private var variants=0
    private var limit=512
    private fun chooseDetail(t:Town,clip:Rect){
        if(previousCells!==t.cells){
            previousCells=t.cells
            variants=t.cells.asSequence().filter{it.id>3}.map{it.id*4+it.lv}.distinct().count()+
                minOf(48,t.cells.count{it.id in 1..3})
        }
        val visible=minOf(variants,((clip.width()+200L)*(clip.height()+210L)/2500L).toInt())
        limit=when{
            visible<=11->512
            visible<=26->352
            visible<=48->256
            visible<=90->192
            else->144
        }
    }
    // All queue and LRU accesses stay on the UI thread. The worker draws into
    // its own private bitmap and only hands it back after the canvas is done.
    private class Request(val key:Int,val id:Int,val level:Int,val links:Int,val top:Int,val pixels:Int)
    private val todo=linkedMapOf<Int,Request>()
    private val signal=Channel<Unit>(Channel.CONFLATED)

    private fun raster(id:Int,lv:Int,links:Int,top:Int,pixels:Int):Bitmap {
        val safeW=pixels.coerceAtLeast(16)
        val s=safeW/200f
        val safeH=ceil((top+52)*s).toInt().coerceAtLeast(16)
        val bitmap=Bitmap.createBitmap(safeW,safeH,Bitmap.Config.ARGB_8888)
        val target=Canvas(bitmap)
        target.scale(s,s)
        target.translate(100f,top.toFloat())
        UrbanArt(PlotPaint(target,night,pixel,style==VisualStyle.CARTOON),night,contrast,
            style==VisualStyle.CARTOON,safeW>=192).render(id,lv,links)
        return bitmap
    }

    suspend fun prepareVisible(redraw:()->Unit) {
        for (event in signal) {
            while(true){
                val batch=synchronized(todo){ todo.values.take(4) }
                if(batch.isEmpty()) break
                val ready=withContext(Dispatchers.Default) {
                    batch.map{ r->runCatching{ raster(r.id,r.level,r.links,r.top,r.pixels).also{it.prepareToDraw()} }.getOrNull() }
                }
                var changed=false
                synchronized(todo){
                    batch.forEachIndexed { i,r ->
                        val bmp=ready[i]
                        if(todo.remove(r.key)!=null && bmp!=null){
                            layers.put(r.key,bmp)
                            changed=true
                        }
                    }
                }
                if(changed) redraw()
            }
        }
    }

    // Reuse a previously drawn tile during pinch zoom. A cold miss needs only
    // a small preview until the worker produces the full resolution layer.
    private val previousSize by lazy(LazyThreadSafetyMode.NONE) { IntArray(ART_SLOTS*4*16) }
    private val grassLines by lazy(LazyThreadSafetyMode.NONE) { makeGrassLines() }
    private fun makeGrassLines()=Array(44){seed->
        FloatArray(32*4).apply {
            for(k in 1..32){
                val u=(seed*31+k*17)%44-22
                val v=(seed*13+k*k*3)%44-22
                val offset=(((k-1)%2)*16+(k-1)/2)*4
                this[offset]=(u-v).toFloat()
                this[offset+1]=(u+v)*.5f
                this[offset+2]=this[offset]+1
                this[offset+3]=this[offset+1]-.8f
            }
        }
    }
    private fun Canvas.layer(id:Int,lv:Int,links:Int,width:Float,need:Need?=null){
        val resolution=when{
            style==VisualStyle.RETRO_8BIT->if(width<240)112 else 224
            width<=145->144
            style==VisualStyle.ARCADE_16BIT->if(width<300)224 else 352
            width<240->256
            width<355->352
            else->512
        }.coerceAtMost(limit)
        val top=when(id){1,2,3->56;32,50,63,in collectibleIds->240;12,52,54,14,47,38,39,36,37,13,35->184;else->148}
        val safeId=id.coerceIn(0,ART_SLOTS-1)
        val safeLv=lv.coerceIn(0,3)
        val safeLinks=links.coerceIn(0,15)
        val key=(((resolution*ART_SLOTS+safeId)*4+safeLv)*16+safeLinks)
        val model=(safeId*4+safeLv)*16+safeLinks
        val prevKey=if(model in previousSize.indices) previousSize[model] else 0
        val bitmap=layers.get(key)?.also{ if(streaming && model in previousSize.indices) previousSize[model]=key } ?: if(streaming && resolution>144){
            synchronized(todo){ if(key !in todo) todo[key]=Request(key,safeId,safeLv,safeLinks,top,resolution) }
            val small=144*ART_SLOTS*4*16+model
            layers.get(prevKey) ?: layers.get(small) ?: raster(safeId,safeLv,safeLinks,top,144).also {
                layers.put(small,it)
                if(model in previousSize.indices) previousSize[model]=small
            }
        }else{
            raster(safeId,safeLv,safeLinks,top,resolution).also{
                layers.put(key,it)
                if(streaming && model in previousSize.indices) previousSize[model]=key
            }
        }
        rect.set(-50f,-top*.5f,50f,26f)
        drawBitmap(bitmap,null,rect,if(need==Need.POWER) unpoweredBlit else blit)
    }
    fun icon(canvas:Canvas,id:Int)=with(canvas){
        shape(grass,0,-25,50,0,0,25,-50,0)
        layer(id,1,3,130f)
    }
    fun portrait(canvas:Canvas,lot:Lot,w:Float,h:Float,need:Need?=null)=with(canvas){
        val upper=when(lot.id){
            32,50,63,in collectibleIds->112f
            12,52,54,35,36,37,38,39,14,31->84f
            in 1..4,16,17,22,41,42,43,46->33f
            55,56->58f
            else->68f
        }
        val zoom=minOf(w/108f,h/(upper+32f))
        save()
        translate(w/2,h/2+(upper-27)*zoom/2)
        scale(zoom,zoom)
        shape(shade(grass,.6f),-50,0,0,25,50,0,50,4,0,29,-50,4)
        shape(grass,0,-25,50,0,0,25,-50,0)
        layer(lot.id,lot.lv,3,512f,need)
        restore()
    }
    fun draw(canvas:Canvas,t:Town,scale:Float,cx:Float,cy:Float,pick:Int=-1,ghost:Int=-1){
        val n=t.n
        val a=t.cells
        val stats=t.stats
        with(canvas){
            save();translate(cx,cy);scale(scale,scale)
            val clip=clipBounds
            chooseDetail(t,clip)
            if(streaming)synchronized(todo){todo.clear()}
            for(pass in 0..1)for(d in 0..2*n-2)for(x in maxOf(0,d-n+1)..minOf(n-1,d)){
                val y=d-x
                val i=y*n+x
                val pos=(x-y)*50f
                val row=(d-n+1)*25f
                if(pos+52<clip.left||pos-52>clip.right||row+38<clip.top||row-122>clip.bottom)continue
                val lot=a[i]
                save();translate(pos,row)
                if(pass==0){
                    if(x==n-1)shape(if(night)0x213541 else 0x735c49,0,25,50,0,50,9,0,34)
                    if(y==n-1)shape(if(night)0x26454c else 0x99785a,-50,0,0,25,0,34,-50,9)
                    val ground=when(i){pick->gold;ghost->0x6cdfe3;else->shade(grass,1f-((x*7+y*5)%4)*.023f)}
                    shape(if(contrast)ink else shade(grass,.81f),0,-25,50,0,0,25,-50,0)
                    shape(ground,0,-24,49,0,0,24,-49,0)
                    if(lot.id==0 && scale>1.3f){
                        p.strokeWidth=.6f
                        val strokes=grassLines[i%44]
                        p.color=0x45f7edbb
                        drawLines(strokes,0,64,p)
                        p.color=0x33334c30
                        drawLines(strokes,64,64,p)
                    }
                }else{
                    val need=lot.mapWarning(stats.needs[i])
                    if(lot.id!=0){
                        var mask=0
                        if(lot.id in 1..3){
                            fun road(j:Int)=a[j].id in 1..3 || a[j].id==63
                            if(x>0 && road(i-1))mask+=1
                            if(x+1<n && road(i+1))mask+=2
                            if(y>0 && road(i-n))mask+=4
                            if(y+1<n && road(i+n))mask+=8
                        }
                        val detail=if(lot.id in 2..3)when((x+2*y+lot.lv)%5){
                            0->2; 3->3; else->1
                        } else lot.lv
                        layer(lot.id,detail,mask,100*scale,need)
                    }
                    if(need==Need.POWER){
                        disk(26,-22,11,if(contrast) 0x000000 else 0x313d49)
                        shape(0xffdd73,27,-31,21,-21,26,-21,25,-14,32,-24,27,-24)
                        line(19,-29,34,-15,2,0xffffff)
                    }else if(need!=null){
                        disk(26,-22,9,0xc44532);line(26,-27,26,-22,3,0xffffff);disk(26,-18,1,0xffffff)
                    }
                    if(i==pick){line(-46,1,0,24,4,gold);line(0,24,46,1,4,gold)}
                }
                restore()
            }
            restore()
            if(streaming && synchronized(todo){todo.isNotEmpty()})signal.trySend(Unit)
        }
    }

    fun postcard(context:Context,t:Town,ru:Boolean,showFox:Boolean,cityName:String,portrait:Int):Intent {
        val bmp=Bitmap.createBitmap(1080,1350,Bitmap.Config.ARGB_8888)
        try{
            val canvas=Canvas(bmp)
            canvas.drawColor(c(if(night)0x142c42 else 0xfff1d6))
            p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD
            val safeTitle=cityName.ifBlank{"ChillTown"}.take(24)
            p.textSize=if(safeTitle.length>15)56f else 74f;p.color=c(if(night)gold else ink)
            canvas.drawText(safeTitle,540f,136f,p)
            p.textSize=38f
            canvas.drawText("${t.n} × ${t.n}   •   ${t.stats.active} "+(if(ru)"зданий" else "buildings")+"   •   ${t.stats.rating}%",540f,212f,p)
            draw(canvas,t,980f/(100*t.n),540f,690f)
            if(showFox){
                val fox = BitmapFactory.decodeResource(context.resources, portrait)
                val scale = 234f / maxOf(fox.width, fox.height)
                val halfW = (fox.width * scale / 2).toInt()
                val halfH = (fox.height * scale / 2).toInt()
                canvas.drawBitmap(fox, null, Rect(540-halfW,1103-halfH,540+halfW,1103+halfH), p)
            }
            p.textSize=44f;p.color=c(if(night)gold else ink)
            canvas.drawText("ChillBox",540f,1280f,p)
            val f=File(context.cacheDir,"town-cards/ChillTown.png")
            f.parentFile?.mkdirs()
            f.outputStream().use{check(bmp.compress(Bitmap.CompressFormat.PNG,100,it))}
            val uri=FileProvider.getUriForFile(context,context.packageName+".towncards",f)
            return Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type="image/png";putExtra(Intent.EXTRA_STREAM,uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },null)
        }finally{bmp.recycle()}
    }
}
