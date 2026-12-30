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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private fun marker(c:Context)=AtomicFile(File(c.noBackupFilesDir,"drive.link"))
    private fun journal(c:Context)=AtomicFile(File(c.noBackupFilesDir,"drive.restore"))
    private fun link(c:Context)=runCatching { marker(c).readFully().decodeToString() }.getOrNull()
    fun linked(c:Context)=marker(c).baseFile.exists()
    fun lastSaved(c: Context): Long = marker(c).baseFile.lastModified()
    private val _status = MutableStateFlow(CloudSync.IDLE)
    val status = _status.asStateFlow()
    @Synchronized fun unlink(c:Context){ marker(c).delete(); _status.value=CloudSync.IDLE }

    private fun AtomicFile.writeText(value: String) {
        val out = startWrite()
        try { out.write(value.toByteArray()); finishWrite(out) }
        catch(e:Exception){ failWrite(out); throw e }
    }

    private fun rememberCopy(c:Context,id:String,raw:String){
        marker(c).writeText(id+" "+hash(raw))
        _status.value = CloudSync.SAVED
    }

    // Recovery shares only the local journal transaction, never the network monitor.
    private val journalLock = Any()
    fun recover(c: Context) = synchronized(journalLock) {
        if (!journal(c).baseFile.exists()) return@synchronized
        _status.value = CloudSync.ERROR
        runCatching { rollback(c) }
    }

    private fun rollback(c: Context) {
        val record = JSONObject(journal(c).readFully().decodeToString())
        applySnapshot(c, record.getString("local"), validateTown = false)
        if (record.isNull("link")) marker(c).delete() else marker(c).writeText(record.getString("link"))
        journal(c).delete()
    }

    private fun hash(s:String)=android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(s.toByteArray()),2)
    private fun snapshot(c:Context):String{
        val root=JSONObject().put("format",2).put("app",c.packageName)
        for(name in files){
            val data=JSONObject()
            for((k,v) in c.getSharedPreferences(name,0).all.toSortedMap()){
                if(name==files.first() && !isCloudSetting(k, 2))continue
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
    private fun applySnapshot(c:Context,raw:String,validateTown:Boolean=true){
        val root=JSONObject(raw)
        val format = root.getInt("format")
        require(format in 1..2 && root.getString("app")==c.packageName)
        val editors=files.map{ name->
            val data=root.getJSONObject(name)
            val editor=c.getSharedPreferences(name,0).edit()
            if(name==files.first()) c.getSharedPreferences(name,0).all.keys.filter { isCloudSetting(it, format) }.forEach { editor.remove(it) }
            else editor.clear()
            for(k in data.keys()){
                require(name!=files.first() || isCloudSetting(k, format))
                val value=data.getString(k)
                val v=value.drop(1)
                if(k=="town_v1"){ require(value.first()=='s'); if (validateTown) TownCode.load(v) }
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
    @Synchronized fun availableCopies(token:String)=copies(token).take(3)
    data class BackupSummary(val size: Int?, val stars: Int?)
    private fun describe(raw: String): BackupSummary {
        val data = JSONObject(raw).getJSONObject(files.first())
        val size = data.optString("town_v1").takeIf { it.startsWith("s") }?.drop(1)?.let {
            runCatching { TownCode.load(it).n }.getOrNull()
        }
        return BackupSummary(size, data.optString("chillbox_stars").drop(1).toIntOrNull())
    }
    fun describeLocal(c: Context) = describe(snapshot(c))
    fun describeCopy(token: String, copy: Copy) = describe(call(token,"drive/v3/files/"+copy.id+"?alt=media"))
    @Synchronized fun restore(c:Context,token:String,copy:Copy){
        val raw=call(token,"drive/v3/files/"+copy.id+"?alt=media")
        synchronized(journalLock) {
            installCopy(c, copy, raw)
        }
    }
    private fun installCopy(c: Context, copy: Copy, raw: String) {
        check(!journal(c).baseFile.exists())
        val old=snapshot(c)
        journal(c).writeText(JSONObject().put("local",old).put("link",link(c) ?: JSONObject.NULL).toString())
        try {
            applySnapshot(c,raw)
            rememberCopy(c,copy.id,snapshot(c))
            journal(c).delete()
        } catch(e:Exception){
            _status.value = CloudSync.ERROR
            runCatching { rollback(c) }
            throw e
        }
    }
    @Synchronized fun upload(c:Context,token:String,expected:String?,silent:Boolean=false){
        check(!journal(c).baseFile.exists())
        val raw=snapshot(c)
        val saved=link(c)
        if(silent && (saved==null || saved.substringAfter(' ')==hash(raw)))return
        val prev=copies(token)
        val last=prev.firstOrNull()?.id
        if(silent) {
            if(!mayAutoSave(saved,last,hash(raw))) {
                _status.value = CloudSync.CONFLICT
                return
            }
        }else if (last!=expected) {
            _status.value = CloudSync.CONFLICT
            error("Cloud copy changed")
        }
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
        if(!linked(c) || journal(c).baseFile.exists())return
        scope.launch {
            if (link(c)?.substringAfter(' ') == hash(snapshot(c))) return@launch
            _status.value = CloudSync.SYNCING
            runCatching {
                Identity.getAuthorizationClient(c).authorize(request).addOnSuccessListener { result ->
                    val token = result.accessToken
                    if (token == null) _status.value = CloudSync.ERROR
                    else scope.launch { runCatching { upload(c,token,null,true) }.onFailure { _status.value=CloudSync.ERROR } }
                }.addOnFailureListener { _status.value = CloudSync.ERROR }
            }.onFailure { _status.value = CloudSync.ERROR }
        }
    }
}

internal enum class CloudSync { IDLE, SYNCING, SAVED, CONFLICT, ERROR }

private val cloudV1Keys = setOf("town_v1","town_name","player_name","google_registered","chillbox_stars",
    "daily_bonus_last_day","daily_bonus_streak","premium_welcome_stars_claimed")

internal fun isCloudSetting(key: String, format: Int): Boolean = key in cloudV1Keys ||
    (format >= 2 && (key == "last_solo_game" || key == "last_solo_mode" ||
        key.startsWith("earned_reward_") || key.startsWith("score_milestone_") || key.startsWith("play_v1_")))

@Composable internal fun CloudStatusLabel() {
    val ctx = LocalContext.current
    val status by DriveSave.status.collectAsState()
    when (status) {
        CloudSync.SYNCING -> Label(tr("Сохраняю копию…", "Saving backup…"))
        CloudSync.CONFLICT -> Label(tr("На Диске есть другая версия. Эта партия сохранена на телефоне.",
            "Drive has a different version. This progress is saved on this phone."), true)
        CloudSync.ERROR -> Label(tr("Не удалось обновить копию. Проверь подключение в облаке.",
            "Backup could not be updated. Check your cloud connection."), true)
        else -> Unit
    }
    val last = DriveSave.lastSaved(ctx)
    if (last > 0) Label(tr("Последняя синхронизация ", "Last synced ") +
        java.text.DateFormat.getDateTimeInstance().format(java.util.Date(last)))
}

@Composable internal fun CloudDialog(hub:HubSettingsViewModel,canRestore:Boolean=true,close:()->Unit){
    val ctx=LocalContext.current
    val activity=generateSequence(ctx){(it as? android.content.ContextWrapper)?.baseContext}.filterIsInstance<Activity>().first()
    val client=remember(activity){Identity.getAuthorizationClient(activity)}
    val settings by hub.settings.collectAsState()
    val scope=rememberCoroutineScope()
    var token by remember{mutableStateOf("")}
    var copies by remember{mutableStateOf(emptyList<DriveSave.Copy>())}
    var copy by remember{mutableStateOf<DriveSave.Copy?>(null)}
    var compared by remember { mutableStateOf<Pair<DriveSave.BackupSummary, DriveSave.BackupSummary>?>(null) }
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
        var found = emptyList<DriveSave.Copy>()
        runJob({ found=DriveSave.availableCopies(key) },{
            token=key
            copies=found
            copy=found.firstOrNull()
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
        CloudStatusLabel()
        when{
            busy->Label(tr("Проверяю данные…","Working…"))
            done->Label(tr("Готово! Копия сохранена.","Done! Backup saved."))
            confirm!=""->{
                val restore=confirm=="restore"
                Label(if(restore)tr("Заменить прогресс на телефоне облачной копией? Игра перезапустится.","Replace local progress with this backup? The app will restart.")
                    else tr("Сделать прогресс с этого телефона основной копией?","Make this phone’s progress the main backup?"))
                if (restore) compared?.let { (local, remote) ->
                    fun info(data: DriveSave.BackupSummary): String = (data.size?.let { "$it×$it" } ?: "—") + " · " + (data.stars ?: "—") + " ⭐"
                    Label(tr("На телефоне ", "On phone ") + info(local))
                    Label(tr("В копии ", "In backup ") + info(remote))
                }
                Action(tr("Подтвердить","Confirm"),true){
                    runJob({
                        if(restore)DriveSave.restore(ctx,token,requireNotNull(copy))
                        else DriveSave.upload(ctx,token,copies.firstOrNull()?.id)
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
                    for (candidate in copies) {
                        Action(candidate.time.take(16).replace('T', ' ') + " UTC", candidate.id == remote.id) { copy = candidate }
                    }
                    if (canRestore) Action(tr("Восстановить на телефоне","Restore on phone"),true){
                        var details: Pair<DriveSave.BackupSummary, DriveSave.BackupSummary>? = null
                        runJob({ details = DriveSave.describeLocal(ctx) to DriveSave.describeCopy(token, remote) }, {
                            compared = details
                            confirm = "restore"
                        })
                    } else Label(tr("Для восстановления вернись в главное меню.", "Return to the hub to restore a backup."))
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
