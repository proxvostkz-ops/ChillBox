package com.chill.box.city

import java.math.BigInteger

object TownCode {
    private const val ABC="0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private val radix=BigInteger.valueOf(62)
    // One byte per lot, padded to a fixed number of base-62 digits per tier.
    private val widths=sizes.map { n -> kotlin.math.ceil(n*n*8.0/kotlin.math.log2(62.0)).toInt() }
    val maxLength = widths.last() + 15
    private fun crc(tier:Int,bytes:ByteArray,version:Int):String {
        var v=65535
        for(b in byteArrayOf(version.toByte(),tier.toByte())+bytes){
            v=v xor ((b.toInt() and 255) shl 8)
            repeat(8){v=((v shl 1) xor if(v and 32768!=0)0x1021 else 0) and 65535}
        }
        return v.toString(16).uppercase().padStart(4,'0')
    }
    fun encode(t:Town):String {
        val tier=sizes.indexOf(t.n)+1
        val version = if (t.cells.any { it.id in collectibleIds }) 2 else 1
        // Multiples of four were invalid in v1. Use them for the 24 prize variants.
        val bytes = ByteArray(t.cells.size) { i ->
            val a = t.cells[i]
            when (a.id) {
                0 -> 0
                in collectibleIds -> (4 * ((a.id - 64) * 3 + a.lv)).toByte()
                else -> (a.id * 4 + a.lv).toByte()
            }
        }
        var num=BigInteger(1,bytes)
        val body=StringBuilder()
        while(num.signum()>0){
            val parts=num.divideAndRemainder(radix)
            body.append(ABC[parts[1].toInt()])
            num=parts[0]
        }
        return "CBTOWN"+version+"-"+tier+"-"+body.reverse().toString().padStart(widths[tier-1],'0')+"-"+crc(tier,bytes,version)
    }
    fun decode(code:String):Town {
        require(code.length<=maxLength)
        val parts=code.split('-')
        require(parts.size==4 && parts[0] in setOf("CBTOWN1","CBTOWN2") && parts[1].length==1)
        val version=parts[0].last().digitToInt()
        val tier=parts[1].toInt()
        require(tier in 1..sizes.size && parts[2].length==widths[tier-1])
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
        require(parts[3]==crc(tier,bytes,version))
        val seen=mutableSetOf<Int>()
        val cells=bytes.mapIndexed{i,raw->
            val x=raw.toInt() and 255
            val id=x/4
            if(i==hall(n)){require(x==253); Lot(63)}
            else if(x==0)Lot()
            else if(version == 2 && x % 4 == 0) {
                val variant = x / 4 - 1
                val prize = 64 + variant / 3
                require(prize in collectibleIds && seen.add(prize))
                Lot(prize, variant % 3 + 1)
            }
            else {
                require(id in 1..LAST_TOWN_PLAN && x%4!=0 && (!isTownLandmark(id) || seen.add(id)))
                Lot(id,x%4)
            }
        }
        return Town(n,cells,0)
    }
    fun save(t:Town) = listOf(encode(t),t.funds,t.at,t.elapsed,t.accrual,t.album.sorted().joinToString(",",prefix="ids:"),t.cells.joinToString(","){it.paid.toString()},t.projects,t.pendingRefund).joinToString("|")
    fun load(s:String):Town {
        val p=s.split('|')
        require(p.size == 7 || p.size == 9)
        val t=decode(p[0])
        val album = if (p[5].startsWith("ids:")) {
            p[5].drop(4).split(',').filter { it.isNotEmpty() }.map { it.toInt().also { id -> require(isPlan(id)) } }.toSet()
        } else {
            val bits = p[5].toLong()
            (1..LAST_TOWN_PLAN).filter { bits and (1L shl it) != 0L }.toSet()
        }
        val paid=p[6].split(',').map{it.toInt()}
        require(paid.size==t.cells.size && p[1].toInt() in 0..999999 && p[3].toLong() in 0L..ACCRUAL_LIMIT)
        return t.copy(funds=p[1].toInt(),at=p[2].toLong(),elapsed=p[3].toLong(),accrual=p[4].toLong(),
            album=album,projects=p.getOrNull(7)?.toInt()?.also { require(it in 0..7) } ?: 0,
            pendingRefund=p.getOrNull(8)?.toLong()?.also { require(it >= 0L) } ?: 0L,cells=t.cells.mapIndexed{i,a->require(paid[i] in 0..a.total);a.copy(paid=paid[i])})
    }
}
