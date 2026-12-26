package com.chill.box.city

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.chill.box.core.*

// Two light palettes use white on green. Keep their fill and use a dark
// shade of the theme's own ink on both ends of the button gradient.
internal fun AppPalette.townAccentInk() =
    if(onAccent.luminance()>accentSage.luminance()) darkenForLip(textPrimary,.15f) else onAccent

@Composable internal fun Label(s:String,bold:Boolean=false){
    val p=LocalAppPalette.current
    Text(s,style=if(bold)MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
        color=if(bold)p.textPrimary else p.textSecondary,
        fontWeight=if(bold)FontWeight.ExtraBold else FontWeight.Medium,
        fontSize=if(bold && !p.isRetro)17.sp else if(bold)15.sp else 14.sp,
        lineHeight=if(bold)22.sp else 20.sp)
}

@Composable internal fun Strip(content:@Composable RowScope.()->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=2.dp,vertical=4.dp),
        horizontalArrangement=Arrangement.spacedBy(7.dp),
        verticalAlignment=Alignment.CenterVertically,content=content)
}

// The dock scrolls and can use the same single-line controls as the puzzles.
@Composable internal fun DockAction(label:String,primary:Boolean=false,enabled:Boolean=true,click:()->Unit){
    val mod=Modifier.heightIn(min=44.dp)
    if(primary && enabled){
        val p=LocalAppPalette.current
        val adjusted=remember(p){
            val ink=p.townAccentInk()
            if(ink==p.onAccent)p else p.copy(onAccent=ink)
        }
        CompositionLocalProvider(LocalAppPalette provides adjusted){
            TactilePrimaryButton(text=label,onClick=click,modifier=mod)
        }
    }
    else TactileSecondaryButton(text=label,onClick=click,modifier=mod,enabled=enabled,compact=true)
}

// Long actions, including localized prices and requirements, wrap inside dialogs.
@Composable internal fun Action(label:String,primary:Boolean=false,enabled:Boolean=true,click:()->Unit){
    val p=LocalAppPalette.current
    val accent=primary && enabled
    val (icon,text)=remember(label){splitIconAndLabel(label)}
    val fg=if(accent)p.townAccentInk() else p.textPrimary
    Volumetric3DSurface(
        modifier=Modifier.fillMaxWidth().heightIn(min=44.dp).semantics{role=Role.Button},
        faceTop=when{!accent->p.surfaceTop;p.isHighContrast->p.accentSage;else->brightenForCap(p.accentSage,.16f)},
        faceBottom=when{!accent->p.surface;p.isHighContrast->p.accentSage;else->darkenForLip(p.accentSage,.08f)},
        lipColor=if(accent)p.accentSageLip else p.surfaceLip,
        borderColor=if(accent && !p.isHighContrast && !p.isRetro)p.comicInk else p.border,
        cornerDp=18.dp,depthDp=if(accent)5.5.dp else 5.dp,
        enabled=enabled,isAccentFace=accent,onClick=click,
        contentPadding=PaddingValues(horizontal=14.dp,vertical=9.dp)
    ){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            if(icon!=null)ChillVectorIcon(icon,size=17.dp,tint=fg,accent=fg)
            Text(text,style=MaterialTheme.typography.labelLarge,
                fontSize=if(primary)15.sp else 14.sp,lineHeight=19.sp,textAlign=TextAlign.Center,
                color=if(enabled)fg else p.textSecondary,
                fontWeight=if(primary)FontWeight.ExtraBold else FontWeight.Bold)
        }
    }
}

@Composable internal fun TownChoice(text:String,active:Boolean,click:()->Unit){
    val p=LocalAppPalette.current
    Volumetric3DSurface(
        modifier=Modifier.heightIn(min=42.dp).semantics{selected=active;role=Role.Tab},
        faceTop=if(!active)p.surfaceTop else if(p.isHighContrast)p.accentSageSoft else brightenForCap(p.accentSageSoft,if(p.isDarkSurface).08f else .25f),
        faceBottom=if(active)p.accentSageSoft else p.surface,
        lipColor=if(active)p.accentSageLip else p.surfaceLip,
        borderColor=if(active)p.accentSage else p.border,
        cornerDp=14.dp,depthDp=4.5.dp,isAccentFace=active,
        contentPadding=PaddingValues(horizontal=11.dp,vertical=8.dp),onClick=click
    ){
        Text(text,color=p.textPrimary,style=MaterialTheme.typography.labelLarge,
            fontWeight=if(active)FontWeight.Black else FontWeight.Bold,
            fontSize=if(p.isRetro)12.sp else 13.sp)
    }
}

