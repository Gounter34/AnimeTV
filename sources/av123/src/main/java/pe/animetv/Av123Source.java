package pe.animetv;
import java.io.IOException;import java.util.*;import java.util.regex.*;
import okhttp3.HttpUrl;import okhttp3.Request;
import org.json.*;import org.jsoup.Jsoup;import org.jsoup.nodes.*;import static pe.animetv.Models.*;
/** Independent adapter for 123AV's server-rendered catalogue and single rotating T4 embed player. */
public final class Av123Source implements Source {
    private final String endpoint;
    private final TimedCache<Detail> details=new TimedCache<>(48,300000);
    private final TimedCache<List<Anime>> listings=new TimedCache<>(16,120000);
    private final TimedCache<List<RecentEpisode>> recentCache=new TimedCache<>(1,120000);
    private final TimedCache<List<Server>> serverCache=new TimedCache<>(24,30000);
    private final TimedCache<Stream> streams=new TimedCache<>(8,90000);
    public Av123Source(){this("https://123av.com");}
    Av123Source(String endpoint){this.endpoint=endpoint.replaceAll("/+$","");}
    public String id(){return "123av";}public String name(){return "123AV";}
    public String baseUrl(){return endpoint+"/en";}
    public List<String> defaultServers(){return List.of("123AV");}
    public boolean supportsPreload(){return true;}
    public boolean needsCardMetadata(){return false;}
    private Document document(String url)throws Exception{
        Request request=new Request.Builder().url(url).header("User-Agent",SourceNetwork.USER_AGENT).header("Accept-Language","es-ES,es;q=0.9,en;q=0.8").header("Referer",endpoint+"/en").build();
        SourceHttp.Page page=SourceHttp.page(SourceNetwork.HTTP,request);if(page.code()<200||page.code()>=300)throw new IOException("123AV: HTTP "+page.code());
        return Jsoup.parse(page.body(),endpoint+"/");
    }
    public List<Anime> catalog(String query,int page,Map<String,String> filters)throws Exception{
        if(page<1)return List.of();Map<String,String> selected=Map.copyOf(filters);String key=query.trim()+"|"+page+"|"+new TreeMap<>(selected);
        return listings.get(key,()->catalogUncached(query,page,selected));
    }
    private List<Anime> catalogUncached(String query,int page,Map<String,String> filters)throws Exception{
        HttpUrl.Builder url;if(!query.isBlank()){url=HttpUrl.get(endpoint+"/en/search").newBuilder().addQueryParameter("keyword",query.trim());}else{url=HttpUrl.get(endpoint+"/en/new").newBuilder();}
        if(page>1)url.addQueryParameter("page",String.valueOf(page));
        Document d=document(url.build().toString());return parseCards(d);
    }
    static List<Anime> parseCards(Document d){
        LinkedHashMap<String,Anime> out=new LinkedHashMap<>();
        for(Element card:d.select("div.card")){
            Element link=card.selectFirst("a.card__link[href], a.card__cover[href]");if(link==null)continue;HttpUrl href=HttpUrl.parse(link.absUrl("href"));if(href==null||href.pathSegments().size()<3||!href.encodedPath().contains("/v/"))continue;
            Element title=card.selectFirst("h3.card__title");String name=title==null?"":title.text().trim();if(name.isBlank())continue;Element image=card.selectFirst("img.card__img[src]");
            String canonical=href.newBuilder().query(null).fragment(null).build().toString();out.putIfAbsent(canonical,new Anime(name,canonical,image==null?"":image.absUrl("src"),"JAV",""));
        }return List.copyOf(out.values());
    }
    public List<Filter> filters(){return List.of();}
    public Detail detail(Anime anime)throws Exception{return details.get(anime.url(),()->loadDetail(anime));}
    public Detail metadata(Anime anime)throws Exception{return detail(anime);}
    private Detail loadDetail(Anime anime)throws Exception{
        Document d=document(anime.url());Element heading=d.selectFirst("h1.watch__title");if(heading==null)throw new IOException("123AV: ficha no disponible");String title=heading.text().trim();if(title.isBlank())title=anime.title();
        Element description=d.selectFirst(".watch__desc-text");String synopsis=description==null?"":description.text().trim();
        Element player=d.selectFirst(".player");String poster=anime.image();if(player!=null){Matcher style=Pattern.compile("background-image:\\s*url\\(['\"]?([^'\")]+)").matcher(player.attr("style"));if(style.find())poster=style.group(1);}
        if(poster.isBlank()){Element img=d.selectFirst(".card__img[src], .featured__img[src]");if(img!=null)poster=img.absUrl("src");}
        TreeMap<Double,Episode> ordered=new TreeMap<>();JSONArray episodeList=episodes(d);for(int n=0;n<episodeList.length();n++){JSONObject e=episodeList.optJSONObject(n);if(e==null)continue;String url=e.optString("url","");if(!url.startsWith("https://"))continue;String name=e.optString("name",""),number=e.optString("number",name);String episodeName=name.isBlank()?"Episodio "+(ordered.size()+1):(name.matches("\\d+(?:\\.\\d+)?")?"Episodio "+name:name);double order=parseNumber(number,ordered.size()+1);ordered.put(order,new Episode(episodeName,url,poster));}
        if(ordered.isEmpty())throw new IOException("123AV: sin episodios reproducibles");
        String canonical=anime.url();HttpUrl href=HttpUrl.parse(canonical);if(href!=null)canonical=href.newBuilder().query(null).fragment(null).build().toString();
        Anime resolved=new Anime(title,canonical,poster,"JAV","");return new Detail(resolved,synopsis,List.copyOf(ordered.values()),List.of(),"JAV","","","");
    }
    private static double parseNumber(String value,int fallback){try{return Double.parseDouble(value);}catch(Exception invalid){return fallback;}}
    static String rawPlayerData(Document d){for(Element node:d.select("[x-data]"))if(node.attr("x-data").startsWith("player(JSON.parse("))return node.attr("x-data");return "";}
    static JSONArray episodes(Document d)throws Exception{
        String raw=rawPlayerData(d);Matcher match=Pattern.compile("JSON\\.parse\\('([\\s\\S]*?)'\\)").matcher(raw);if(!match.find())throw new IOException("123AV: faltan episodios del reproductor");
        String decoded=decodeJs(match.group(1)).replace("\\/","/");try{return new JSONArray(decoded);}catch(JSONException invalid){throw new IOException("123AV: episodios inválidos",invalid);}
    }
    static String decodeJs(String value){StringBuilder out=new StringBuilder();for(int n=0;n<value.length();n++){char c=value.charAt(n);if(c!='\\'||n+1>=value.length()){out.append(c);continue;}char e=value.charAt(++n);if(e=='u'&&n+4<value.length()){try{out.append((char)Integer.parseInt(value.substring(n+1,n+5),16));n+=4;}catch(NumberFormatException bad){out.append('u');}}else out.append(e);}return out.toString();}
    public List<Server> servers(Episode episode)throws Exception{return serverCache.get(episode.url(),()->{
        String url=episode.url();HttpUrl parsed=HttpUrl.parse(url);if(parsed==null||!parsed.isHttps())throw new IOException("123AV: episodio inválido");
        if(parsed.host().equals("123av.com")||parsed.host().endsWith(".123av.com")){Document d=document(url);JSONArray list=episodes(d);for(int n=0;n<list.length();n++){JSONObject item=list.optJSONObject(n);String candidate=item==null?"":item.optString("url","");if(candidate.startsWith("https://"))return List.of(new Server("123AV",candidate,"SUB"));}throw new IOException("123AV: sin servidor disponible");}
        return List.of(new Server("123AV",url,"SUB"));
    });}
    public Stream resolve(Server server,String episode)throws Exception{if(!defaultServers().contains(server.name()))throw new IOException("123AV: servidor no disponible: "+server.name());return streams.get(server.url()+"|"+episode,()->StreamExtractors.resolve(server,episode));}
    public void invalidate(Server server,String episode){streams.remove(server.url()+"|"+episode);serverCache.remove(episode);}
    public List<RecentEpisode> recent()throws Exception{return recentCache.get("recent",()->{
        List<Anime> cards=parseCards(document(endpoint+"/en/new"));List<RecentEpisode> out=new ArrayList<>();for(int n=0;n<Math.min(20,cards.size());n++){Anime anime=cards.get(n);out.add(new RecentEpisode(anime,new Episode("Episodio 1",anime.url(),anime.image()),""));}return List.copyOf(out);
    });}
    public List<CalendarEntry> calendar(){return List.of();}
}
