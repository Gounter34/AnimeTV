package pe.animetv;

import java.io.IOException;
import java.util.*;
import java.util.regex.*;
import okhttp3.HttpUrl;
import okhttp3.Request;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import static pe.animetv.Models.*;

/** Independent HTML/embedded-data adapter for HentaiLA. Public pages only; no remote JavaScript is executed. */
public final class HentaiLaSource implements Source {
    private static final String CDN="https://cdn.hentaila.com";
    private final String endpoint;
    private final TimedCache<Detail> details=new TimedCache<>(48,300000);
    private final TimedCache<List<Anime>> listingCache=new TimedCache<>(16,120000);
    private final TimedCache<List<Filter>> filterCache=new TimedCache<>(1,3600000);
    private final TimedCache<List<Server>> serversCache=new TimedCache<>(24,30000);
    private final TimedCache<Stream> streams=new TimedCache<>(8,90000);
    public HentaiLaSource(){this("https://hentaila.com");}
    HentaiLaSource(String endpoint){this.endpoint=endpoint.replaceAll("/+$","");}
    public String id(){return "hentaila";}
    public String name(){return "HentaiLA";}
    public String baseUrl(){return endpoint;}
    public List<String> defaultServers(){return List.of("VIP","Voe","MP4Upload","Mega","Streamwish","YourUpload");}
    public boolean supportsPreload(){return true;}
    public boolean needsCardMetadata(){return false;}

    private Request request(String url){return new Request.Builder().url(url).header("User-Agent",SourceNetwork.USER_AGENT).header("Accept","text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8").header("Accept-Language","es-ES,es;q=0.9").header("Referer",endpoint+"/").build();}
    private Document document(String url)throws Exception{
        SourceHttp.Page page=SourceHttp.page(SourceNetwork.HTTP,request(url));
        if(page.code()<200||page.code()>=300)throw new IOException("HentaiLA: HTTP "+page.code());
        String body=page.body();String lower=body.toLowerCase(Locale.ROOT);
        if(lower.contains("just a moment")||lower.contains("cf-chl"))throw new IOException("HentaiLA requiere una verificación web");
        return Jsoup.parse(body,endpoint+"/");
    }
    private static String scripts(Document d){StringBuilder out=new StringBuilder();for(Element script:d.select("script")){String data=script.data();if(!data.isBlank())out.append(data).append('\n');}return out.toString();}

