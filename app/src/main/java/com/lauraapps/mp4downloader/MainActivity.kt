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
    private lateinit var shell: LinearLayout
    private lateinit var home: LinearLayout
    private lateinit var downloads: LinearLayout
    private lateinit var player: LinearLayout
    private lateinit var settings: LinearLayout
    private lateinit var navbar: LinearLayout
    private lateinit var heading: TextView
    private var page=0
    private val red=Color.rgb(229,24,48)
    private val ink=Color.rgb(16,28,59)
    private val pale=Color.rgb(239,243,252)
    private fun space(parent:LinearLayout,h:Int){parent.addView(Space(this).apply{minimumHeight=dp(h)})}
    private fun panel()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(12),dp(14),dp(12));background=rounded(Color.WHITE);elevation=dp(2).toFloat()}
    private fun row()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL}
    private fun chip(s:String,action:()->Unit)=TextView(this).apply{
        text=s;textSize=12f;setTextColor(blue);gravity=android.view.Gravity.CENTER;minHeight=dp(44);setPadding(dp(6),0,dp(6),0)
        background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x22204BCB),rounded(pale),null)
        setOnClickListener{action()}
    }
    private fun distribute(parent:LinearLayout,view:View){parent.addView(view,LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(4)})}
    private fun switchPage(index:Int){
        page=index
        val pages=listOf(home,downloads,player,settings)
        pages.forEachIndexed{i,v->v.visibility=if(i==index)View.VISIBLE else View.GONE}
        heading.text=listOf("MP4 Video Downloader & Player",t("Downloads","Descargas","Downloads"),t("Player","Reproductor","Reprodutor"),t("Settings","Ajustes","Configurações"))[index]
        for(i in 0 until navbar.childCount){val nav=navbar.getChildAt(i) as TextView;nav.setTextColor(if(i==index)red else ink);nav.setTypeface(null,if(i==index)Typeface.BOLD else Typeface.NORMAL)}
        if(index==1)invalidateList()
        if(index==0){inspectedThisFocus=false;inspectWhenFocused()}
    }
    private lateinit var link: EditText
    private lateinit var list: LinearLayout
    private lateinit var manager: DownloadManager
    private lateinit var wifi: CheckBox
    private lateinit var suggestion: LinearLayout
    private lateinit var resultCard: LinearLayout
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
        if(page!=0 || !resumed || !hasWindowFocus() || !::suggestion.isInitialized || inspectedThisFocus || !prefs.getBoolean("smart_clip",false))return
        inspectedThisFocus=true
        if(link.text.isNotBlank())return
        val candidate=clipboardCandidate()
        suggested=candidate
        suggestion.visibility=if(candidate!=null && candidate!=dismissed) View.VISIBLE else View.GONE
        suggestionText.text=candidate?.let{LinkRules.platform(it) ?: Uri.parse(it).host}.orEmpty()
    }
    private fun clipboardCandidate():String?=runCatching{
        val clip=(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        if(clip==null) null else (0 until minOf(clip.itemCount,10)).firstNotNullOfOrNull { index ->
            val item=clip.getItemAt(index)
            sharedUrl(item.text?.toString() ?: item.uri?.toString().orEmpty())
        }
    }.getOrNull()
    private fun useCandidate(value:String){
        link.setText(value);if(::resultCard.isInitialized)resultCard.visibility=View.GONE;link.setSelection(link.text.length);dismissed=value;suggested=null;suggestion.visibility=View.GONE
    }
    private fun pasteSmart(){
        val candidate=clipboardCandidate()
        if(candidate==null) toast(t("No recognized video link in clipboard","No hay un enlace de video reconocido en el portapapeles","Nenhum link de vídeo reconhecido na área de transferência"))
        else useCandidate(candidate)
    }
    private lateinit var search: EditText
    private var filter = 0
    private val samples = mutableMapOf<Long, Pair<Long,Long>>()
    private val speeds = mutableMapOf<Long,Long>()
    private val prefs get() = getSharedPreferences("options",MODE_PRIVATE)
    private var currentPlayer: Dialog? = null
    private var activeVideo: VideoView? = null
    private val openVideo = 71
    private var exportId: Long? = null
    private val exportVideo = 72
    private val handler = Handler(Looper.getMainLooper())
    private var lastSnapshot = ""
    private val ticker = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 1200) }
    }
    override fun onStart() { super.onStart(); lastSnapshot = ""; handler.post(ticker) }
    override fun onStop() { handler.removeCallbacks(ticker); activeVideo?.pause(); super.onStop() }
    private val blue = Color.rgb(20,61,184)
    private val ids = mutableSetOf<Long>()
    private val lang get() = resources.configuration.locales[0].language
    private fun t(en:String, es:String, pt:String) = when(lang) {"es"->es;"pt"->pt;else->en}
    private fun dp(n:Int) = (n*resources.displayMetrics.density).toInt()
    private fun invalidateList(){lastSnapshot="";refresh()}
    private fun rounded(color:Int) = GradientDrawable().apply { setColor(color); cornerRadius=dp(14).toFloat() }
    private fun label(s:String, size:Float, color:Int=Color.rgb(24,40,67)) = TextView(this).apply { text=s;textSize=size;setTextColor(color);setPadding(0,dp(8),0,dp(8)) }
    private fun button(s:String, action:()->Unit) = Button(this).apply { text=s;isAllCaps=false;setTextColor(Color.WHITE);background=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x44FFFFFF),rounded(red),null);setOnClickListener{action()}; minimumHeight=dp(48) }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        manager=getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        ids.addAll(getPreferences(0).getStringSet("ids",emptySet()).orEmpty().mapNotNull{it.toLongOrNull()})
        shell=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(pale)}
        setContentView(shell)
        shell.setOnApplyWindowInsetsListener { v,insets ->
            if(Build.VERSION.SDK_INT>=30){
                val bars=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom)
            }else{
                @Suppress("DEPRECATION")
                v.setPadding(0,insets.systemWindowInsetTop,0,insets.systemWindowInsetBottom)
            };insets
        }
        val header=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(blue,Color.rgb(12,31,115)));setPadding(dp(18),dp(12),dp(18),dp(10))}
        val top=row()
        val logo=ImageView(this).apply{setImageResource(R.drawable.ic_brand);contentDescription="MP4";layoutParams=LinearLayout.LayoutParams(dp(46),dp(46)).apply{marginEnd=dp(12)}}
        top.addView(logo)
        heading=label("MP4 Video Downloader & Player",19f,Color.WHITE).apply{setTypeface(null,Typeface.BOLD)}
        top.addView(heading,LinearLayout.LayoutParams(0,-2,1f));header.addView(top)
        header.addView(label(t("Fast • Simple • Offline","Rápido • Fácil • Sin conexión","Rápido • Fácil • Offline"),12f,Color.WHITE))
        shell.addView(header);shell.addView(View(this).apply{setBackgroundColor(red)},LinearLayout.LayoutParams(-1,dp(5)))
        val scroll=ScrollView(this).apply{isFillViewport=true}
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(14),dp(14),dp(14),dp(14))}
        scroll.addView(root);shell.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        home=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        downloads=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        player=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        settings=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        listOf(home,downloads,player,settings).forEach{root.addView(it)}
        navbar=row().apply{setBackgroundColor(Color.WHITE);elevation=dp(5).toFloat()}
        val names=listOf(t("Home","Inicio","Início"),t("Downloads","Descargas","Downloads"),t("Player","Reproductor","Player"),t("Settings","Ajustes","Ajustes"))
        val symbols=listOf("⌂","↓","▷","⚙")
        names.forEachIndexed{i,name->navbar.addView(TextView(this).apply{text=symbols[i]+"\n"+name;gravity=android.view.Gravity.CENTER;textSize=12f;minHeight=dp(60);setOnClickListener{switchPage(i);scroll.scrollTo(0,0)}},LinearLayout.LayoutParams(0,-2,1f))}
        shell.addView(navbar)
        val card=panel()
        home.addView(card)
        card.addView(label(t("Download video","Descargar video","Baixar vídeo"),20f,ink).apply{setTypeface(null,Typeface.BOLD)})
        link=EditText(this).apply{hint=t("Paste video link","Pega el enlace del video","Cole o link do vídeo");inputType=17;setSingleLine(true)}
        card.addView(link)
        link.setPadding(dp(12),dp(12),dp(12),dp(12))
        link.background=rounded(Color.rgb(238,243,251))
        space(card,10)
        card.addView(button(t("↓  Download video","↓  Descargar video","↓  Baixar vídeo")){confirmDownload()})
        space(card,6)
        val shortcuts=row()
        distribute(shortcuts,chip(t("Paste","Pegar","Colar")){pasteSmart()})
        distribute(shortcuts,chip(t("Clear","Limpiar","Limpar")){link.text.clear();suggestion.visibility=View.GONE;resultCard.visibility=View.GONE})
        distribute(shortcuts,chip(t("Supported links","Compatibilidad","Links aceitos")){showHelp()})
        card.addView(shortcuts)
        suggestion=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL; background=rounded(Color.rgb(225,247,237));setPadding(dp(12),dp(8),dp(12),dp(8));visibility=View.GONE
        }
        suggestion.addView(label(t("Link detected","Enlace detectado","Link detectado"),15f).apply{setTypeface(null,Typeface.BOLD)})
        suggestionText=label("",13f);suggestion.addView(suggestionText)
        suggestion.addView(button(t("Use copied link","Usar enlace copiado","Usar link copiado")){suggested?.let{useCandidate(it)}})
        suggestion.addView(button(t("Dismiss","Omitir","Dispensar")){dismissed=suggested;suggested=null;suggestion.visibility=View.GONE})
        card.addView(suggestion)
        settings.addView(Switch(this).apply{
            text=t("Suggest copied links when opening the app","Sugerir enlaces copiados al abrir la app","Sugerir links copiados ao abrir o app")
            isChecked=prefs.getBoolean("smart_clip",false)
            setOnCheckedChangeListener{_,checked->
                prefs.edit().putBoolean("smart_clip",checked).apply()
                if(checked){inspectedThisFocus=false;inspectWhenFocused()}
                else {suggested=null;suggestion.visibility=View.GONE}
            }
        })
        card.addView(label(t("Copy the video link, paste it here and start downloading.","Copia el enlace del video, pégalo aquí y comienza la descarga.","Copie o link do vídeo, cole aqui e inicie o download."),13f))
        wifi=CheckBox(this).apply{
            text=t("Wi-Fi only","Solo Wi-Fi","Somente Wi-Fi")
            isChecked=prefs.getBoolean("wifi",false)
            setOnCheckedChangeListener{_,checked->prefs.edit().putBoolean("wifi",checked).apply()}
        }
        settings.addView(wifi)
        space(home,16)
        val info=panel().apply{background=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(0xFFE5EEFF.toInt(),0xFFFFEBEF.toInt())).apply{cornerRadius=dp(18).toFloat()}}
        info.addView(label("▶  MP4",32f,blue).apply{setTypeface(null,Typeface.BOLD)})
        info.addView(label(t("Fast downloads. Easy playback.","Descargas rápidas. Reproducción fácil.","Downloads rápidos. Reprodução fácil."),23f,ink).apply{setTypeface(null,Typeface.BOLD)})
        info.addView(label(t("✓ Original video quality\n✓ Stored on your device\n✓ No account required","✓ Calidad original del video\n✓ Guardado en tu dispositivo\n✓ Sin necesidad de cuenta","✓ Qualidade original do vídeo\n✓ Salvo no dispositivo\n✓ Sem necessidade de conta"),15f,ink))
        resultCard=panel().apply{visibility=View.GONE}
        home.addView(resultCard)
        space(home,12)
        home.addView(info)
        space(home,12)
        home.addView(chip(t("View my downloads →","Ver mis descargas →","Ver meus downloads →")){switchPage(1)})
        val playCard=panel()
        playCard.addView(label("▷",48f,blue).apply{gravity=android.view.Gravity.CENTER})
        playCard.addView(label(t("Offline video player","Reproductor sin conexión","Reprodutor offline"),22f,ink))
        playCard.addView(button(t("Open local video","Abrir video del teléfono","Abrir vídeo local")){
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{type="video/*";addCategory(Intent.CATEGORY_OPENABLE)},openVideo)
        })
        playCard.addView(chip(t("My saved videos","Mis videos guardados","Meus vídeos salvos")){switchPage(1)})
        player.addView(playCard)
        settings.addView(chip(t("Help & privacy","Ayuda y privacidad","Ajuda e privacidade")){showHelp()})
        settings.addView(label("MP4 Video Downloader & Player  1.2.3",12f))
        downloads.addView(label(t("My downloads","Mis descargas","Meus downloads"),22f,ink).apply{setTypeface(null,Typeface.BOLD)})
        downloads.addView(label(t("Live progress • Stored on this device","Progreso en vivo • Archivos en este dispositivo","Progresso ao vivo • Arquivos neste dispositivo"),12f))
        val tabs=Spinner(this)
        tabs.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,listOf(t("All downloads","Todas las descargas","Todos os downloads"),t("Completed","Completadas","Concluídos"),t("Active","En curso","Em andamento"),t("Failed","Fallidas","Falhos")))
        downloads.addView(tabs)
        search=EditText(this).apply{hint=t("Search videos","Buscar videos","Pesquisar vídeos");setSingleLine(true)}
        downloads.addView(search)
        list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};downloads.addView(list)
        tabs.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
            override fun onNothingSelected(parent:AdapterView<*>?){}
            override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){filter=position;invalidateList()}
        }
        search.addTextChangedListener(object:android.text.TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){invalidateList()}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        switchPage(0)
        if(intent.action==Intent.ACTION_SEND) acceptShared(intent)
        refresh()
    }
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent);setIntent(intent)
        if(intent.action==Intent.ACTION_SEND)acceptShared(intent)
    }
    private fun acceptShared(intent:Intent){
        val candidate=sharedUrl(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
        if(candidate!=null){switchPage(0);useCandidate(candidate)}
        else toast(t("Shared link is not recognized","El enlace compartido no se reconoce","O link compartilhado não foi reconhecido"))
    }
    private fun showHelp(){
        AlertDialog.Builder(this).setTitle(t("Supported links","Enlaces compatibles","Links compatíveis"))
            .setMessage(t("Recognizes Pinterest, TikTok, Instagram, Facebook, X, WhatsApp and other platform links. Downloads authorized direct HTTPS MP4 files and public video metadata when available. No account or server uploads. Export important videos before uninstalling. YouTube and restricted streams are not supported.","Reconoce enlaces de Pinterest, TikTok, Instagram, Facebook, X, WhatsApp y otras plataformas. Descarga MP4 HTTPS autorizados y detecta videos públicos cuando están disponibles. Sin cuenta ni envío a servidores propios. Exporta los videos importantes antes de desinstalar. YouTube y transmisiones restringidas no son compatibles.","Reconhece links do Pinterest, TikTok, Instagram, Facebook, X, WhatsApp e outras plataformas. Baixa MP4 HTTPS autorizados e detecta vídeos públicos quando disponíveis. Sem conta ou envio ao servidor próprio. Exporte vídeos importantes antes de desinstalar. YouTube e transmissões restritas não são compatíveis."))
            .setPositiveButton(android.R.string.ok,null).show()
    }
    private fun confirmDownload(){
        val value=sharedUrl(link.text.toString()) ?: link.text.toString().trim()
        val uri=Uri.parse(value)
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).hideSoftInputFromWindow(link.windowToken,0)
        link.clearFocus()
        val platform=LinkRules.platform(value)
        if(!safeWebUrl(value)){
            toast(t("Paste a valid HTTPS video link.","Pega un enlace de video HTTPS válido.","Cole um link de vídeo HTTPS válido."));return
        }
        switchPage(0)
        resultCard.removeAllViews()
        resultCard.visibility=View.VISIBLE
        resultCard.addView(label("✓  "+(platform?:uri.host.orEmpty()),18f,blue).apply{setTypeface(null,Typeface.BOLD)})
        run {
            resultCard.addView(label(t("Finding video…","Buscando video…","Buscando vídeo…"),18f,ink))
            resultCard.addView(ProgressBar(this))
            Thread {
                val attempt=runCatching { resolvePublicVideo(value) ?: runCatching { probePublicMp4(value) }.getOrNull() }
                val media=attempt.getOrNull()
                runOnUiThread {
                    if(isFinishing || isDestroyed || sharedUrl(link.text.toString())!=value) return@runOnUiThread
                    resultCard.removeAllViews()
                    if(media!=null) enqueue(Uri.parse(media))
                    else {
                        resultCard.addView(label(attempt.exceptionOrNull()?.let { t("Connection error: ","Error de conexión: ","Erro de conexão: ")+(it.message ?: it.javaClass.simpleName).take(160) } ?: t("No downloadable MP4 was exposed by this page.","Esta página no ofrece un MP4 descargable.","Esta página não oferece um MP4 para download."),14f))
                        resultCard.addView(button(t("Retry","Reintentar","Tentar novamente")){confirmDownload()})
                    }
                }
            }.start()
        }
        resultCard.post{resultCard.requestRectangleOnScreen(android.graphics.Rect(0,0,resultCard.width,resultCard.height),false)}
    }
    private fun safeWebUrl(value:String):Boolean=runCatching {
        val u=java.net.URI(value)
        val host=u.host?.lowercase()?.trimEnd('.') ?: return false
        u.scheme.equals("https",true) && u.userInfo==null && (u.port==-1||u.port==443) &&
            host.contains('.') && !host.endsWith(".local") &&
            listOf("youtube.com","youtu.be","googlevideo.com","youtube-nocookie.com","youtube.googleapis.com").none{host==it||host.endsWith("."+it)}
    }.getOrDefault(false)
    private fun sharedUrl(text:String):String? {
        val value=text.trim().take(32768)
        if(safeWebUrl(value)) return value
        return Regex("""https://[^\s<>"']+""",RegexOption.IGNORE_CASE).findAll(value).take(50)
            .map{it.value.trimEnd('.',',',';',')',']','}')}.firstOrNull{safeWebUrl(it)}
    }
    private fun probePublicMp4(value:String):String? {
        var current=value
        repeat(8) {
            if(!safeWebUrl(current)) return null
            val probe=java.net.URL(current).openConnection() as java.net.HttpURLConnection
            try {
                probe.instanceFollowRedirects=false
                probe.connectTimeout=5000
                probe.readTimeout=5000
                probe.setRequestProperty("Range","bytes=0-63")
                probe.setRequestProperty("User-Agent","LauraApps Video Downloader/1.2")
                val status=probe.responseCode
                if(status in 300..399){
                    val location=probe.getHeaderField("Location") ?: return null
                    current=java.net.URI(current).resolve(location).toString()
                } else {
                    if(status !in 200..299) return null
                    return if(isMp4Response(probe)) current else null
                }
            } finally { probe.disconnect() }
        }
        return null
    }
    private fun isMp4Response(connection:java.net.HttpURLConnection):Boolean {
        val mime=connection.contentType.orEmpty().substringBefore(';').trim().lowercase()
        if(mime=="video/mp4") return true
        if(mime!="application/octet-stream" && mime!="binary/octet-stream") return false
        val bytes=ByteArray(12)
        val count=connection.inputStream.use { input ->
            var offset=0
            while(offset<bytes.size){
                val n=input.read(bytes,offset,bytes.size-offset)
                if(n<=0) break
                offset+=n
            }
            offset
        }
        return count>=12 && String(bytes,4,4,Charsets.US_ASCII)=="ftyp"
    }
    private fun resolvePublicVideo(value:String):String? {
        var current=value
        repeat(8) {
            if(!safeWebUrl(current)) return null
            val connection=java.net.URL(current).openConnection() as java.net.HttpURLConnection
            try {
                connection.instanceFollowRedirects=false
                connection.connectTimeout=10000
                connection.readTimeout=10000
                connection.setRequestProperty("Accept","text/html,application/xhtml+xml,video/mp4,application/octet-stream,*/*;q=0.5")
                connection.setRequestProperty("User-Agent","LauraApps Video Downloader/1.2")
                val status=connection.responseCode
                if(status in 300..399){
                    val location=connection.getHeaderField("Location") ?: return null
                    current=java.net.URI(current).resolve(location).toString()
                } else {
                    if(status !in 200..299) throw java.io.IOException("HTTP $status")
                    if(isMp4Response(connection)) return current
                    if(!connection.contentType.orEmpty().contains("text/html",true) && !connection.contentType.orEmpty().contains("application/xhtml+xml",true)) return null
                    val html=connection.inputStream.bufferedReader().use { reader ->
                        val buffer=CharArray(262144)
                        val out=StringBuilder()
                        while(out.length<2097152){
                            val count=reader.read(buffer)
                            if(count<0) break
                            out.append(buffer,0,count)
                        }
                        out.toString()
                    }
                    val candidates=linkedSetOf<String>()
                    fun addCandidate(raw:String?) {
                        if(raw.isNullOrBlank()) return
                        val decoded=raw.replace("&amp;","&").replace("&#38;","&").replace("\\/","/").replace("\\u0026","&")
                        val candidate=runCatching{java.net.URI(current).resolve(decoded.trim()).toString()}.getOrNull() ?: return
                        if(safeWebUrl(candidate)) candidates.add(candidate)
                    }
                    val tags=Regex("<(?:meta|video|source)\\b[^>]*>",RegexOption.IGNORE_CASE).findAll(html)
                    for(tag in tags){
                        val attrs=Regex("""([\w:-]+)\s*=\s*["']([^"']*)["']""").findAll(tag.value).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                        val property=(attrs["property"] ?: attrs["name"]).orEmpty().lowercase()
                        if(property in setOf("og:video","og:video:url","og:video:secure_url","twitter:player:stream")) addCandidate(attrs["content"])
                        if(tag.value.startsWith("<video",true)||tag.value.startsWith("<source",true)) addCandidate(attrs["src"])
                    }
                    val normalized=html.replace("\\/","/").replace("\\u0026","&")
                    for(match in Regex("""["'](?:contentUrl|videoUrl|video_url|mp4Url|content_url)["']\s*:\s*["']([^"']+)["']""",RegexOption.IGNORE_CASE).findAll(normalized).take(30)){
                        addCandidate(match.groupValues[1])
                    }
                    for(candidate in candidates.take(12)){
                        val resolved=runCatching{probePublicMp4(candidate)}.getOrNull()
                        if(resolved!=null) return resolved
                    }
                    return null
                }
            } finally { connection.disconnect() }
        }
        return null
    }
    private fun enqueue(uri:Uri){
        try{
            val name="video_"+System.currentTimeMillis()+".mp4"
            val req=DownloadManager.Request(uri).addRequestHeader("User-Agent","LauraApps Video Downloader/1.2").setTitle(name).setMimeType("video/mp4").setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED).setDestinationInExternalFilesDir(this,Environment.DIRECTORY_MOVIES,name)
            if(wifi.isChecked) req.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI)
            val duplicate = ids.any { id ->
                manager.query(DownloadManager.Query().setFilterById(id)).use { row ->
                    row.moveToFirst() && row.getString(row.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)) == uri.toString() && row.getInt(row.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) != DownloadManager.STATUS_FAILED
                }
            }
            if (duplicate) { resultCard.visibility=View.GONE; switchPage(1); toast(t("Already in your downloads","Ya está en tus descargas","Já está nos seus downloads")); return }
            val downloadId=manager.enqueue(req)
            ids.add(downloadId);persist()
            filter=0;search.text.clear();lastSnapshot=""
            link.text.clear()
            resultCard.visibility=View.GONE
            switchPage(1)
            toast(t("Download started","Descarga iniciada","Download iniciado"))
        }catch(e:Exception){android.util.Log.e("MP4Download","Unable to enqueue",e);toast(t("Could not start download","No se pudo iniciar la descarga","Não foi possível iniciar o download")+": "+e.javaClass.simpleName)}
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
                    DownloadManager.STATUS_FAILED->t("Failed","Fallido","Falhou")+" ("+c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))+")"
                    DownloadManager.STATUS_PAUSED->t("Waiting for network or retry","Esperando red o reintento","Aguardando rede ou nova tentativa")
                    DownloadManager.STATUS_RUNNING->t("Downloading","Descargando","Baixando")
                    else->t("Queued","En cola","Na fila")
                }
                val speed=speeds[id]?:0L
                item.addView(label(state+if(status==DownloadManager.STATUS_RUNNING && speed>0) " · "+android.text.format.Formatter.formatFileSize(this,speed)+"/s" else "",13f))
                if(status==DownloadManager.STATUS_SUCCESSFUL){
                    item.addView(chip(t("▶ Play","▶ Reproducir","▶ Reproduzir")){manager.getUriForDownloadedFile(id)?.let{play(it)} ?: toast(t("File unavailable","Archivo no disponible","Arquivo indisponível"))})
                    item.addView(chip(t("Export video","Exportar video","Exportar vídeo")){
                        exportId=id
                        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{type="video/mp4";addCategory(Intent.CATEGORY_OPENABLE);putExtra(Intent.EXTRA_TITLE,title)},exportVideo)
                    })
                }
                if(status==DownloadManager.STATUS_FAILED){
                    val original=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))
                    item.addView(chip(t("Retry","Reintentar","Tentar novamente")){link.setText(original);confirmDownload()})
                }
                item.addView(chip(t("Remove","Eliminar","Remover")){AlertDialog.Builder(this).setMessage(t("Remove this download?","¿Eliminar esta descarga?","Remover este download?")).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok){_,_->manager.remove(id);ids.remove(id);persist();refresh()}.show()})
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
        currentPlayer?.dismiss()
        val dialog=Dialog(this,android.R.style.Theme_Material_NoActionBar)
        val container=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(Color.BLACK)}
        val close=button(t("Close player","Cerrar reproductor","Fechar reprodutor")){dialog.dismiss()}
        container.addView(close,LinearLayout.LayoutParams(-1,dp(48)))
        val stage=android.widget.FrameLayout(this)
        val video=VideoView(this)
        stage.addView(video,android.widget.FrameLayout.LayoutParams(-1,-1,android.view.Gravity.CENTER))
        val loading=ProgressBar(this)
        stage.addView(loading,android.widget.FrameLayout.LayoutParams(dp(48),dp(48),android.view.Gravity.CENTER))
        container.addView(stage,LinearLayout.LayoutParams(-1,0,1f))
        val controls=row().apply{setBackgroundColor(Color.WHITE)}
        distribute(controls,chip("−10 s"){if(video.isPlaying || video.duration>0)video.seekTo((video.currentPosition-10000).coerceAtLeast(0))})
        val toggle=chip(t("Play / Pause","Reproducir / Pausa","Reproduzir / Pausar")){if(video.isPlaying)video.pause() else if(video.duration>0)video.start()}
        distribute(controls,toggle)
        distribute(controls,chip("+10 s"){if(video.duration>0)video.seekTo((video.currentPosition+10000).coerceAtMost(video.duration))})
        container.addView(controls)
        val seek=SeekBar(this).apply{max=1000;isEnabled=false}
        container.addView(seek)
        val clock=label("00:00 / 00:00",13f,Color.WHITE)
        container.addView(clock)
        fun time(ms:Int):String{val seconds=ms.coerceAtLeast(0)/1000;return String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60)}
        val update=object:Runnable{override fun run(){
            if(!dialog.isShowing)return
            val duration=video.duration
            if(duration>0){seek.progress=(video.currentPosition.toLong()*1000/duration).toInt();clock.text=time(video.currentPosition)+" / "+time(duration)}
            handler.postDelayed(this,500)
        }}
        seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onStartTrackingTouch(bar:SeekBar){}
            override fun onStopTrackingTouch(bar:SeekBar){}
            override fun onProgressChanged(bar:SeekBar,progress:Int,fromUser:Boolean){if(fromUser&&video.duration>0)video.seekTo((video.duration.toLong()*progress/1000).toInt())}
        })
        video.setOnPreparedListener{loading.visibility=View.GONE;seek.isEnabled=true;video.start()}
        video.setOnCompletionListener{video.seekTo(0);video.pause()}
        video.setOnErrorListener{_,what,extra->
            android.util.Log.e("MP4Player","Playback error "+what+"/"+extra)
            loading.visibility=View.GONE;toast(t("Cannot play this file. Check its video format.","No se puede reproducir este archivo. Comprueba su formato.","Não foi possível reproduzir este arquivo. Verifique o formato."));dialog.dismiss();true
        }
        dialog.setContentView(container)
        dialog.setOnDismissListener{handler.removeCallbacks(update);video.stopPlayback();activeVideo=null;currentPlayer=null}
        currentPlayer=dialog;activeVideo=video
        dialog.show()
        dialog.window?.setLayout(-1,-1)
        video.setVideoURI(uri)
        handler.post(update)
    }
    private fun toast(s:String){Toast.makeText(this,s,Toast.LENGTH_LONG).show()}
}
