package pe.animetv;
import okhttp3.mockwebserver.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class Mp4UploadTest {
 @Test public void extractsDirectPlayerSourceWithQuery(){assertEquals("https://cdn.example/video.mp4?token=abc&x=1",NativeStreams.mp4uploadUrl("player.src({src: 'https://cdn.example/video.mp4?token=abc&amp;x=1',type:'video/mp4'});"));}
 @Test public void decodesPackedSourceWithoutExecutingJavascript(){String packed="eval(function(p,a,c,k,e,d){return p;}('0.1({2:\"3://4/5.6\"})',7,7,'player|src|src|https|example.org|video|mp4'.split('|'),0,{}))";assertEquals("https://example.org/video.mp4",NativeStreams.mp4uploadUrl(PackedScript.decode(packed)));}
 @Test public void missingVideoDoesNotReturnAnUnrelatedLink(){assertEquals("",NativeStreams.mp4uploadUrl("window.location='https://ads.example/';"));}
 @Test public void currentMarkupWithDirectVideoTagIsResolved()throws Exception{
  MockWebServer server=new MockWebServer();server.start();
  try{
   server.enqueue(new MockResponse().setBody("<html><body><div id='m4w'><video-player><media-container data-code='yax6twnzi0db'><video src=\"https://a2.mp4upload.com:183/d/evostbdv/video.mp4\" poster=\"https://a2.mp4upload.com/i/03193/yax6twnzi0db.jpg\" preload=\"metadata\" playsinline></video></media-container></video-player></div></body></html>"));
   Models.Stream stream=NativeStreams.mp4upload(server.url("/embed-yax6twnzi0db.html").toString(),"https://animeav1.com/");
   assertEquals("https://a2.mp4upload.com:183/d/evostbdv/video.mp4",stream.url());assertEquals("video/mp4",stream.mimeType());
  }finally{server.shutdown();}
 }
 @Test public void legacyPackedPlayerStillWorksWithoutVideoTag()throws Exception{
  MockWebServer server=new MockWebServer();server.start();
  try{
   String packed="eval(function(p,a,c,k,e,d){return p;}('0.1({2:\"3://4/5.6\"})',7,7,'player|src|src|https|example.org|video|mp4'.split('|'),0,{}))";
   server.enqueue(new MockResponse().setBody("<html><body><script>"+packed+"</script></body></html>"));
   Models.Stream stream=NativeStreams.mp4upload(server.url("/embed-old.html").toString(),"https://animeav1.com/");
   assertEquals("https://example.org/video.mp4",stream.url());
  }finally{server.shutdown();}
 }
 @Test public void nonHttpsVideoTagIsIgnored()throws Exception{
  org.jsoup.nodes.Document insecure=org.jsoup.Jsoup.parse("<video src='http://a2.mp4upload.com/video.mp4'></video>","https://www.mp4upload.com/embed-x.html");
  assertEquals("",NativeStreams.videoTagUrl(insecure));
  org.jsoup.nodes.Document relative=org.jsoup.Jsoup.parse("<video src='/video.mp4'></video>","https://www.mp4upload.com/embed-x.html");
  assertEquals("",NativeStreams.videoTagUrl(relative));
 }
}