    public List<Anime> catalog(String query,int page,Map<String,String> filters)throws Exception{
        if(page<1)return List.of();Map<String,String> selected=Map.copyOf(filters);String key=query.trim()+"|"+page+"|"+new TreeMap<>(selected);
        return listingCache.get(key,()->catalogUncached(query,page,selected));
    }
    private List<Anime> catalogUncached(String query,int page,Map<String,String> filters)throws Exception{
        HttpUrl.Builder u=HttpUrl.get(endpoint+"/catalogo").newBuilder().addQueryParameter("page",String.valueOf(page));
        if(!query.isBlank())u.addQueryParameter("search",query.trim());
        for(String key:List.of("genre","category","status","letter","order","minYear","maxYear","uncensored")){String value=filters.get(key);if(value!=null&&!value.isBlank())u.addQueryParameter(key,value);}
        Document d=document(u.build().toString());
        Matcher pagination=Pattern.compile("pagination:\\{[^{}]*totalPages:(\\d+)").matcher(scripts(d));int totalPages=-1;
        if(pagination.find())totalPages=Integer.parseInt(pagination.group(1));else{pagination=Pattern.compile("totalPages:(\\d+)").matcher(scripts(d));if(pagination.find())totalPages=Integer.parseInt(pagination.group(1));}
        if(totalPages>=0&&page>totalPages)return List.of();
        return parseCatalog(d);
    }
    static List<Anime> parseCatalog(Document d){
        LinkedHashMap<String,Anime> out=new LinkedHashMap<>();
        for(Element article:d.select("article")){
            Element link=null;HttpUrl url=null;
            for(Element a:article.select("a[href]")){HttpUrl candidate=HttpUrl.parse(a.absUrl("href"));if(candidate!=null&&candidate.pathSegments().size()==2&&"media".equals(candidate.pathSegments().get(0))&&!candidate.pathSegments().get(1).isBlank()){link=a;url=candidate;break;}}
            if(link==null)continue;Element heading=article.selectFirst("h3");if(heading==null)continue;String title=heading.text().trim();if(title.isEmpty())continue;
            Element image=article.selectFirst("img[src]");Element badge=article.selectFirst(".bg-line");String type=badge==null?"":kind(badge.text().trim());
            String canonical=url.newBuilder().encodedPath("/media/"+url.pathSegments().get(1)).query(null).fragment(null).build().toString();
            out.putIfAbsent(canonical,new Anime(title,canonical,image==null?"":image.absUrl("src"),type,""));
        }
        return List.copyOf(out.values());
    }
    public List<Filter> filters()throws Exception{return filterCache.get("filters",()->{
        Document d=document(endpoint+"/catalogo");List<String> values=new ArrayList<>(List.of("")),labels=new ArrayList<>(List.of("Todos"));LinkedHashMap<String,String> genres=new LinkedHashMap<>();
        Matcher m=Pattern.compile("id:\\d+,name:\"((?:\\\\.|[^\"])*)\",type:0,slug:\"([^\"]+)\"").matcher(scripts(d));
        while(m.find())genres.putIfAbsent(m.group(2),unescapeJs(m.group(1)));
        for(var entry:genres.entrySet().stream().sorted(Comparator.comparing(Map.Entry::getValue,String.CASE_INSENSITIVE_ORDER)).toList()){values.add(entry.getKey());labels.add(entry.getValue());}
        return genres.isEmpty()?List.of():List.of(new Filter("genre","G\u00e9nero",List.copyOf(values),List.copyOf(labels)));
    });}

    public Detail detail(Anime anime)throws Exception{return details.get(anime.url(),()->loadDetail(anime));}
    public Detail metadata(Anime anime)throws Exception{return detail(anime);}
    private Detail loadDetail(Anime anime)throws Exception{
        HttpUrl pageUrl=HttpUrl.parse(anime.url());if(pageUrl==null||pageUrl.pathSegments().size()<2||!"media".equals(pageUrl.pathSegments().get(0))||pageUrl.pathSegments().get(1).isBlank())throw new IOException("HentaiLA: enlace de anime inválido");
        String slug=pageUrl.pathSegments().get(1);Document page=document(anime.url());String media=objectBlock(scripts(page),"media");
        if(media==null)throw new IOException("HentaiLA: ficha no disponible");
        String title=property(media,"title").trim();if(title.isBlank()){Element h1=page.selectFirst("h1");title=h1==null?anime.title():h1.text().trim();}if(title.isBlank())title=anime.title();
        int id=number(media,"id");String description=property(media,"synopsis").trim();if(description.isBlank()){Element entry=page.selectFirst(".entry p");description=entry==null?"":entry.text().trim();}
        List<Genre> genres=parseGenres(media);
        int rawStatus=number(media,"status");String status=status(rawStatus);
        Matcher category=Pattern.compile("category:\\{id:\\d+,name:\"((?:\\\\.|[^\"])*)\",slug:\"([^\"]+)\"").matcher(media);
        String type="";if(category.find())type=kind(unescapeJs(category.group(1)));
        String year=property(media,"startDate");year=year.length()>=4?year.substring(0,4):"";
        TreeMap<Double,Episode> ordered=new TreeMap<>();Matcher ep=Pattern.compile("\\{id:(\\d+),number:(\\d+(?:\\.\\d+)?)\\}").matcher(episodesBlock(media));
        while(ep.find()){String n=ep.group(2);double order=Double.parseDouble(n);String image=id>0?CDN+"/screenshots/"+id+"/"+n+".jpg":"";ordered.put(order,new Episode("Episodio "+n,endpoint+"/media/"+slug+"/"+n,image));}
        if(ordered.isEmpty()){
            for(Element a:page.select("a[href]")){HttpUrl link=HttpUrl.parse(a.absUrl("href"));if(link==null||link.pathSegments().size()!=3||!"media".equals(link.pathSegments().get(0))||!slug.equals(link.pathSegments().get(1)))continue;String n=link.pathSegments().get(2);if(!n.matches("\\d+(?:\\.\\d+)?"))continue;ordered.putIfAbsent(Double.parseDouble(n),new Episode("Episodio "+n,endpoint+"/media/"+slug+"/"+n,id>0?CDN+"/screenshots/"+id+"/"+n+".jpg":""));}
        }
        String poster=id>0?CDN+"/covers/"+id+".jpg":anime.image();String backdrop=id>0?CDN+"/backdrops/"+id+".jpg":"";if(poster.isBlank()){Element img=page.selectFirst("img[src*=covers]");poster=img==null?"":img.absUrl("src");}
        Anime resolved=new Anime(title,endpoint+"/media/"+slug,poster,type,status);
        return new Detail(resolved,description,List.copyOf(ordered.values()),List.copyOf(genres),type,year,status,backdrop);
    }
    private static String episodesBlock(String media){Matcher m=Pattern.compile("episodes:\\[(.*?)\\]",Pattern.DOTALL).matcher(media);return m.find()?m.group(1):"";}
    private static List<Genre> parseGenres(String media){
        List<Genre> out=new ArrayList<>();Matcher list=Pattern.compile("genres:\\[(.*?)\\]",Pattern.DOTALL).matcher(media);if(!list.find())return out;Matcher item=Pattern.compile("\\{id:\\d+,name:\"((?:\\\\.|[^\"])*)\",type:0,slug:\"([^\"]+)\"[^{}]*\\}").matcher(list.group(1));
        while(item.find())out.add(new Genre(unescapeJs(item.group(1)),item.group(2)));return out;
    }

