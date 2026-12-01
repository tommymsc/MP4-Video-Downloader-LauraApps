package com.lauraapps.mp4downloader

import java.net.URI
import java.util.Locale

object LinkRules {
    private val denied=setOf("youtube.com","youtu.be","googlevideo.com","youtube-nocookie.com","youtube.googleapis.com")
    fun allowed(value:String):Boolean=runCatching{
        val u=URI(value.trim())
        val host=u.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return false
        u.scheme.equals("https",true) && u.userInfo==null && host.contains('.') &&
            denied.none{host==it || host.endsWith("."+it)} &&
            u.path.orEmpty().endsWith(".mp4",true) && (u.port==-1 || u.port==443)
    }.getOrDefault(false)
    fun extract(text:String):String? {
        val input=text.take(32768).trim()
        if(allowed(input))return input
        return Regex("https://[^\\s<>\\u0022\\u0027]+",RegexOption.IGNORE_CASE)
            .findAll(input).take(50).map { it.value.trimEnd('.',',',';',')',']','}') }
            .firstOrNull { allowed(it) }
    }
    fun fileName(value:String,stamp:Long):String{
        val stem=runCatching{URI(value).path.substringAfterLast('/').dropLast(4)}.getOrDefault("video")
            .replace(Regex("[^a-zA-Z0-9_-]"),"_").take(55).ifBlank{"video"}
        return stem+"_"+stamp+".mp4"
    }
}