@Composable internal fun TownPanel(modifier:Modifier=Modifier,click:(()->Unit)?=null,
    content:@Composable BoxScope.()->Unit){
    val p=LocalAppPalette.current
    Volumetric3DSurface(modifier=modifier,faceTop=p.surfaceTop,faceBottom=p.surface,
        lipColor=p.surfaceLip,borderColor=p.border,cornerDp=17.dp,depthDp=4.5.dp,
        showSpecular=false,onClick=click,contentPadding=PaddingValues(horizontal=10.dp,vertical=7.dp),
        content=content)
}

@Composable internal fun TownDialog(close:()->Unit,wide:Boolean=false,
    content:@Composable ColumnScope.()->Unit){
    val p=LocalAppPalette.current
    val maxW=rememberDialogMaxWidth(widePrefer=wide)
    val shape=p.shape(28.dp)
    val backdropInteraction=remember{MutableInteractionSource()}
    val cardInteraction=remember{MutableInteractionSource()}
    BackHandler(onBack=close)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha=if(p.isDarkSurface)0.68f else 0.48f))
            .clickable(interactionSource=backdropInteraction,indication=null,onClick=close)
            .safeDrawingPadding()
            .padding(horizontal=12.dp,vertical=10.dp),
        contentAlignment=Alignment.Center
    ){
        Column(
            Modifier
                .widthIn(max=maxW)
                .fillMaxWidth()
                .clip(shape)
                .background(p.surface)
                .border(p.frameBorderDp(2.2.dp),p.border,shape)
                .clickable(interactionSource=cardInteraction,indication=null,onClick={})
                .padding(14.dp),
            verticalArrangement=Arrangement.spacedBy(8.dp),
            content=content
        )
    }
}

@Composable internal fun TownHeading(title:String,icon:ChillIconType,modifier:Modifier=Modifier){
    val p=LocalAppPalette.current
    Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
        Box(Modifier.background(p.accentSageSoft,p.shape(12.dp)).padding(8.dp)){
            ChillVectorIcon(icon,size=20.dp,tint=p.textPrimary)
        }
        Text(title,style=MaterialTheme.typography.titleLarge,color=p.textPrimary,
            fontSize=if(p.isRetro)16.sp else 19.sp,lineHeight=23.sp,fontWeight=FontWeight.Black,
            maxLines=2,overflow=TextOverflow.Ellipsis,
            modifier=Modifier.semantics{heading()})
    }
}

@Composable internal fun Sheet(
    title:String,
    close:()->Unit,
    icon:ChillIconType=ChillIconType.INFO,
    wide:Boolean=false,
    footer:(@Composable ColumnScope.()->Unit)?=null,
    content:@Composable ColumnScope.()->Unit
){
    val p=LocalAppPalette.current
    val scroll=rememberScrollState()
    TownDialog(close,wide=wide){
        TownHeading(title,icon,Modifier.fillMaxWidth())
        HorizontalDivider(color=p.border.copy(alpha=0.32f),thickness=1.dp)
        Box(Modifier.fillMaxWidth().weight(1f,fill=false).clipToBounds()){
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(top=2.dp,bottom=6.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp),
                content=content
            )
            if(scroll.canScrollForward){
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent,p.surface)))
                )
            }
        }
        HorizontalDivider(color=p.border.copy(alpha=0.32f),thickness=1.dp)
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement=Arrangement.spacedBy(8.dp)
        ){
            footer?.invoke(this)
            TactileSecondaryButton(text=tr("Закрыть","Close"),fillWidth=true,onClick=close)
        }
    }
}

@Composable internal fun Entry(value:String,hint:String,edit:(String)->Unit){
    val p=LocalAppPalette.current
    OutlinedTextField(value,edit,singleLine=true,placeholder={Text(hint,color=p.textPrimary)},
        shape=p.shape(16.dp),textStyle=MaterialTheme.typography.bodyLarge,
        colors=OutlinedTextFieldDefaults.colors(
            focusedContainerColor=p.recessedFill,unfocusedContainerColor=p.recessedFill,
            focusedBorderColor=p.accentSage,unfocusedBorderColor=p.border,
            focusedTextColor=p.textPrimary,unfocusedTextColor=p.textPrimary,cursorColor=p.accentSage
        ),modifier=Modifier.fillMaxWidth())
}
