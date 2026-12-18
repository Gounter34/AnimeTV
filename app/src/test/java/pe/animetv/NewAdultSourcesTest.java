package pe.animetv;
import java.nio.charset.StandardCharsets;import java.util.*;
import okhttp3.mockwebserver.*;import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.Config;
import static org.junit.Assert.*;import static pe.animetv.Models.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=28)
public class NewAdultSourcesTest {
    private static void html(MockWebServer server,String body){server.enqueue(new MockResponse().setBody(body));}
    @Test public void hentaiJkCatalogRecentFiltersAndDetailWork()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.start();HentaiJkSource source=new HentaiJkSource(server.url("/").toString().replaceAll("/$",""));
            html(server,"<form action=\"/directorio\"><select name=\"genero\"><option value=\"\">Sin género</option><option value=\"accion\">Accion</option><option value=\"ova\">Ova</option></select><select name=\"filtro\"><option value=\"\">Por fecha</option><option value=\"views\">Por views</option></select></form><a href=\"/shachiku/\" class=\"dir-card\"><img src=\"https://cdn.test/cover.jpg\"><h2 class=\"dir-card-title\"> Shachiku </h2><div class=\"dir-card-meta\"><span>6K views · OVA</span></div><div class=\"dir-card-submeta\">En emision</div></a>");
            List<Anime> items=source.catalog("",2,Map.of("genre","accion","sort","views"));
            RecordedRequest req=server.takeRequest();assertEquals("/directorio",req.getRequestUrl().encodedPath());assertEquals("2",req.getRequestUrl().queryParameter("p"));assertEquals("accion",req.getRequestUrl().queryParameter("genero"));assertEquals("views",req.getRequestUrl().queryParameter("filtro"));
            assertEquals(1,items.size());assertEquals("Shachiku",items.get(0).title());assertEquals(server.url("/shachiku/").toString(),items.get(0).url());assertEquals("OVA",items.get(0).type());assertEquals("En emisión",items.get(0).status());
            html(server,"<form action=\"/directorio\"><select name=\"genero\"><option value=\"\">Sin género</option><option value=\"accion\">Accion</option></select><select name=\"filtro\"><option value=\"\">Por fecha</option><option value=\"views\">Por views</option></select></form>");
            List<Filter> filters=source.filters();assertEquals(2,filters.size());assertEquals(List.of("","accion"),filters.get(0).values());assertEquals("Género",filters.get(0).label());
            html(server,"<a href=\"/saimin-class/1/\" class=\"ref-card\"><img src=\"https://cdn.test/thumb.jpg\" data-animepic=\"https://cdn.test/poster.jpg\"><h3 class=\"ref-card-title\">Saimin Class</h3></a>");
            List<RecentEpisode> recent=source.recent();assertEquals(1,recent.size());assertEquals("Saimin Class",recent.get(0).anime().title());assertEquals(server.url("/saimin-class/").toString(),recent.get(0).anime().url());assertEquals("https://cdn.test/poster.jpg",recent.get(0).anime().image());assertEquals("Episodio 1",recent.get(0).episode().name());assertEquals(server.url("/saimin-class/1/").toString(),recent.get(0).episode().url());
            String detailHtml="<h1 class=\"anid-title\">Shachiku Cinderella</h1><img class=\"anid-poster-img\" src=\"https://cdn.test/poster.jpg\"><p class=\"anid-synopsis\">Sinopsis prueba</p><div class=\"anid-meta-line\"><span>OVA</span><span>•</span><span>En emision</span></div><div data-anime=\"776\"></div><meta name=\"csrf-token\" content=\"token123\">";
            html(server,detailHtml);html(server,"{\"current_page\":1,\"last_page\":2,\"data\":[{\"number\":2,\"image\":\"jkvideo_2.jpg\"},{\"number\":1,\"image\":\"jkvideo_1.jpg\"}]}");html(server,"{\"current_page\":2,\"last_page\":2,\"data\":[{\"number\":3,\"image\":\"jkvideo_3.jpg\"}]}");
            Detail detail=source.detail(new Anime("x",server.url("/shachiku/").toString(),""));assertEquals("Shachiku Cinderella",detail.anime().title());assertEquals("OVA",detail.type());assertEquals("En emisión",detail.status());assertEquals("Sinopsis prueba",detail.description());assertEquals(List.of("Episodio 1","Episodio 2","Episodio 3"),detail.episodes().stream().map(Episode::name).toList());assertEquals(server.url("/shachiku/1/").toString(),detail.episodes().get(0).url());
            server.takeRequest();server.takeRequest();server.takeRequest();RecordedRequest epReq=server.takeRequest();assertEquals("/ajax/episodes/776/1",epReq.getRequestUrl().encodedPath());assertTrue(epReq.getBody().readUtf8().contains("_token=token123"));assertEquals("/ajax/episodes/776/2",server.takeRequest().getRequestUrl().encodedPath());
        }
    }
    @Test public void hentaiJkServersFilterSupportedAndSkipCustomPlayers()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.start();String remote=Base64.getEncoder().encodeToString("https://mega.nz/embed/abc#key".getBytes(StandardCharsets.UTF_8));
            String html="<script>var servers = [{\"remote\":\""+remote+"\",\"server\":\"Mega\",\"lang\":1},{\"remote\":\"aHR0cHM6Ly92b2Uuc3gvZS94\",\"server\":\"VOE\",\"lang\":1},{\"remote\":\"aHR0cHM6Ly9zdHJlYW10YXBlLmNvbS9lL3g=\",\"server\":\"Streamtape\",\"lang\":1}];</script>";
            html(server,html);HentaiJkSource source=new HentaiJkSource(server.url("/").toString().replaceAll("/$",""));
            List<Server> servers=source.servers(new Episode("1",server.url("/saimin-class/1/").toString()));
            assertEquals(List.of("Voe","Mega"),servers.stream().map(Server::name).toList());assertEquals(List.of("https://voe.sx/e/x","https://mega.nz/embed/abc#key"),servers.stream().map(Server::url).toList());
            assertEquals("Mega",HentaiJkSource.serverName("mega"));assertEquals("",HentaiJkSource.serverName("Streamtape"));
        }
    }
    @Test public void hentaiTkParsesCatalogDetailAndStableTapeServers()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.start();String base=server.url("/").toString().replaceAll("/$","");HentaiTkSource source=new HentaiTkSource(base);
            html(server,"<article class=\"post-1 video hentry categories-hentais\"><h3 class=\"post-title\"><a href=\"/video/uno/\">Uno</a></h3><img class=\"wp-post-image\" data-src=\"https://cdn.test/uno.jpg\"></article>");
            List<Anime> catalog=source.catalog("",1,Map.of());assertEquals(1,catalog.size());assertEquals("Uno",catalog.get(0).title());assertEquals(base+"/video/uno/",catalog.get(0).url());assertEquals("https://cdn.test/uno.jpg",catalog.get(0).image());assertEquals("Hentai",catalog.get(0).type());
            assertEquals("/hentais/",server.takeRequest().getRequestUrl().encodedPath());
            html(server,"<article class=\"post-2 video hentry categories-jav\"><h3 class=\"post-title\"><a href=\"/video/dos/\">Dos</a></h3><img class=\"wp-post-image\" src=\"https://cdn.test/dos.jpg\"></article>");
            List<Anime> search=source.catalog("dos",2,Map.of());assertEquals(1,search.size());RecordedRequest searchReq=server.takeRequest();assertEquals("dos",searchReq.getRequestUrl().queryParameter("s"));assertEquals("2",searchReq.getRequestUrl().queryParameter("paged"));assertEquals("JAV",search.get(0).type());
            String video="<h1>Uno</h1><meta property=\"og:image\" content=\"https://cdn.test/poster.jpg\"><div class=\"video-details\"><div class=\"post-entry\"><p>Sinopsis</p></div></div><script>\"datePublished\":\"2026-10-12T00:00:00+00:00\"</script>";
            html(server,video);Detail detail=source.detail(new Anime("x",base+"/video/uno/",""));assertEquals("Uno",detail.anime().title());assertEquals("2026",detail.year());assertEquals("https://cdn.test/poster.jpg",detail.anime().image());assertEquals("Sinopsis",detail.description());assertEquals(1,detail.episodes().size());
            html(server,"<ul><a href=\"/video/uno/?tape=3\">3</a><a href=\"/video/uno/?tape=5\">5</a></ul>");
            html(server,"<iframe src=\"https://bysebuho.com/e/abc\"></iframe>");html(server,"<iframe src=\"https://dood.to/e/xyz\"></iframe>");
            List<Server> servers=source.servers(new Episode("1",base+"/video/uno/"));assertEquals(List.of("Doodstream","Byse"),servers.stream().map(Server::name).toList());assertEquals("https://dood.to/e/xyz",servers.get(0).url());assertEquals("https://bysebuho.com/e/abc",servers.get(1).url());
            server.takeRequest();server.takeRequest();assertEquals("tape=3",server.takeRequest().getRequestUrl().query());
        }
    }
    @Test public void av123ParsesCardsDetailEscapedEpisodesAndSingleServer()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.start();String base=server.url("/").toString().replaceAll("/$","");Av123Source source=new Av123Source(base);
            html(server,"<div class=\"card\"><a class=\"card__cover\" href=\"/en/v/start-690\"><img class=\"card__img\" src=\"https://cdn.test/start.jpg\"></a><h3 class=\"card__title\"><a class=\"card__link\" href=\"/en/v/start-690\">START-690</a></h3></div>");
            List<Anime> cat=source.catalog("",2,Map.of());assertEquals(1,cat.size());assertEquals("START-690",cat.get(0).title());assertEquals(base+"/en/v/start-690",cat.get(0).url());assertEquals("JAV",cat.get(0).type());RecordedRequest req=server.takeRequest();assertEquals("/en/new",req.getRequestUrl().encodedPath());assertEquals("2",req.getRequestUrl().queryParameter("page"));
            html(server,"<div class=\"card\"><a class=\"card__cover\" href=\"/en/v/jur-1\"><img class=\"card__img\" src=\"x.jpg\"></a><h3 class=\"card__title\"><a class=\"card__link\" href=\"/en/v/jur-1\">JUR</a></h3></div>");
            List<Anime> search=source.catalog("jur",1,Map.of());assertEquals(1,search.size());RecordedRequest sreq=server.takeRequest();assertEquals("/en/search",sreq.getRequestUrl().encodedPath());assertEquals("jur",sreq.getRequestUrl().queryParameter("keyword"));
            String json="[{\"number\":1,\"name\":\"1\",\"url\":\"https://sadie-shop.site/e/abc?poster=x\"}]";
            String bs="\\";String encoded=json.replace("\"",bs+"u0022").replace("/",bs+"/");
            String detailHtml="<h1 class=\"watch__title\">START-690</h1><div class=\"player\" style=\"background-image:url('https://cdn.test/cover.jpg')\"></div><p class=\"watch__desc-text\">Descripción</p><div x-data=\"player(JSON.parse('"+encoded+"'), 1, 'x')\"></div>";
            html(server,detailHtml);Detail detail=source.detail(new Anime("x",base+"/en/v/start-690",""));assertEquals("START-690",detail.anime().title());assertEquals("Descripción",detail.description());assertEquals("https://cdn.test/cover.jpg",detail.anime().image());assertEquals(1,detail.episodes().size());assertEquals("Episodio 1",detail.episodes().get(0).name());assertEquals("https://sadie-shop.site/e/abc?poster=x",detail.episodes().get(0).url());
            List<Server> servers=source.servers(detail.episodes().get(0));assertEquals(1,servers.size());assertEquals("123AV",servers.get(0).name());assertEquals("https://sadie-shop.site/e/abc?poster=x",servers.get(0).url());
            assertEquals("https://embed.test/stream?poster=x&id=abc",T4EmbedStreams.streamUrl("https://embed.test/e/abc?poster=x"));
            assertEquals("https://cdn.test/video.m3u8",T4EmbedStreams.parse("{\"media\":{\"stream\":\"https://cdn.test/video.m3u8\"}}","https://embed.test/e/abc").url());
            assertEquals("https://cdn.dotanborito.net/m3u8/2999",VipStreams.direct("https://cdn.dotanborito.net/play/2999"));
            try{T4EmbedStreams.streamUrl("https://embed.test/not-a-player");fail();}catch(java.io.IOException expected){}
        }
    }
}
