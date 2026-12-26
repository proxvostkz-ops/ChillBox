package com.chill.box.city

import java.math.BigInteger

object TownCode {
    private const val ABC="0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private val radix=BigInteger.valueOf(62)
    private val widths=listOf(86,135,194,264,344)
    private fun crc(tier:Int,bytes:ByteArray):String {
        var v=65535
        for(b in byteArrayOf(1,tier.toByte())+bytes){
            v=v xor ((b.toInt() and 255) shl 8)
            repeat(8){v=((v shl 1) xor if(v and 32768!=0)0x1021 else 0) and 65535}
        }
        return v.toString(16).uppercase().padStart(4,'0')
    }
    fun encode(t:Town):String {
        val tier=sizes.indexOf(t.n)+1
        val bytes=ByteArray(t.cells.size){i->val a=t.cells[i]; if(a.id==0)0 else (a.id*4+a.lv).toByte()}
        var num=BigInteger(1,bytes)
        val body=StringBuilder()
        while(num.signum()>0){
            val parts=num.divideAndRemainder(radix)
            body.append(ABC[parts[1].toInt()])
            num=parts[0]
        }
        return "CBTOWN1-"+tier+"-"+body.reverse().toString().padStart(widths[tier-1],'0')+"-"+crc(tier,bytes)
    }
    fun decode(code:String):Town {
        require(code.length<=359)
        val parts=code.split('-')
        require(parts.size==4 && parts[0]=="CBTOWN1" && parts[1].length==1)
        val tier=parts[1].toInt()
        require(tier in 1..5 && parts[2].length==widths[tier-1])
        val n=sizes[tier-1]
        var num=BigInteger.ZERO
        for(ch in parts[2]){
            val d=ABC.indexOf(ch)
            require(d>=0)
            num=num*radix+BigInteger.valueOf(d.toLong())
        }
        require(num.bitLength()<=n*n*8)
        val bytes=ByteArray(n*n)
        for(i in bytes.indices.reversed()){bytes[i]=num.toByte();num=num.shiftRight(8)}
        require(parts[3]==crc(tier,bytes))
        val seen=mutableSetOf<Int>()
        val cells=bytes.mapIndexed{i,raw->
            val x=raw.toInt() and 255
            val id=x/4
            if(i==hall(n)){require(x==253); Lot(63)}
            else if(x==0)Lot()
            else {
                require(id in 1..54 && x%4!=0 && (id<48 || seen.add(id)))
                Lot(id,x%4)
            }
        }
        return Town(n,cells,0)
    }
    fun save(t:Town) = listOf(encode(t),t.funds,t.at,t.elapsed,t.accrual,t.album,t.cells.joinToString(","){it.paid.toString()}).joinToString("|")
    fun load(s:String):Town {
        val p=s.split('|')
        val t=decode(p[0])
        val paid=p[6].split(',').map{it.toInt()}
        require(paid.size==t.cells.size && p[1].toInt() in 0..999999 && p[3].toLong() in 0L..DAY)
        return t.copy(funds=p[1].toInt(),at=p[2].toLong(),elapsed=p[3].toLong(),accrual=p[4].toLong(),
            album=p[5].toLong(),cells=t.cells.mapIndexed{i,a->require(paid[i] in 0..a.total);a.copy(paid=paid[i])})
    }
}