    public List<Server> servers(Episode episode)throws Exception{return serversCache.get(episode.url(),()->parseServers(document(episode.url())));}
    static List<Server> parseServers(Document document)throws IOException{return parseServerData(scripts(document));}
    static List<Server> parseServerData(String raw)throws IOException{
        Matcher embeds=Pattern.compile("embeds:\\{(.*?)\\}\\s*,\\s*downloads:",Pattern.DOTALL).matcher(raw);if(!embeds.find())throw new IOException("HentaiLA: faltan servidores del episodio");
        LinkedHashMap<String,Server> out=new LinkedHashMap<>();Matcher language=Pattern.compile("([A-Za-z]+):\\[(.*?)\\]",Pattern.DOTALL).matcher(embeds.group(1));
        while(language.find()){String code=language(language.group(1));if(code==null)continue;Matcher servers=Pattern.compile("server:\"((?:\\\\.|[^\"])*)\",url:\"((?:\\\\.|[^\"])*)\"").matcher(language.group(2));
            while(servers.find()){String name=serverName(unescapeJs(servers.group(1)));if(name.isBlank())continue;String url=unescapeJs(servers.group(2));HttpUrl parsed=HttpUrl.parse(url);if(parsed==null||!parsed.isHttps())continue;out.putIfAbsent(name+"|"+url+"|"+code,new Server(name,url,code));}}
        return out.values().stream().sorted(Comparator.comparingInt(s->SourceServers.rank("hentaila",s.name()))).toList();
    }
    static String serverName(String value){return switch(value.toLowerCase(Locale.ROOT)){case "vip"->"VIP";case "voe"->"Voe";case "streamwish"->"Streamwish";case "yourupload"->"YourUpload";case "mp4upload"->"MP4Upload";case "mega"->"Mega";default->"";};}
    static String language(String value){return switch(value.toUpperCase(Locale.ROOT)){case "SUB","JAP"->"SUB";case "LAT","LATINO"->"LAT";case "CAST","CASTELLANO","ESP","ESPANOL"->"CAST";case "DUB","DOBLAJE"->"DUB";default->null;};}

