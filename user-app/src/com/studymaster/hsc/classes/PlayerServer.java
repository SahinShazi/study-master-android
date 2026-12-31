package com.studymaster.hsc.classes;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Locale;

/**
 * Tiny localhost server serving the YouTube IFrame player page.
 * Loading the player from a data: URL gives the page an opaque origin,
 * which makes YouTube reject the embed (Error 152 "video unavailable").
 * Serving from http://127.0.0.1 gives a real, consistent origin matching
 * the playerVars.origin value, so embeddable videos play normally.
 */
public class PlayerServer {
    private static PlayerServer instance;
    private ServerSocket server;
    private int port = -1;
    public volatile String videoId = "";
    public volatile long startAt = 0;
    public volatile boolean captionsOn = false;
    public volatile String quality = "";

    public static synchronized PlayerServer get() {
        if (instance == null) {
            instance = new PlayerServer();
            instance.start();
        }
        return instance;
    }

    private void start() {
        Thread acceptThread = new Thread(() -> {
            try {
                server = new ServerSocket(0);
                port = server.getLocalPort();
                while (true) {
                    final Socket sock = server.accept();
                    Thread h = new Thread(() -> handle(sock)); h.setDaemon(true); h.start();
                }
            } catch (Exception ignored) {}
        });
        acceptThread.setDaemon(true);
        acceptThread.start();
        // wait briefly for bind
        long deadline = System.currentTimeMillis() + 3000;
        while (port < 0 && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(30); } catch (InterruptedException ignored) {}
        }
    }

    public String url() { return "http://127.0.0.1:" + port + "/"; }
    public String origin() { return "http://127.0.0.1:" + port; }

    private void handle(Socket sock) {
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(sock.getInputStream(), "UTF-8"));
            String line;
            while ((line = in.readLine()) != null && !line.isEmpty()) { /* consume headers */ }
            String html = buildHtml(videoId, startAt);
            byte[] body = html.getBytes("UTF-8");
            OutputStream out = sock.getOutputStream();
            String head = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                    + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
            out.write(head.getBytes("UTF-8"));
            out.write(body);
            out.flush();
            sock.close();
        } catch (Exception ignored) {}
    }

    private String safeQuality() {
        String q = quality == null ? "" : quality.replaceAll("[^A-Za-z0-9]", "");
        return q;
    }

    private String buildHtml(String vid, long startAt) {
        String safeVid = vid == null ? "" : vid.replaceAll("[^A-Za-z0-9_-]", "");
        return "<!DOCTYPE html><html><head><meta name='viewport' content='width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no'>"
                + "<style>html,body{margin:0;padding:0;background:#000;width:100%;height:100%;overflow:hidden;position:fixed;top:0;left:0}"
                + "#p{position:fixed;top:0;left:0;width:100%;height:100%;overflow:hidden;background:#000}"
                + "iframe{position:fixed!important;top:0!important;left:0!important;width:100%!important;height:100%!important;border:0!important;display:block!important}</style></head><body>"
                + "<div id='p'></div>"
                + "<script src='https://www.youtube.com/iframe_api'></script>"
                + "<script>var player;var ccOn=" + captionsOn + ";var desiredQuality='" + safeQuality() + "';var desiredRate=1;var lastState=-1;var availQ=[];var lastQJson='';var lastRJson='';var lastQForce=0;function onYouTubeIframeAPIReady(){player=new YT.Player('p',{width:'100%',height:'100%',videoId:'" + safeVid + "',playerVars:{playsinline:1,rel:0,modestbranding:1,enablejsapi:1,controls:0,fs:0,disablekb:1,iv_load_policy:3,cc_load_policy:0,autohide:1,showinfo:0,origin:'" + origin() + "'},events:{onReady:function(e){try{e.target.seekTo(" + startAt + ",true);}catch(x){} window.AndroidBridge.ready(" + startAt + ");try{applyCaptionState();resizePlayer();applyQuality();reportRates();reportQualities();}catch(x){}},onStateChange:onState,onError:onErr,onPlaybackQualityChange:function(e){try{reportQualities();}catch(x){}}}});}"
                + "function onState(e){lastState=e.data;window.AndroidBridge.state(e.data);if(e.data===1){try{applyCaptionState();resizePlayer();reassertRate();applyQuality();reportRates();reportQualities();}catch(x){}}}"
                + "function onErr(e){window.AndroidBridge.error(e.data);}"
                + "function playVideo(){if(player&&player.playVideo)player.playVideo();}"
                + "function pauseVideo(){if(player&&player.pauseVideo)player.pauseVideo();}"
                + "function seekToSec(s){if(player&&player.seekTo)player.seekTo(s,true);}"
                + "function seekBy(d){if(player&&player.getCurrentTime)player.seekTo(player.getCurrentTime()+d,true);}"
                + "function clampRate(s){try{if(player&&player.getAvailablePlaybackRates){var r=player.getAvailablePlaybackRates();if(r&&r.length){var best=null;for(var i=0;i<r.length;i++){if(r[i]<=s+0.001&&(best===null||r[i]>best))best=r[i];}if(best===null){best=r[0];for(var j=0;j<r.length;j++){if(r[j]<best)best=r[j];}}return best;}}}catch(e){}return s;}"
                + "function setSpeed(s){desiredRate=clampRate(s);try{if(player&&player.setPlaybackRate)player.setPlaybackRate(desiredRate);}catch(e){}reportRates();}"
                + "function reassertRate(){try{if(player&&player.getPlaybackRate&&(lastState===1||lastState===3)){var cur=player.getPlaybackRate();if(cur!==undefined&&cur!==null&&Math.abs(cur-desiredRate)>0.001)player.setPlaybackRate(desiredRate);}}catch(e){}}"
                + "function reportRates(){try{if(player&&player.getAvailablePlaybackRates){var r=player.getAvailablePlaybackRates();if(r&&r.length){var j=JSON.stringify(r);if(j!==lastRJson){lastRJson=j;window.AndroidBridge.rates(j);}}}}catch(e){}}"
                + "function reportQualities(){try{if(player&&player.getAvailableQualityLevels){var a=player.getAvailableQualityLevels();if(a&&a.length){var j=JSON.stringify(a);if(j!==lastQJson){lastQJson=j;availQ=a;window.AndroidBridge.qualities(j);}}}}catch(e){}}"
                + "function pickHighestAvail(){var rank={small:0,medium:1,large:2,hd720:3,hd1080:4,hd1440:5,hd2160:6,highres:7};var best=null,br=-1;for(var i=0;i<availQ.length;i++){var rr=rank[availQ[i]];if(rr!==undefined&&rr>br){br=rr;best=availQ[i];}}return best||'highres';}"
                + "function applyQuality(){if(!player)return;reportQualities();var t=desiredQuality;if(!t||t==='auto')t='highres';try{if(availQ.length&&t!=='highres'&&availQ.indexOf(t)<0)t=pickHighestAvail();}catch(e){}try{if(player.setPlaybackQualityRange)player.setPlaybackQualityRange(t,t);}catch(e){}try{if(player.setPlaybackQuality)player.setPlaybackQuality(t);}catch(e){}}"
                + "function setQuality(q){desiredQuality=q||'';applyQuality();}"
                + "function qWatchdog(){try{if(!player||!desiredQuality||desiredQuality==='auto')return;if(!availQ.length||availQ.indexOf(desiredQuality)<0)return;var now=Date.now();if(now-lastQForce<3000)return;var cur=player.getPlaybackQuality?player.getPlaybackQuality():null;if(cur&&cur!=='auto'&&cur!==desiredQuality){lastQForce=now;applyQuality();}}catch(e){}}"
                + "function setCaptions(on){ccOn=on;try{if(!player)return;if(on){var lang='bn';try{var tracks=player.getOption?player.getOption('captions','tracklist'):null;if(tracks&&tracks.length){var f=false;for(var i=0;i<tracks.length;i++){if(tracks[i].languageCode==='bn'){f=true;break;}}if(!f)lang=tracks[0].languageCode;}}catch(x){}player.setOption('captions','track',{languageCode:lang});}else if(player.unloadModule){player.unloadModule('captions');}}catch(e){}}"
                + "function applyCaptionState(){try{if(ccOn)setCaptions(true);else if(player&&player.unloadModule)player.unloadModule('captions');}catch(e){}}"
                + "function resizePlayer(){try{var w=Math.max(1,document.documentElement.clientWidth||window.innerWidth||1);var h=Math.max(1,document.documentElement.clientHeight||window.innerHeight||1);if(player&&player.setSize)player.setSize(w,h);var f=document.querySelector('iframe');if(f){f.style.width='100%';f.style.height='100%';f.style.top='0';f.style.left='0';f.style.position='fixed';}var p=document.getElementById('p');if(p){p.style.width='100%';p.style.height='100%';}}catch(e){}}"
                + "window.addEventListener('resize',function(){try{resizePlayer();}catch(e){}});"
                + "setInterval(function(){try{if(player&&player.getCurrentTime){window.AndroidBridge.time(player.getCurrentTime(),player.getDuration()||0);}}catch(e){}try{reassertRate();reportRates();reportQualities();qWatchdog();}catch(e){}},500);"
                + "</script></body></html>";
    }

    public static String fmtUnused() { return String.format(Locale.US, "%d", 0); }
}
