package com.lauraapps.mp4downloader

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.DownloadManager
import android.content.*
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.view.WindowInsets
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var link: EditText
    private lateinit var list: LinearLayout
    private lateinit var manager: DownloadManager
    private lateinit var wifi: CheckBox
    private lateinit var suggestion: LinearLayout
    private lateinit var suggestionText: TextView
    private var suggested: String? = null
    private var dismissed: String? = null
    private var inspectedThisFocus = false
    private var resumed = false
    override fun onResume(){super.onResume();resumed=true;inspectedThisFocus=false;inspectWhenFocused()}
    override fun onPause(){resumed=false;super.onPause()}
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) inspectWhenFocused()
    }
    private fun inspectWhenFocused(){
        if(!resumed || !hasWindowFocus() || !::suggestion.isInitialized || inspectedThisFocus || !prefs.getBoolean("smart_clip",false))return
        inspectedThisFocus=true
        if(link.text.isNotBlank())return
        val candidate=clipboardCandidate()
        suggested=candidate
        suggestion.visibility=if(candidate!=null && candidate!=dismissed) View.VISIBLE else View.GONE
        suggestionText.text=candidate?.let{Uri.parse(it).host}.orEmpty()
    }
    private fun clipboardCandidate():String?=runCatching{
        val clip=(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        if(clip==null) null else (0 until minOf(clip.itemCount,10)).firstNotNullOfOrNull { index ->
            val item=clip.getItemAt(index)
            LinkRules.extract(item.text?.toString() ?: item.uri?.toString().orEmpty())
        }
    }.getOrNull()
    private fun useCandidate(value:String){
        link.setText(value);link.setSelection(link.text.length);dismissed=value;suggested=null;suggestion.visibility=View.GONE
    }
    private fun pasteSmart(){
        val candidate=clipboardCandidate()
        if(candidate==null) toast(t("No compatible MP4 link in clipboard","No hay un enlace MP4 compatible en el portapapeles","Nenhum link MP4 compatível na área de transferência"))
        else useCandidate(candidate)
    }
    private lateinit var search: EditText
    private var filter = 0
    private val samples = mutableMapOf<Long, Pair<Long,Long>>()
    private val speeds = mutableMapOf<Long,Long>()
    private val prefs get() = getSharedPreferences("options",MODE_PRIVATE)
    private var currentPlayer: Dialog? = null
    private val openVideo = 71
    private var exportId: Long? = null
    private val exportVideo = 72
    private val handler = Handler(Looper.getMainLooper())
    private var lastSnapshot = ""
    private val ticker = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 1200) }
    }
    override fun onStart() { super.onStart(); lastSnapshot = ""; handler.post(ticker) }
    override fun onStop() { handler.removeCallbacks(ticker); currentPlayer?.dismiss(); super.onStop() }
    private val blue = Color.rgb(23,89,231)
    private val ids = mutableSetOf<Long>()
    private val lang get() = resources.configuration.locales[0].language
    private fun t(en:String, es:String, pt:String) = when(lang) {"es"->es;"pt"->pt;else->en}
    private fun dp(n:Int) = (n*resources.displayMetrics.density).toInt()
    private fun invalidateList(){lastSnapshot="";refresh()}
    private fun rounded(color:Int) = GradientDrawable().apply { setColor(color); cornerRadius=dp(14).toFloat() }
    private fun label(s:String, size:Float, color:Int=Color.rgb(24,40,67)) = TextView(this).apply { text=s;textSize=size;setTextColor(color);setPadding(0,dp(8),0,dp(8)) }
    private fun button(s:String, action:()->Unit) = Button(this).apply { text=s;isAllCaps=false;setTextColor(Color.WHITE);background=rounded(blue);setOnClickListener{action()}; minimumHeight=dp(52) }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        manager=getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        ids.addAll(getPreferences(0).getStringSet("ids",emptySet()).orEmpty().mapNotNull{it.toLongOrNull()})
        val scroll=ScrollView(this)
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(36),dp(20),dp(36));setBackgroundColor(Color.rgb(242,245,250)) }
        scroll.addView(root);setContentView(scroll)
        root.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(bars.left+dp(20),bars.top+dp(20),bars.right+dp(20),bars.bottom+dp(20))
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(dp(20),insets.systemWindowInsetTop+dp(20),dp(20),insets.systemWindowInsetBottom+dp(20))
            }
            insets
        }
        val hero=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=rounded(blue); setPadding(dp(18),dp(18),dp(18),dp(18)) }
        hero.addView(label("MP4  •  HD PLAYER",12f,Color.WHITE).apply{setTypeface(null,Typeface.BOLD)})
        hero.addView(label(t("Your videos, with you.","Tus videos, contigo.","Seus vídeos, com você."),26f,Color.WHITE).apply{setTypeface(null,Typeface.BOLD)})
        hero.addView(label(t("Download. Save. Play offline.","Descarga. Guarda. Reproduce sin internet.","Baixe. Salve. Reproduza offline."),14f,Color.WHITE))
        root.addView(hero)
        root.addView(Space(this).apply{minimumHeight=dp(16)})
        val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=rounded(Color.WHITE);setPadding(dp(16),dp(16),dp(16),dp(16))}
        root.addView(card)
        card.addView(label(t("Download video","Descargar video","Baixar vídeo"),20f))
        link=EditText(this).apply{hint="https://...";inputType=17;setSingleLine(true)}
        card.addView(link)
        link.setPadding(dp(12),dp(12),dp(12),dp(12))
        link.background=rounded(Color.rgb(238,243,251))
        card.addView(button(t("Paste link","Pegar enlace","Colar link")){pasteSmart()})
        suggestion=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL; background=rounded(Color.rgb(225,247,237));setPadding(dp(12),dp(8),dp(12),dp(8));visibility=View.GONE
        }
        suggestion.addView(label(t("Compatible link found","Enlace compatible detectado","Link compatível detectado"),15f).apply{setTypeface(null,Typeface.BOLD)})
        suggestionText=label("",13f);suggestion.addView(suggestionText)
        suggestion.addView(button(t("Use copied link","Usar enlace copiado","Usar link copiado")){suggested?.let{useCandidate(it)}})
        suggestion.addView(button(t("Dismiss","Omitir","Dispensar")){dismissed=suggested;suggested=null;suggestion.visibility=View.GONE})
        card.addView(suggestion)
        card.addView(CheckBox(this).apply{
            text=t("Suggest copied links when opening the app","Sugerir enlaces copiados al abrir la app","Sugerir links copiados ao abrir o app")
            isChecked=prefs.getBoolean("smart_clip",false)
            setOnCheckedChangeListener{_,checked->
                prefs.edit().putBoolean("smart_clip",checked).apply()
                if(checked){inspectedThisFocus=false;inspectWhenFocused()}
                else {suggested=null;suggestion.visibility=View.GONE}
            }
        })
        card.addView(label(t("Only save videos you own or have permission to download.","Guarda únicamente videos propios o autorizados.","Salve apenas vídeos próprios ou autorizados."),13f))
        wifi=CheckBox(this).apply{
            text=t("Wi-Fi only","Solo Wi-Fi","Somente Wi-Fi")
            isChecked=prefs.getBoolean("wifi",false)
            setOnCheckedChangeListener{_,checked->prefs.edit().putBoolean("wifi",checked).apply()}
        }
        card.addView(wifi)
        card.addView(button(t("Download MP4","Descargar MP4","Baixar MP4")){confirmDownload()})
        root.addView(Space(this).apply{minimumHeight=dp(12)})
        root.addView(button(t("Open local video","Abrir video del teléfono","Abrir vídeo local")){
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="video/*";addCategory(Intent.CATEGORY_OPENABLE)},openVideo)
        })
        root.addView(button(t("Help & privacy","Ayuda y privacidad","Ajuda e privacidade")){
            AlertDialog.Builder(this).setTitle(t("About downloads","Sobre las descargas","Sobre downloads"))
                .setMessage(t("Use a direct HTTPS video URL with permission. No account or upload is needed. Downloads stay in app storage and are removed when you uninstall; export important files first. YouTube and restricted streams are not supported.","Usa una URL HTTPS directa con autorización. No necesitas cuenta ni subir archivos. Las descargas quedan en la app y se borran al desinstalarla; exporta los archivos importantes. YouTube y emisiones restringidas no son compatibles.","Use uma URL HTTPS direta autorizada. Não é necessário criar conta nem enviar arquivos. Os downloads ficam no app e são removidos ao desinstalar; exporte arquivos importantes. YouTube e transmissões restritas não são compatíveis."))
                .setPositiveButton(android.R.string.ok,null).show()
        })
        root.addView(label(t("My downloads","Mis descargas","Meus downloads"),20f))
        root.addView(label(t("Live progress • Stored on this device","Progreso en vivo • Archivos en este dispositivo","Progresso ao vivo • Arquivos neste dispositivo"),12f))
        val tabs=Spinner(this)
        tabs.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf(t("All downloads","Todas las descargas","Todos os downloads"),t("Completed","Completadas","Concluídos"),t("Active","En curso","Em andamento"),t("Failed","Fallidas","Falhos")))
        root.addView(tabs)
        search=EditText(this).apply{hint=t("Search videos","Buscar videos","Pesquisar vídeos");setSingleLine(true)}
        root.addView(search)
        list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
        tabs.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?){}
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){filter=position;invalidateList()}
        }
        search.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){invalidateList()}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        if(intent.action==Intent.ACTION_SEND) acceptShared(intent)
        refresh()
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent);setIntent(intent)
        if(intent.action==Intent.ACTION_SEND)acceptShared(intent)
    }
    private fun acceptShared(intent:Intent){
        val candidate=LinkRules.extract(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
        if(candidate!=null)useCandidate(candidate)
        else toast(t("Shared link is not a supported MP4","El enlace compartido no es un MP4 compatible","O link compartilhado não é um MP4 compatível"))
    }
    private fun confirmDownload(){
        val uri=Uri.parse(link.text.toString().trim())
        if(!LinkRules.allowed(uri.toString())){
            toast(t("Use an authorized direct HTTPS MP4 link.","Usa un enlace HTTPS directo a un MP4 autorizado.","Use um link HTTPS direto para MP4 autorizado."));return
        }
        AlertDialog.Builder(this).setMessage(t("Do you have permission to save this video?","¿Tienes autorización para guardar este video?","Você tem autorização para salvar este vídeo?")).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok){_,_->enqueue(uri)}.show()
    }
    private fun enqueue(uri:Uri){
        try{
            val name=LinkRules.fileName(uri.toString(),System.currentTimeMillis())
            val req=DownloadManager.Request(uri).setTitle(name).setMimeType("video/mp4").setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED).setDestinationInExternalFilesDir(this,Environment.DIRECTORY_MOVIES,name)
            if(wifi.isChecked) req.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI)
            val duplicate = ids.any { id ->
                manager.query(DownloadManager.Query().setFilterById(id)).use { row ->
                    row.moveToFirst() && row.getString(row.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)) == uri.toString() && row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) != DownloadManager.STATUS_FAILED
                }
            }
            if (duplicate) { toast(t("Already in your downloads","Ya está en tus descargas","Já está nos seus downloads")); return }
            ids.add(manager.enqueue(req));persist();refresh()
            link.text.clear()
            toast(t("Download started","Descarga iniciada","Download iniciado"))
        }catch(e:Exception){toast(t("Could not start download","No se pudo iniciar la descarga","Não foi possível iniciar o download"))}
    }
    private fun persist(){getPreferences(0).edit().putStringSet("ids",ids.map{it.toString()}.toSet()).apply()}
    private fun refresh(){
        val snapshot = ids.joinToString("|") { id ->
            manager.query(DownloadManager.Query().setFilterById(id)).use { row ->
                if (!row.moveToFirst()) "$id:missing" else "$id:" + row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) + ":" + row.getLong(row.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            }
        }
        if(snapshot == lastSnapshot && list.childCount > 0) return
        lastSnapshot = snapshot
        list.removeAllViews()
        if(ids.isEmpty()) list.addView(label(t("No downloads yet. Paste a video link to get started.","Aún no hay descargas. Pega un enlace para comenzar.","Nenhum download. Cole um link para começar."),14f))
        for(id in ids.sortedDescending()){
            manager.query(DownloadManager.Query().setFilterById(id)).use { c ->
                if(!c.moveToFirst()) return@use
                val status=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val done=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val title=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE))
                if(filter==1 && status!=DownloadManager.STATUS_SUCCESSFUL) return@use
                if(filter==2 && (status==DownloadManager.STATUS_SUCCESSFUL || status==DownloadManager.STATUS_FAILED)) return@use
                if(filter==3 && status!=DownloadManager.STATUS_FAILED) return@use
                if(!title.contains(search.text.toString(),ignoreCase=true)) return@use
                val now=android.os.SystemClock.elapsedRealtime()
                val old=samples[id]
                if(old!=null && now>old.second) speeds[id]=((done-old.first).coerceAtLeast(0)*1000/(now-old.second))
                samples[id]=Pair(done,now)
                val item=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=rounded(Color.WHITE);setPadding(dp(14),dp(10),dp(14),dp(10))}
                val params=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)}
                list.addView(item,params)
                item.addView(label(title,14f).apply{setTypeface(null,Typeface.BOLD)})
                val percent=if(total>0) (done.toDouble()/total*100).toInt().coerceIn(0,100) else 0
                item.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=percent;isIndeterminate=total<=0 && status==DownloadManager.STATUS_RUNNING})
                item.addView(label(if(total>0) "$percent%  ·  " + android.text.format.Formatter.formatFileSize(this,done) + " / " + android.text.format.Formatter.formatFileSize(this,total) else android.text.format.Formatter.formatFileSize(this,done),13f))
                val state=when(status){
                    DownloadManager.STATUS_SUCCESSFUL->t("Completed","Completado","Concluído")
                    DownloadManager.STATUS_FAILED->t("Failed","Fallido","Falhou")
                    DownloadManager.STATUS_PAUSED->t("Waiting for network or retry","Esperando red o reintento","Aguardando rede ou nova tentativa")
                    DownloadManager.STATUS_RUNNING->t("Downloading","Descargando","Baixando")
                    else->t("Queued","En cola","Na fila")
                }
                val speed=speeds[id]?:0L
                item.addView(label(state+if(status==DownloadManager.STATUS_RUNNING && speed>0) " · "+android.text.format.Formatter.formatFileSize(this,speed)+"/s" else "",13f))
                if(status==DownloadManager.STATUS_SUCCESSFUL){
                    item.addView(button(t("Play","Reproducir","Reproduzir")){manager.getUriForDownloadedFile(id)?.let{play(it)} ?: toast(t("File unavailable","Archivo no disponible","Arquivo indisponível"))})
                    item.addView(button(t("Export video","Exportar video","Exportar vídeo")){
                        exportId=id
                        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{type="video/mp4";addCategory(Intent.CATEGORY_OPENABLE);putExtra(Intent.EXTRA_TITLE,title)},exportVideo)
                    })
                }
                if(status==DownloadManager.STATUS_FAILED){
                    val original=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))
                    item.addView(button(t("Retry","Reintentar","Tentar novamente")){link.setText(original);confirmDownload()})
                }
                item.addView(button(t("Remove","Eliminar","Remover")){AlertDialog.Builder(this).setMessage(t("Remove this download?","¿Eliminar esta descarga?","Remover este download?")).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok){_,_->manager.remove(id);ids.remove(id);persist();refresh()}.show()})
            }
        }
        if(list.childCount==0) list.addView(label(t("No matching videos","No hay videos coincidentes","Nenhum vídeo encontrado"),14f))
    }
    @Deprecated("Legacy activity result supported on Android 7+")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK)return
        val destination=data?.data?:return
        if(requestCode==openVideo){play(destination);return}
        if(requestCode==exportVideo){
            val id=exportId?:return
            exportId=null
            val source=manager.getUriForDownloadedFile(id)?:return
            Thread{
                val success=runCatching{
                    contentResolver.openInputStream(source)!!.use{input->contentResolver.openOutputStream(destination)!!.use{output->input.copyTo(output)}}
                }.isSuccess
                runOnUiThread{toast(if(success)t("Video exported","Video exportado","Vídeo exportado") else t("Export failed","Error al exportar","Falha ao exportar"))}
            }.start()
        }
    }
    private fun play(uri:Uri){
        val video=VideoView(this);val dialog=Dialog(this);currentPlayer=dialog;dialog.setContentView(video);val controller=MediaController(this);controller.setAnchorView(video);video.setMediaController(controller);video.setOnErrorListener { _, _, _ -> toast(t("This video cannot be played","No se puede reproducir este video","Não foi possível reproduzir este vídeo")); dialog.dismiss(); true };video.setVideoURI(uri);dialog.setOnDismissListener{video.stopPlayback();currentPlayer=null};dialog.show();dialog.window?.setLayout(-1,-1);video.start()
    }
    private fun toast(s:String){Toast.makeText(this,s,Toast.LENGTH_LONG).show()}
}
