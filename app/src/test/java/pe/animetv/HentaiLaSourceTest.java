package pe.animetv;

import java.io.IOException;
import java.util.*;
import okhttp3.mockwebserver.*;
import org.jsoup.Jsoup;
import org.junit.*;
import static org.junit.Assert.*;
import static pe.animetv.Models.*;

public class HentaiLaSourceTest {
    private MockWebServer server;private HentaiLaSource source;
    @Before public void start()throws Exception{server=new MockWebServer();server.start();source=new HentaiLaSource(server.url("/").toString().replaceAll("/$",""));}
    @After public void stop()throws Exception{server.shutdown();}
    private void html(String body)throws Exception{server.enqueue(new MockResponse().setBody(body));}
    @Test public void detailParsesEmbeddedMetadataEpisodesAndArtwork()throws Exception{
        html("""
            <html><body><h1> Shachiku Cinderella</h1><script>
            data = [{type:"data",data:{media:{id:1148,categoryId:1,title:" Shachiku Cinderella",aka:{"ja-jp":"x"},genres:[{id:5,name:"Chikan",type:0,slug:"chikan",malId:null},{id:28,name:"Tetonas",type:0,slug:"tetonas",malId:null}],synopsis:"Sinopsis de prueba.",poster:null,backdrop:null,status:2,startDate:"2025-09-18",slug:"shachiku-cinderella",category:{id:1,name:"OVA",slug:"ova"},episodes:[{id:2891,number:2},{id:2972,number:1}],relations:[]}}],uses:{params:["slug"]}}];
            </script></body></html>
            """);
        Detail detail=source.detail(new Anime("Viejo",""+server.url("/media/shachiku-cinderella"),""));
        assertEquals("Shachiku Cinderella",detail.anime().title());assertEquals(server.url("/media/shachiku-cinderella").toString(),detail.anime().url());assertEquals("https://cdn.hentaila.com/covers/1148.jpg",detail.anime().image());
        assertEquals("https://cdn.hentaila.com/backdrops/1148.jpg",detail.backdrop());assertEquals("Sinopsis de prueba.",detail.description());assertEquals("OVA",detail.type());assertEquals("2025",detail.year());assertEquals("En emisión",detail.status());
        assertEquals(List.of("Chikan","Tetonas"),detail.genres().stream().map(Genre::name).toList());
        assertEquals(List.of("Episodio 1","Episodio 2"),detail.episodes().stream().map(Episode::name).toList());
        assertEquals(server.url("/media/shachiku-cinderella/1").toString(),detail.episodes().get(0).url());assertEquals("https://cdn.hentaila.com/screenshots/1148/1.jpg",detail.episodes().get(0).image());
        assertSame(detail,source.detail(detail.anime()));assertEquals(1,server.getRequestCount());
    }
    @Test public void catalogUsesSearchGenrePaginationAndCardFields()throws Exception{
        String page=article("Septem Charm Magical Kanan","septem-charm-magical-kanan","1211","OVA")+article("Natsuzuma","natsuzuma","1159","OVA")+"<script>pagination:{currentPage:2,recordsPerPage:20,totalPages:2,totalRecords:40}</script>";
        html("<html><body>"+page+"</body></html>");
        List<Anime> items=source.catalog("shachiku",2,Map.of("genre","tetonas"));
        assertEquals(2,items.size());assertEquals("Septem Charm Magical Kanan",items.get(0).title());assertEquals(server.url("/media/septem-charm-magical-kanan").toString(),items.get(0).url());assertEquals("https://cdn.hentaila.com/covers/1211.jpg",items.get(0).image());assertEquals("OVA",items.get(0).type());
        RecordedRequest request=server.takeRequest();assertEquals("/catalogo",request.getRequestUrl().encodedPath());assertEquals("2",request.getRequestUrl().queryParameter("page"));assertEquals("shachiku",request.getRequestUrl().queryParameter("search"));assertEquals("tetonas",request.getRequestUrl().queryParameter("genre"));
        html("<html><body>"+page+"</body></html>");assertTrue(source.catalog("",3,Map.of()).isEmpty());assertEquals("3",server.takeRequest().getRequestUrl().queryParameter("page"));
    }
    private static String article(String title,String slug,String id,String type){return "<article class=\"group/item\"><div><figure><img src=\"https://cdn.hentaila.com/covers/"+id+".jpg\"></figure><div class=\"bg-line text-xs\">"+type+"</div></div><header><h3> "+title+"</h3></header><a class=\"absolute\" href=\"/media/"+slug+"\"></a></article>";}
    @Test public void filtersComeFromEmbeddedGenreCatalog()throws Exception{
        html("<html><body><script>genres:{\"1\":{id:1,name:\"Tetonas\",type:0,slug:\"tetonas\",malId:null},\"2\":{id:2,name:\"Ahegao\",type:0,slug:\"ahegao\",malId:null}}</script></body></html>");
        List<Filter> filters=source.filters();assertEquals(1,filters.size());Filter genre=filters.get(0);assertEquals("genre",genre.key());assertEquals("Género",genre.label());assertEquals(List.of("","ahegao","tetonas"),genre.values());assertEquals(List.of("Todos","Ahegao","Tetonas"),genre.labels());
    }
    @Test public void episodeServersOnlyExposeSupportedHostsAndLanguages()throws Exception{
        html("""
            <html><body><script>episode:{id:1};embeds:{SUB:[{server:"VIP",url:"https://cdn.dotanborito.net/play/x"},{server:"Voe",url:"https://voe.sx/e/ok"},{server:"YourUpload",url:"https://www.yourupload.com/embed/y"},{server:"StreamWish",url:"https://ghbrisk.com/e/x"},{server:"MP4Upload",url:"https://www.mp4upload.com/embed-z.html"},{server:"Mega",url:"https://mega.nz/embed/abc#key"}],LAT:[{server:"Voe",url:"https://voe.sx/e/lat"}]},downloads:{SUB:[]}}</script></body></html>
            """);
        List<Server> servers=source.servers(new Episode("1",server.url("/media/test/1").toString()));
        assertEquals(List.of("VIP","Voe","Voe","MP4Upload","Mega","Streamwish","YourUpload"),servers.stream().map(Server::name).toList());assertEquals(List.of("SUB","SUB","LAT","SUB","SUB","SUB","SUB"),servers.stream().map(Server::language).toList());
        Stream vip=source.resolve(new Server("VIP","https://cdn.dotanborito.net/play/2999c1fb71262964266405a934f1eebe","SUB"),"ep");assertEquals("https://cdn.dotanborito.net/m3u8/2999c1fb71262964266405a934f1eebe",vip.url());assertEquals("application/x-mpegURL",vip.mimeType());
        try{source.resolve(new Server("Netu","https://hqq.ac/e/x","SUB"),"ep");fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("servidor no disponible"));}
        try{source.servers(new Episode("1",server.url("/media/broken/1").toString()));fail();}catch(IOException expected){assertNotNull(expected.getMessage());}
    }
    @Test public void missingEmbeddedServersAndChallengeFailClearly()throws Exception{
        try{HentaiLaSource.parseServerData("episode:{}");fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("faltan servidores"));}
        html("<html><head><title>Just a moment...</title></head><body></body></html>");
        try{source.recent();fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("verificación web"));}
    }
    @Test public void recentParsesHubEpisodeCardsAndSkipsAnimeOnlyCards()throws Exception{
        html("""
            <html><body><article><div><figure><img src="https://cdn.hentaila.com/thumbnails/1232.jpg"></figure><div class="bg-line">Episodio <span>8</span></div><span>hace 2 días</span></div><header><div>Mouse Cursor</div></header><a href="/media/mouse-cursor/8"></a></article>
            <article><div><img src="https://cdn.hentaila.com/covers/1148.jpg"></div><header><h3>Hero</h3></header><a href="/media/shachiku-cinderella"></a></article></body></html>
            """);
        List<RecentEpisode> items=source.recent();assertEquals(1,items.size());RecentEpisode item=items.get(0);assertEquals("Mouse Cursor",item.anime().title());assertEquals(server.url("/media/mouse-cursor").toString(),item.anime().url());assertEquals("https://cdn.hentaila.com/covers/1232.jpg",item.anime().image());
        assertEquals("Episodio 8",item.episode().name());assertEquals(server.url("/media/mouse-cursor/8").toString(),item.episode().url());assertEquals("https://cdn.hentaila.com/thumbnails/1232.jpg",item.episode().image());assertEquals("hace 2 días",item.published());
    }
    @Test public void helpersHandleUnicodeAndServerNames(){
        assertEquals("Sin \"comillas\" y línea",HentaiLaSource.unescapeJs("Sin \\\"comillas\\\" y l\\u00ednea"));
        assertEquals("Voe",HentaiLaSource.serverName("voe"));assertEquals("VIP",HentaiLaSource.serverName("VIP"));assertEquals("Streamwish",HentaiLaSource.serverName("StreamWish"));assertEquals("",HentaiLaSource.serverName("Netu"));assertEquals("SUB",HentaiLaSource.language("sub"));assertEquals("CAST",HentaiLaSource.language("ESP"));assertNull(HentaiLaSource.language("XXX"));
    }
}
