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
    private val platforms=linkedMapOf(
        "Pinterest" to listOf("pinterest.com","pinterest.es","pinterest.co.uk","pinterest.de","pinterest.fr","pinterest.ca","pinterest.com.mx","pinterest.com.br","pin.it","pinimg.com"),
        "TikTok" to listOf("tiktok.com"),
        "Instagram" to listOf("instagram.com","instagr.am"),
        "Facebook" to listOf("facebook.com","fb.watch","fb.com"),
        "X / Twitter" to listOf("x.com","twitter.com","t.co"),
        "WhatsApp" to listOf("whatsapp.com","wa.me"),
        "Reddit" to listOf("reddit.com","redd.it"),
        "Vimeo" to listOf("vimeo.com"),
        "Dailymotion" to listOf("dailymotion.com","dai.ly"),
        "Threads" to listOf("threads.net","threads.com"),
        "Snapchat" to listOf("snapchat.com"),
        "Twitch" to listOf("twitch.tv"),
        "Telegram" to listOf("t.me","telegram.me"),
        "Tumblr" to listOf("tumblr.com"),
        "Bluesky" to listOf("bsky.app")
    )
    fun platform(value:String):String?=runCatching{
        val u=URI(value.trim())
        val host=u.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return null
        if(!u.scheme.equals("https",true)||u.userInfo!=null||(u.port!=-1&&u.port!=443))return null
        if(denied.any{host==it||host.endsWith("."+it)})return null
        platforms.entries.firstOrNull{(_,domains)->domains.any{host==it||host.endsWith("."+it)}}?.key
    }.getOrNull()
    fun recognize(text:String):String?{
        val input=text.take(32768).trim()
        if(allowed(input)||platform(input)!=null)return input
        return Regex("https://[^\\s<>\\u0022\\u0027]+",RegexOption.IGNORE_CASE).findAll(input).take(50)
            .map{it.value.trimEnd('.',',',';',')',']','}')}.firstOrNull{allowed(it)||platform(it)!=null}
    }
    fun fileName(value:String,stamp:Long):String{
        val stem=runCatching{URI(value).path.substringAfterLast('/').dropLast(4)}.getOrDefault("video")
            .replace(Regex("[^a-zA-Z0-9_-]"),"_").take(55).ifBlank{"video"}
        return stem+"_"+stamp+".mp4"
    }
}
