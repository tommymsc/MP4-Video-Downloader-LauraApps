package com.lauraapps.mp4downloader

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.DownloadManager
import android.content.*
import android.database.Cursor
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
        window.statusBarColor=blue
        window.navigationBarColor=Color.WHITE
        val scroll=ScrollView(this)
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(36),dp(20),dp(36));setBackgroundColor(Color.rgb(242,245,250)) }
        scroll.addView(root);setContentView(scroll)
        root.setOnApplyWindowInsetsListener { v, insets -> v.setPadding(dp(20),insets.systemWindowInsetTop+dp(20),dp(20),insets.systemWindowInsetBottom+dp(20));insets }
        root.addView(label("MP4 Downloader & Player",24f,blue).apply{setTypeface(null,Typeface.BOLD)})
        root.addView(label(t("Your videos, with you.","Tus videos, contigo.","Seus vídeos, com você."),18f))
        val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=rounded(Color.WHITE);setPadding(dp(16),dp(16),dp(16),dp(16))}
        root.addView(card)
        card.addView(label(t("Download video","Descargar video","Baixar vídeo"),20f))
        link=EditText(this).apply{hint="https://...";inputType=17;setSingleLine(true)}
        card.addView(link)
        card.addView(button(t("Paste link","Pegar enlace","Colar link")){val clip=(getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip;link.setText(clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty())})
        card.addView(label(t("Only save videos you own or have permission to download.","Guarda únicamente videos propios o autorizados.","Salve apenas vídeos próprios ou autorizados."),13f))
        card.addView(button(t("Download MP4","Descargar MP4","Baixar MP4")){confirmDownload()})
        root.addView(label(t("My downloads","Mis descargas","Meus downloads"),20f))
        root.addView(button(t("Refresh","Actualizar","Atualizar")){refresh()})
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
            ids.add(manager.enqueue(req));persist();refresh()
        }catch(e:Exception){toast(t("Could not start download","No se pudo iniciar la descarga","Não foi possível iniciar o download"))}
    }
    private fun persist(){getPreferences(0).edit().putStringSet("ids",ids.map{it.toString()}.toSet()).apply()}
    private fun refresh(){
        list.removeAllViews()
        for(id in ids.toList()){
            manager.query(DownloadManager.Query().setFilterById(id)).use { c ->
                if(!c.moveToFirst()) return@use
                val status=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val done=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val title=c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE))
                list.addView(label(title+" · "+if(total>0) "${(done.toDouble()/total*100).toInt()}%" else "${done/1024} KB",14f))
                if(status==DownloadManager.STATUS_SUCCESSFUL) list.addView(button(t("Play","Reproducir","Reproduzir")){manager.getUriForDownloadedFile(id)?.let{play(it)}})
                else list.addView(label(if(status==DownloadManager.STATUS_FAILED)t("Failed","Fallida","Falhou") else t("Pending or downloading","Pendiente o descargando","Pendente ou baixando"),13f))
                list.addView(button(t("Remove","Eliminar","Remover")){AlertDialog.Builder(this).setMessage(t("Remove this download?","¿Eliminar esta descarga?","Remover este download?")).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok){_,_->manager.remove(id);ids.remove(id);persist();refresh()}.show()})
            }
        }
    }
    private fun play(uri:Uri){
        val video=VideoView(this);val dialog=Dialog(this);dialog.setContentView(video);val controller=MediaController(this);controller.setAnchorView(video);video.setMediaController(controller);video.setVideoURI(uri);dialog.setOnDismissListener{video.stopPlayback()};dialog.show();dialog.window?.setLayout(-1,-1);video.start()
    }
    private fun toast(s:String){Toast.makeText(this,s,Toast.LENGTH_LONG).show()}
}
