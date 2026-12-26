package com.chill.box.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.AtomicFile
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.chill.box.city.*
import com.google.android.gms.auth.api.identity.*
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

// A local save may advance only its own cloud revision.
internal fun mayAutoSave(link:String?,remote:String?,digest:String):Boolean =
    !link.isNullOrBlank() && !remote.isNullOrBlank() &&
    link.substringBefore(' ')==remote && link.substringAfter(' ')!=digest

internal object DriveSave {
    val request:AuthorizationRequest get() = AuthorizationRequest.builder().setRequestedScopes(
        listOf(Scope("https://www.googleapis.com/auth/drive.appdata"))).build()
    private val files=listOf("chillbox_settings","chill_hex_prefs_v3","chillbox_blockblast","chillbox_watersort",
        "chillbox_tetris","chillbox_arrows","chillbox_2048","chillbox_match3","chillbox_lines98")
    private val keys=setOf("town_v1","town_name","player_name","google_registered","chillbox_stars","daily_bonus_last_day","daily_bonus_streak","premium_welcome_stars_claimed")
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private fun marker(c:Context)=AtomicFile(File(c.noBackupFilesDir,"drive.link"))
    private fun link(c:Context)=runCatching { marker(c).readFully().decodeToString() }.getOrNull()
    fun linked(c:Context)=marker(c).baseFile.exists()
    @Synchronized fun unlink(c:Context){ marker(c).delete() }
    private fun rememberCopy(c:Context,id:String,raw:String){
        val m=marker(c)
        val out=m.startWrite()
        try { out.write((id+" "+hash(raw)).toByteArray()); m.finishWrite(out) }
        catch(e:Exception){ m.failWrite(out); throw e }
    }
    private fun hash(s:String)=android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(s.toByteArray()),2)
    private fun snapshot(c:Context):String{
        val root=JSONObject().put("format",1).put("app",c.packageName)
        for(name in files){
            val data=JSONObject()
            for((k,v) in c.getSharedPreferences(name,0).all.toSortedMap()){
                if(name==files.first() && k !in keys)continue
                data.put(k,when(v){
                    is Int->"i"+v
                    is Long->"l"+v
                    is Float->"f"+v
                    is Boolean->"b"+v
                    is String->"s"+v
                    else->error("unsupported")
                })
            }
            root.put(name,data)
        }
        return root.toString()
    }
    private fun applySnapshot(c:Context,raw:String){
        val root=JSONObject(raw)
        require(root.getInt("format")==1 && root.getString("app")==c.packageName)
        val editors=files.map{ name->
            val data=root.getJSONObject(name)
            val editor=c.getSharedPreferences(name,0).edit()
            if(name==files.first()) keys.forEach{editor.remove(it)} else editor.clear()
            for(k in data.keys()){
                require(name!=files.first() || k in keys)
                val value=data.getString(k)
                val v=value.drop(1)
                if(k=="town_v1"){ require(value.first()=='s'); TownCode.load(v) }
                if(k=="chillbox_stars")require(value.first()=='i' && v.toInt() in 0..999999)
                when(value.first()){
                    'i'->editor.putInt(k,v.toInt())
                    'l'->editor.putLong(k,v.toLong())
                    'f'->editor.putFloat(k,v.toFloat())
                    'b'->editor.putBoolean(k,v.toBooleanStrict())
                    's'->editor.putString(k,v)
                    else->error("format")
                }
            }
            editor
        }
        editors.forEach{check(it.commit())}
    }
    private fun call(token:String,path:String,body:String?=null,delete:Boolean=false):String{
        val conn=URL("https://www.googleapis.com/"+path).openConnection() as HttpsURLConnection
        try{
            conn.instanceFollowRedirects=false
            conn.connectTimeout=10000
            conn.readTimeout=15000
            conn.setRequestProperty("Authorization","Bearer "+token)
            if(body!=null){
                conn.requestMethod="POST"
                conn.doOutput=true
                conn.setRequestProperty("Content-Type","multipart/related; boundary=chillbox_boundary")
                conn.outputStream.use { it.write(body.toByteArray()) }
            }else if(delete){
                conn.requestMethod="DELETE"
            }
            check(conn.responseCode in 200..299)
            return conn.inputStream.bufferedReader().use{it.readText().also { s->require(s.length<4_000_000) }}
        }finally{ conn.disconnect() }
    }
    data class Copy(val id:String,val time:String)
    private val listPath="drive/v3/files?spaces=appDataFolder&q=trashed%3Dfalse%20and%20name%3D%27chillbox-v1.json%27&orderBy=createdTime%20desc&pageSize=20&fields=files(id,createdTime)"
    private fun copies(token:String):List<Copy>{
        val arr=JSONObject(call(token,listPath)).getJSONArray("files")
        return List(arr.length()){ i->
            val obj=arr.getJSONObject(i)
            Copy(obj.getString("id"),obj.getString("createdTime"))
        }
    }
    @Synchronized fun latest(token:String)=copies(token).firstOrNull()
    @Synchronized fun restore(c:Context,token:String,copy:Copy){
        val raw=call(token,"drive/v3/files/"+copy.id+"?alt=media")
        val old=snapshot(c)
        try { applySnapshot(c,raw);rememberCopy(c,copy.id,raw) }
        catch(e:Exception){applySnapshot(c,old);throw e}
    }
    @Synchronized fun upload(c:Context,token:String,expected:String?,silent:Boolean=false){
        val raw=snapshot(c)
        val saved=link(c)
        if(silent && (saved==null || saved.substringAfter(' ')==hash(raw)))return
        val prev=copies(token)
        val last=prev.firstOrNull()?.id
        if(silent) {
            if(!mayAutoSave(saved,last,hash(raw)))return
        }else check(last==expected)
        val body="--chillbox_boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"+
            """{"name":"chillbox-v1.json","parents":["appDataFolder"]}"""+
            "\r\n--chillbox_boundary\r\nContent-Type: application/json\r\n\r\n"+raw+"\r\n--chillbox_boundary--\r\n"
        val id=JSONObject(call(token,"upload/drive/v3/files?uploadType=multipart&fields=id",body)).getString("id")
        rememberCopy(c,id,raw)
        prev.drop(2).forEach { copy->runCatching { call(token,"drive/v3/files/"+copy.id,delete=true) } }
    }
    private var delayed:Job?=null
    fun townChanged(c:Context){
        if(!linked(c))return
        delayed?.cancel()
        delayed=scope.launch { delay(20_000); auto(c) }
    }
    fun auto(c:Context){
        if(!linked(c))return
        scope.launch { runCatching {
            if(link(c)?.substringAfter(' ')==hash(snapshot(c)))return@launch
            Identity.getAuthorizationClient(c).authorize(request).addOnSuccessListener{ result->
                result.accessToken?.let{ token-> scope.launch { runCatching { upload(c,token,null,true) } } }
            }
        } }
    }
}

