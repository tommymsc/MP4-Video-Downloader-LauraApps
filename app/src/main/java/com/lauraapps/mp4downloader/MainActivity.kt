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
    private val handler = Handler(Looper.getMainLooper())
    private var lastSnapshot = ""
    private val ticker = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 1200) }
    }
    override fun onStart() { super.onStart(); lastSnapshot = ""; handler.post(ticker) }
    override fun onStop() { handler.removeCallbacks(ticker); super.onStop() }
    private val blue = Color.rgb(23,89,231)
    private val ids = mutableSetOf<Long>()
    private val lang get() = resources.configuration.locales[0].language
    private fun t(en:String, es:String, pt:String) = when(lang) {"es"->es;"pt"->pt;else->en}
    private fun dp(n:Int) = (n*resources.displayMetrics.density).toInt()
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
        card.addView(button(t("Paste link","Pegar enlace","Colar link")){val clip=(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip;link.setText(clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty())})
        card.addView(label(t("Only save videos you own or have permission to download.","Guarda únicamente videos propios o autorizados.","Salve apenas vídeos próprios ou autorizados."),13f))
        card.addView(button(t("Download MP4","Descargar MP4","Baixar MP4")){confirmDownload()})
        root.addView(label(t("My downloads","Mis descargas","Meus downloads"),20f))
        root.addView(label(t("Live progress • Stored on this device","Progreso en vivo • Archivos en este dispositivo","Progresso ao vivo • Arquivos neste dispositivo"),12f))
        list=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};root.addView(list)
        if(intent.action==Intent.ACTION_SEND) link.setText(intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty())
        refresh()
    }
    private fun confirmDownload(){
        val uri=Uri.parse(link.text.toString().trim())
        val host=uri.host?.lowercase(java.util.Locale.ROOT).orEmpty()
        val denied=listOf("youtube.com","youtu.be","googlevideo.com","youtube-nocookie.com")
        if(uri.scheme!="https" || host.isBlank() || uri.userInfo!=null || denied.any{host==it||host.endsWith("."+it)} || !uri.path.orEmpty().endsWith(".mp4",true)){
            toast(t("Use an authorized direct HTTPS MP4 link.","Usa un enlace HTTPS directo a un MP4 autorizado.","Use um link HTTPS direto para MP4 autorizado."));return
        }
        AlertDialog.Builder(this).setMessage(t("Do you have permission to save this video?","¿Tienes autorización para guardar este video?","Você tem autorização para salvar este vídeo?")).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok){_,_->enqueue(uri)}.show()
    }
    private fun enqueue(uri:Uri){
        try{
            val name="video_"+System.currentTimeMillis()+".mp4"
            val req=DownloadManager.Request(uri).setTitle(name).setMimeType("video/mp4").setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED).setDestinationInExternalFilesDir(this,Environment.DIRECTORY_MOVIES,name)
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
        for(id in ids.toList()){
            manager.query(DownloadManager.Query().setFilterById(id)).use { c ->
                if(!c.moveToFirst()) return@use
                val status=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val done=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val title=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE))
                val item=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=rounded(Color.WHITE);setPadding(dp(14),dp(10),dp(14),dp(10))}
                val params=LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)}
                list.addView(item,params)
                item.addView(label(title,14f).apply{setTypeface(null,Typeface.BOLD)})
                val percent=if(total>0) (done.toDouble()/total*100).toInt().coerceIn(0,100) else 0
                item.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=percent;isIndeterminate=total<=0 && status==DownloadManager.STATUS_RUNNING})
                item.addView(label(if(total>0) "$percent%  ·  " + android.text.format.Formatter.formatFileSize(this,done) + " / " + android.text.format.Formatter.formatFileSize(this,total) else android.text.format.Formatter.formatFileSize(this,done),13f))
                if(status==DownloadManager.STATUS_SUCCESSFUL) item.addView(button(t("Play","Reproducir","Reproduzir")){manager.getUriForDownloadedFile(id)?.let{play(it)}})
                else item.addView(label(if(status==DownloadManager.STATUS_FAILED)t("Failed","Fallida","Falhou") else t("Pending or downloading","Pendiente o descargando","Pendente ou baixando"),13f))
                item.addView(button(t("Remove","Eliminar","Remover")){AlertDialog.Builder(this).setMessage(t("Remove this download?","¿Eliminar esta descarga?","Remover este download?")).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok){_,_->manager.remove(id);ids.remove(id);persist();refresh()}.show()})
            }
        }
    }
    private fun play(uri:Uri){
        val video=VideoView(this);val dialog=Dialog(this);dialog.setContentView(video);val controller=MediaController(this);controller.setAnchorView(video);video.setMediaController(controller);video.setOnErrorListener { _, _, _ -> toast(t("This video cannot be played","No se puede reproducir este video","Não foi possível reproduzir este vídeo")); dialog.dismiss(); true };video.setVideoURI(uri);dialog.setOnDismissListener{video.stopPlayback()};dialog.show();dialog.window?.setLayout(-1,-1);video.start()
    }
    private fun toast(s:String){Toast.makeText(this,s,Toast.LENGTH_LONG).show()}
}
