package com.lauraapps.mp4downloader
import org.junit.Test
import org.junit.Assert.*
class LinkRulesTest {
    @Test fun acceptsHttpsMp4(){assertTrue(LinkRules.allowed("https://example.org/media/clip.MP4?token=abc"))}
    @Test fun rejectsYoutube(){for(host in listOf("youtube.com","www.youtube.com","youtu.be","a.googlevideo.com","youtube.com."))assertFalse(LinkRules.allowed("https://"+host+"/video.mp4"))}
    @Test fun rejectsUnsafe(){for(url in listOf("http://example.org/a.mp4","https://a:b@example.org/a.mp4","https://example.org/watch","file:///a.mp4","https://example.org:8080/a.mp4"))assertFalse(LinkRules.allowed(url))}
    @Test fun safeFileName(){assertEquals("my_video_123.mp4",LinkRules.fileName("https://example.org/my%20video.mp4",123))}
    @Test fun extractsSharedText(){assertEquals("https://example.org/clip.mp4?x=1",LinkRules.extract("Watch this: https://example.org/clip.mp4?x=1\nEnjoy!"))}
    @Test fun ignoresUnsupported(){assertNull(LinkRules.extract("hello https://youtu.be/video.mp4"));assertNull(LinkRules.extract(""));assertNull(LinkRules.extract("https://example.org/watch"))}
    @Test fun picksCompatibleLink(){assertEquals("https://example.org/a.mp4",LinkRules.extract("https://youtube.com/a.mp4 https://example.org/a.mp4."))}
    @Test fun socialRecognition(){
        val examples=mapOf("https://pin.it/abc" to "Pinterest","https://www.pinterest.com/pin/123/" to "Pinterest","https://vm.tiktok.com/abc" to "TikTok","https://www.instagram.com/reel/abc/" to "Instagram","https://fb.watch/abc" to "Facebook","https://x.com/user/status/123" to "X / Twitter","https://wa.me/123" to "WhatsApp","https://vimeo.com/123" to "Vimeo","https://redd.it/abc" to "Reddit","https://dai.ly/abc" to "Dailymotion")
        for((url,name) in examples){assertEquals(name,LinkRules.platform(url));assertEquals(url,LinkRules.recognize("Shared video: "+url));assertFalse(LinkRules.allowed(url))}
    }
    @Test fun rejectsImpersonation(){
        for(url in listOf("https://pinterest.com.evil.org/pin/123","https://youtube.com/watch?v=abc","https://pin.it@evil.org/abc","http://pin.it/abc"))assertNull(LinkRules.recognize(url))
    }
}
