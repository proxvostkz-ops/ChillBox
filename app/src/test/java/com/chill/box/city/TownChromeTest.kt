package com.chill.box.city

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.chill.box.core.*
import org.junit.Assert.*
import org.junit.Test

class TownChromeTest {
    @Test fun readableTownControlsAcrossThemesAndStyles(){
        var count=0
        for(theme in GameTheme.entries)for(style in VisualStyle.entries){
            val p=appPaletteFor(theme,style)
            assertEquals(theme,p.theme)
            assertEquals(style,p.visualStyle)
            assertTrue(p.frameBorderDp(1.5.dp).value>0f)
            fun checkPair(name:String,fg:Color,bg:Color){
                val a=fg.luminance()
                val b=bg.luminance()
                val ratio=(maxOf(a,b)+.05f)/(minOf(a,b)+.05f)
                assertTrue("$theme / $style / $name contrast $ratio",ratio>=4.5f)
            }
            checkPair("catalogue",p.textPrimary,p.surfaceTop)
            checkPair("dialog",p.textPrimary,p.surface)
            checkPair("entry",p.textPrimary,p.recessedFill)
            checkPair("table",p.textPrimary,p.surfaceAlt)
            checkPair("choice",p.textPrimary,p.accentSageSoft)
            checkPair("action",p.townAccentInk(),p.accentSage)
            if(!p.isHighContrast){
                checkPair("action lip",p.townAccentInk(),darkenForLip(p.accentSage,.08f))
                checkPair("action cap",p.townAccentInk(),brightenForCap(p.accentSage,.16f))
                checkPair("choice cap",p.textPrimary,brightenForCap(p.accentSageSoft,if(p.isDarkSurface).08f else .25f))
            }
            checkPair("descriptions",p.textSecondary,p.surface)
            count++
        }
        assertEquals(12,count)
    }

    @Test fun localizedActionsUseChillBoxIcons(){
        val labels=listOf("← Игры","← Games","🏠 Ратуша","🏠 City Hall","🔢 Показатели","🔢 Statistics",
            "⬆️ Расширить","⬆️ Expand","▣ Первый квартал","▣ First block","↪️ Перенести","↪️ Move",
            "🔨 Снести","🔨 Demolish","🏆 Альбом","🏆 Album","🎁 Забрать","🎁 Collect","🎯 Обзор","🎯 Recenter")
        labels.chunked(2).forEach{pair->
            val ru=splitIconAndLabel(pair[0])
            val en=splitIconAndLabel(pair[1])
            assertNotNull(ru.first)
            assertEquals(ru.first,en.first)
            assertTrue(ru.second.isNotBlank() && en.second.isNotBlank())
        }
    }
}
