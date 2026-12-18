package pe.animetv;
import java.io.IOException;import java.util.*;import java.util.regex.*;
import okhttp3.HttpUrl;import okhttp3.Request;
import org.jsoup.Jsoup;import org.jsoup.nodes.*;import static pe.animetv.Models.*;
/** Independent WordPress adapter for HentaiTK; exposes the most stable tape servers (Byse and DoodStream). */
public final class HentaiTkSource implements Source {
    private final String endpoint;
    private final TimedCache<Detail> details=new TimedCache<>(48,300000);
    private final TimedCache<List<Anime>> listings=new TimedCache<>(16,120000);
    private final TimedCache<List<RecentEpisode>> recentCache=new TimedCache<>(1,120000);
    private final TimedCache<List<Server>> serversCache=new TimedCache<>(24,30000);
    private final TimedCache<Stream> streams=new TimedCache<>(8,90000);
    public HentaiTkSource(){this("https://hentaitk.net");}
    HentaiTkSource(String endpoint){this.endpoint=endpoint.replaceAll("/+$","");}
    public String id(){return "hentaitk";}public String name(){return "HentaiTK";}
    public String baseUrl(){return endpoint;}
    public List<String> defaultServers(){return List.of("Doodstream","Byse");}
    public boolean supportsPreload(){return true;}
    public boolean needsCardMetadata(){return false;}
    private Document document(String url)throws Exception{
        Request request=new Request.Builder().url(url).header("User-Agent",SourceNetwork.USER_AGENT).header("Accept","text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8").header("Accept-Language","es-ES,es;q=0.9").header("Referer",endpoint+"/").build();
        SourceHttp.Page page=SourceHttp.page(SourceNetwork.HTTP,request);if(page.code()<200||page.code()>=300)throw new IOException("HentaiTK: HTTP "+page.code());
        return Jsoup.parse(page.body(),endpoint+"/");
    }
    public List<Anime> catalog(String query,int page,Map<String,String> filters)throws Exception{
        if(page<1)return List.of();Map<String,String> selected=Map.copyOf(filters);String key=query.trim()+"|"+page+"|"+new TreeMap<>(selected);
        return listings.get(key,()->catalogUncached(query,page));
    }
    private List<Anime> catalogUncached(String query,int page)throws Exception{
        String url;
        if(!query.isBlank()){HttpUrl.Builder u=HttpUrl.get(endpoint+"/").newBuilder().addQueryParameter("s",query.trim());if(page>1)u.addQueryParameter("paged",String.valueOf(page));url=u.build().toString();}
        else url=endpoint+(page<=1?"/hentais/":"/hentais/page/"+page+"/");
        return parseCards(document(url));
    }
    static List<Anime> parseCards(Document d){
        LinkedHashMap<String,Anime> out=new LinkedHashMap<>();
        for(Element article:d.select("article")){
            Element link=article.selectFirst("h3.post-title a[href]");if(link==null)continue;HttpUrl href=HttpUrl.parse(link.absUrl("href"));if(href==null||!href.encodedPath().startsWith("/video/"))continue;
            String title=link.text().trim();if(title.isBlank())continue;Element image=article.selectFirst("img.wp-post-image");String imageUrl="";if(image!=null){String lazy=image.attr("data-src").trim();imageUrl=!lazy.isBlank()&&!lazy.startsWith("data:")?image.absUrl("data-src"):image.absUrl("src");if(imageUrl.startsWith("data:"))imageUrl="";}
            String canonical=href.newBuilder().query(null).fragment(null).build().toString();String classes=article.className();String type=classes.contains("categories-jav")?"JAV":classes.contains("categories-3d")?"3D":"Hentai";
            out.putIfAbsent(canonical,new Anime(title,canonical,imageUrl,type,""));
        }return List.copyOf(out.values());
    }
    public List<Filter> filters(){return List.of();}
    public Detail detail(Anime anime)throws Exception{return details.get(anime.url(),()->loadDetail(anime));}
    public Detail metadata(Anime anime)throws Exception{return detail(anime);}
    private Detail loadDetail(Anime anime)throws Exception{
        Document d=document(anime.url());Element heading=d.selectFirst("h1");String title=heading==null?"":heading.text().trim();if(title.isBlank())title=anime.title();
        Element og=d.selectFirst("meta[property=og:image]");String poster=og==null?"":og.attr("content");if(poster.isBlank()){Element image=d.selectFirst("img.wp-post-image");if(image!=null){String lazy=image.attr("data-src");poster=lazy.isBlank()?image.absUrl("src"):image.absUrl("data-src");}}
        Element entry=d.selectFirst(".video-details .post-entry");String description=entry==null?"":entry.text().trim();if(description.isBlank()){Element meta=d.selectFirst("meta[name=description]");description=meta==null?"":meta.attr("content").trim();}
        String year="";Matcher published=Pattern.compile("\"datePublished\"\\s*:\\s*\"(\\d{4})").matcher(d.html());if(published.find())year=published.group(1);
        HttpUrl href=HttpUrl.parse(anime.url());String canonical=href==null?anime.url():href.newBuilder().query(null).fragment(null).build().toString();
        Anime resolved=new Anime(title,canonical,poster,"Hentai","");Episode episode=new Episode("Episodio 1",canonical,poster);
        return new Detail(resolved,description,List.of(episode),List.of(),"Hentai",year,"","");
    }
    public List<Server> servers(Episode episode)throws Exception{return serversCache.get(episode.url(),()->{
        Document base=document(episode.url());Set<Integer> tapes=new LinkedHashSet<>();for(Element a:base.select("a[href*=\"?tape=\"]")){Matcher m=Pattern.compile("[?&]tape=(\\d+)").matcher(a.attr("href"));if(m.find())tapes.add(Integer.parseInt(m.group(1)));}
        LinkedHashMap<String,Server> out=new LinkedHashMap<>();
        for(int tape:List.of(3,5)){if(!tapes.contains(tape))continue;HttpUrl link=HttpUrl.parse(episode.url());if(link==null)continue;String page=link.newBuilder().setQueryParameter("tape",String.valueOf(tape)).build().toString();Document d=document(page);for(Element frame:d.select("iframe[src]")){String src=frame.absUrl("src");HttpUrl embed=HttpUrl.parse(src);if(embed==null||!embed.isHttps())continue;String host=embed.host(),name="";if(host.matches("(?:byse[a-z0-9-]*|bysekoze)\\.(?:com|co|to|net|site|org|xyz|cc|top|vip|online|io|me|tv|live|sx)"))name="Byse";else if(host.matches("(?:dood[a-z0-9-]*|doodstream)\\.(?:com|to|net|co|so|watch|bz|sh)"))name="Doodstream";if(name.isBlank())continue;out.putIfAbsent(name+"|"+src,new Server(name,src,"SUB"));break;}}
        return out.values().stream().sorted(Comparator.comparingInt(s->SourceServers.rank("hentaitk",s.name()))).toList();
    });}
    public Stream resolve(Server server,String episode)throws Exception{if(!defaultServers().contains(server.name()))throw new IOException("HentaiTK: servidor no disponible: "+server.name());return streams.get(server.url()+"|"+server.language()+"|"+episode,()->StreamExtractors.resolve(server,episode));}
    public void invalidate(Server server,String episode){streams.remove(server.url()+"|"+server.language()+"|"+episode);serversCache.remove(episode);}
    public List<RecentEpisode> recent()throws Exception{return recentCache.get("recent",()->{
        Document d=document(endpoint+"/");LinkedHashMap<String,RecentEpisode> out=new LinkedHashMap<>();
        for(Element article:d.select("article")){
            Element link=article.selectFirst("h3.post-title a[href]");if(link==null)continue;HttpUrl href=HttpUrl.parse(link.absUrl("href"));if(href==null||!href.encodedPath().startsWith("/video/"))continue;String title=link.text().trim();if(title.isBlank())continue;
            Element image=article.selectFirst("img.wp-post-image");String imageUrl="";if(image!=null){String lazy=image.attr("data-src").trim();imageUrl=!lazy.isBlank()&&!lazy.startsWith("data:")?image.absUrl("data-src"):image.absUrl("src");if(imageUrl.startsWith("data:"))imageUrl="";}
            String canonical=href.newBuilder().query(null).fragment(null).build().toString();Element date=article.selectFirst(".meta .date");String published=date==null?"":date.text().trim();Anime anime=new Anime(title,canonical,imageUrl,"Hentai","");
            out.putIfAbsent(canonical,new RecentEpisode(anime,new Episode("Episodio 1",canonical,imageUrl),published));if(out.size()>=20)break;
        }return List.copyOf(out.values());
    });}
    public List<CalendarEntry> calendar(){return List.of();}
}