    public Stream resolve(Server server,String episode)throws Exception{
        if(!defaultServers().contains(server.name()))throw new IOException("HentaiLA: servidor no disponible: "+server.name());
        return streams.get(server.url()+"|"+server.language()+"|"+episode,()->StreamExtractors.resolve(server,episode));
    }
    public void invalidate(Server server,String episode){streams.remove(server.url()+"|"+server.language()+"|"+episode);serversCache.remove(episode);}

    public List<RecentEpisode> recent()throws Exception{
        Document d=document(endpoint+"/hub");LinkedHashMap<String,RecentEpisode> out=new LinkedHashMap<>();
        for(Element article:d.select("article")){
            HttpUrl link=null;for(Element a:article.select("a[href]")){HttpUrl candidate=HttpUrl.parse(a.absUrl("href"));if(candidate!=null&&candidate.pathSegments().size()==3&&"media".equals(candidate.pathSegments().get(0))&&candidate.pathSegments().get(2).matches("\\d+(?:\\.\\d+)?")){link=candidate;break;}}
            if(link==null)continue;String slug=link.pathSegments().get(1),number=link.pathSegments().get(2);Element image=article.selectFirst("img[src]");Element header=article.selectFirst("header");String title=header==null?"":header.text().trim();if(title.isBlank())title=slug;
            String published="";for(Element span:article.select("span")){String value=span.text().trim();if(value.matches("(?i)(hace|ayer|hoy).*")){published=value;break;}}
            String thumb=image==null?"":image.absUrl("src");String poster=thumb.contains("/thumbnails/")?thumb.replace("/thumbnails/","/covers/"):thumb;
            Anime anime=new Anime(title,endpoint+"/media/"+slug,poster,"","");
            out.putIfAbsent(link.toString(),new RecentEpisode(anime,new Episode("Episodio "+number,link.toString(),thumb),published));
        }
        return List.copyOf(out.values());
    }
    public List<CalendarEntry> calendar(){return List.of();}

    private static String kind(String value){String lower=value==null?"":value.trim().toLowerCase(Locale.ROOT);return switch(lower){case "tv","serie"->"Serie";case "movie","pel\u00edcula","pelicula"->"Pel\u00edcula";case "ova"->"OVA";case "ona"->"ONA";case "especial","special"->"Especial";default->value==null?"":value.trim();};}
    private static String status(int value){return switch(value){case 0->"Finalizado";case 1->"Pr\u00f3ximamente";case 2->"En emisi\u00f3n";default->"";};}

    private static String objectBlock(String source,String key){
        Matcher keyMatch=Pattern.compile("\\b"+Pattern.quote(key)+"\\s*:\\s*\\{").matcher(source);if(!keyMatch.find())return null;int start=keyMatch.end()-1,depth=0;char quote=0;boolean escape=false;
        for(int n=start;n<source.length();n++){char c=source.charAt(n);if(quote!=0){if(escape)escape=false;else if(c=='\\')escape=true;else if(c==quote)quote=0;continue;}if(c=='"'||c=='\''){quote=c;continue;}if(c=='{')depth++;else if(c=='}'&&--depth==0)return source.substring(start+1,n);}
        return null;
    }
    private static String property(String block,String key){Matcher m=Pattern.compile("\\b"+Pattern.quote(key)+"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").matcher(block);return m.find()?unescapeJs(m.group(1)):"";}
    private static int number(String block,String key){Matcher m=Pattern.compile("\\b"+Pattern.quote(key)+"\\s*:\\s*(\\d+)").matcher(block);try{return m.find()?Integer.parseInt(m.group(1)):-1;}catch(NumberFormatException invalid){return -1;}}
    static String unescapeJs(String value){
        StringBuilder out=new StringBuilder();for(int n=0;n<value.length();n++){char c=value.charAt(n);if(c!='\\'||n+1>=value.length()){out.append(c);continue;}char e=value.charAt(++n);
            if(e=='n')out.append('\n');else if(e=='r')out.append('\r');else if(e=='t')out.append('\t');else if(e=='u'&&n+4<value.length()){try{out.append((char)Integer.parseInt(value.substring(n+1,n+5),16));n+=4;}catch(NumberFormatException invalid){out.append('u');}}else out.append(e);}
        return out.toString();
    }
}