@Composable internal fun CloudDialog(hub:HubSettingsViewModel,close:()->Unit){
    val ctx=LocalContext.current
    val activity=generateSequence(ctx){(it as? android.content.ContextWrapper)?.baseContext}.filterIsInstance<Activity>().first()
    val client=remember(activity){Identity.getAuthorizationClient(activity)}
    val settings by hub.settings.collectAsState()
    val scope=rememberCoroutineScope()
    var token by remember{mutableStateOf("")}
    var copy by remember{mutableStateOf<DriveSave.Copy?>(null)}
    var busy by remember{mutableStateOf(false)}
    var failure by remember{mutableStateOf(false)}
    var done by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf("")}
    var pickingName by remember{mutableStateOf(false)}
    fun fail(){ busy=false;failure=true;token="";confirm="" }
    fun runJob(job:()->Unit,success:()->Unit){
        busy=true
        scope.launch {
            try { withContext(Dispatchers.IO){job()};busy=false;success() }
            catch(e:Exception){ fail() }
        }
    }
    fun inspect(result:AuthorizationResult){
        val key=result.accessToken ?: return fail()
        hub.markGoogleRegistered()
        var latest:DriveSave.Copy?=null
        runJob({ latest=DriveSave.latest(key) },{
            token=key
            copy=latest
            // First time after Google registration: immediately open Player Name selection!
            if(hub.settings.value.playerName.isBlank()){
                pickingName=true
            }
        })
    }
    val auth=rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()){
        if(it.resultCode==Activity.RESULT_OK)runCatching{inspect(client.getAuthorizationResultFromIntent(it.data))}.onFailure{fail()}
        else busy=false
    }

    if(pickingName && settings.isGoogleRegistered){
        PlayerNameDialog(
            initialName=settings.playerName,
            requireSelection=settings.playerName.isBlank(),
            onSave={ chosen ->
                val err=hub.saveRegisteredPlayerName(chosen)
                if(err==ProfanityFilter.NameValidationError.NONE){
                    pickingName=false
                }
                err
            },
            onDismiss={
                if(settings.playerName.isNotBlank()){
                    pickingName=false
                }
            }
        )
        return
    }

    Sheet({if(!busy)close()}){
        Label(tr("Аккаунт и Облако Google","Google Account & Backup"),true)
        when{
            busy->Label(tr("Проверяю данные…","Working…"))
            done->Label(tr("Готово! Копия сохранена.","Done! Backup saved."))
            confirm!=""->{
                val restore=confirm=="restore"
                Label(if(restore)tr("Заменить прогресс на телефоне облачной копией? Игра перезапустится.","Replace local progress with this backup? The app will restart.")
                    else tr("Сделать прогресс с этого телефона основной копией?","Make this phone’s progress the main backup?"))
                Action(tr("Подтвердить","Confirm"),true){
                    runJob({
                        if(restore)DriveSave.restore(ctx,token,requireNotNull(copy))
                        else DriveSave.upload(ctx,token,copy?.id)
                    },{
                        if(restore){
                            close()
                            activity.startActivity(Intent.makeRestartActivityTask(activity.componentName))
                        }else done=true
                    })
                }
                Action(tr("Назад","Back")){confirm=""}
            }
            token!=""->{
                val remote=copy
                if(settings.playerName.isNotBlank()){
                    Label(tr("Имя игрока: ","Player name: ")+settings.playerName,true)
                }
                if(remote!=null){
                    Label(tr("Найдена копия от ","Backup found • ")+remote.time.take(16).replace('T',' ')+" UTC")
                    Action(tr("Восстановить на телефоне","Restore on phone"),true){confirm="restore"}
                }else Label(tr("В этом аккаунте копий пока нет.","No backups in this account yet."))
                Action(tr("Сохранить с телефона","Back up this phone"),remote==null){confirm="upload"}
                Action(tr("👤 Изменить имя игрока","👤 Change player name")){pickingName=true}
            }
            else->{
                if(settings.isGoogleRegistered && settings.playerName.isNotBlank()){
                    Label(tr("Имя игрока: ","Player name: ")+settings.playerName,true)
                }
                Label(tr("Подключи Google-аккаунт, чтобы выбрать имя игрока и сохранять город, звёзды и прогресс восьми игр в закрытой папке Google Диска.","Link your Google account to choose your player name and back up your town, stars, and eight puzzles to private Google Drive storage."))
                if(failure)Label(tr("Не удалось подключиться. Проверь интернет, доступ к Диску и настройки Google Play.","Could not connect. Check your connection, Drive permission and Google Play setup."))
                Action(tr("Продолжить с Google","Continue with Google"),true){
                    busy=true;failure=false
                    runCatching { client.authorize(DriveSave.request).addOnSuccessListener { r->
                        runCatching{
                            if(r.hasResolution())auth.launch(IntentSenderRequest.Builder(requireNotNull(r.pendingIntent)).build())
                            else inspect(r)
                        }.onFailure{ fail() }
                    }.addOnFailureListener{fail()} }.onFailure{fail()}
                }
                if(settings.isGoogleRegistered){
                    Action(
                        if(settings.playerName.isBlank()) tr("👤 Выбрать имя игрока","👤 Choose player name")
                        else tr("👤 Изменить имя игрока","👤 Change player name")
                    ){ pickingName=true }
                }
                if(DriveSave.linked(ctx))Action(tr("Отключить автосохранение","Turn off automatic backup")){
                    runJob({DriveSave.unlink(ctx)},close)
                }
            }
        }
        if(!busy)Action(tr("Закрыть","Close"),click=close)
    }
}
