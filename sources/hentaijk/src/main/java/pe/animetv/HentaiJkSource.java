package pe.animetv;
import java.io.IOException;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.regex.*;
import okhttp3.*;import org.json.*;import org.jsoup.Jsoup;import org.jsoup.nodes.*;import static pe.animetv.Models.*;
/** Independent adapter for HentaiJK catalogue, detail pages, AJAX episode list and embedded server data. */
public final class HentaiJkSource implements Source {
    private final String endpoint;
    private final CookieJar cookies=new CookieJar(){
        private final List<Cookie> list=new ArrayList<>();
        public synchronized void saveFromResponse(HttpUrl url,List<Cookie> incoming){for(Cookie c:incoming){list.removeIf(old->old.name().equals(c.name())&&old.domain().equals(c.domain())&&old.path().equals(c.path()));list.add(c);}list.removeIf(c->c.expiresAt()<System.currentTimeMillis());while(list.size()>48)list.remove(0);}
        public synchronized List<Cookie> loadForRequest(HttpUrl url){return list.stream().filter(c->c.expiresAt()>System.currentTimeMillis()&&c.matches(url)).toList();}
    };
    private final OkHttpClient client=SourceNetwork.HTTP.newBuilder().cookieJar(cookies).build();
    private final TimedCache<Detail> details=new TimedCache<>(48,300000);
    private final TimedCache<List<Anime>> listings=new TimedCache<>(16,120000);
    private final TimedCache<List<Filter>> filterCache=new TimedCache<>(1,3600000);
    private final TimedCache<List<Server>> serversCache=new TimedCache<>(24,30000);
    private final TimedCache<Stream> streams=new TimedCache<>(8,90000);
    public HentaiJkSource(){this("https://hentaijk.com");}
    HentaiJkSource(String endpoint){this.endpoint=endpoint.replaceAll("/+$","");}
    public String id(){return "hentaijk";}public String name(){return "HentaiJK";}
    public String baseUrl(){return endpoint;}
    public List<String> defaultServers(){return List.of("Voe","Filemoon","MP4Upload","Mixdrop","Streamwish","Mega");}
    public boolean supportsPreload(){return true;}
    public boolean needsCardMetadata(){return false;}
    private Document document(String url)throws Exception{
        Request request=new Request.Builder().url(url).header("User-Agent",SourceNetwork.USER_AGENT).header("Accept","text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8").header("Accept-Language","es-ES,es;q=0.9").header("Referer",endpoint+"/").build();
        SourceHttp.Page page=SourceHttp.page(client,request);if(page.code()<200||page.code()>=300)throw new IOException("HentaiJK: HTTP "+page.code());
        return Jsoup.parse(page.body(),endpoint+"/");
    }
    private String post(String url,String token,String referer)throws Exception{
        Request request=new Request.Builder().url(url).header("User-Agent",SourceNetwork.USER_AGENT).header("Referer",referer).header("X-Requested-With","XMLHttpRequest").header("Accept","application/json, text/javascript, */*; q=0.01").post(new FormBody.Builder().add("_token",token).build()).build();
        SourceHttp.Page page=SourceHttp.page(client,request);if(page.code()<200||page.code()>=300)throw new IOException("HentaiJK: HTTP "+page.code()+" en listado de episodios");return page.body();
    }
    public List<Anime> catalog(String query,int page,Map<String,String> filters)throws Exception{
        if(page<1)return List.of();Map<String,String> selected=Map.copyOf(filters);return listings.get(query.trim()+"|"+page+"|"+new TreeMap<>(selected),()->catalogUncached(query,page,selected));
    }
    private List<Anime> catalogUncached(String query,int page,Map<String,String> filters)throws Exception{
        HttpUrl.Builder url;
        if(!query.isBlank()){url=HttpUrl.get(endpoint+"/buscar").newBuilder().addQueryParameter("q",query.trim());if(page>1)url.addQueryParameter("p",String.valueOf(page));}
        else{url=HttpUrl.get(endpoint+"/directorio").newBuilder().addQueryParameter("p",String.valueOf(page));for(var e:filters.entrySet()){String value=e.getValue();if(value==null||value.isBlank())continue;String key=switch(e.getKey()){case "genre"->"genero";case "sort"->"filtro";case "status"->"estado";case "year"->"fecha";default->e.getKey();};url.addQueryParameter(key,value);}}
        return parseCards(document(url.build().toString()));
    }
    static List<Anime> parseCards(Document d){
        LinkedHashMap<String,Anime> out=new LinkedHashMap<>();
        for(Element link:d.select("a.dir-card[href]")){
            HttpUrl href=HttpUrl.parse(link.absUrl("href"));if(href==null)continue;List<String> parts=segments(href);if(parts.size()!=1)continue;String slug=parts.get(0);
            Element title=link.selectFirst("h2.dir-card-title");String name=title==null?"":title.text().trim();if(name.isBlank())continue;Element image=link.selectFirst("img[src]");
            Element meta=link.selectFirst(".dir-card-meta span");String type="";if(meta!=null){String value=meta.text();int dot=value.lastIndexOf("·");type=(dot>=0?value.substring(dot+1):value).trim();}
            Element sub=link.selectFirst(".dir-card-submeta");String status=status(sub==null?"":sub.text());
            String canonical=href.newBuilder().query(null).fragment(null).build().toString().replaceAll("/$","")+"/";
            out.putIfAbsent(canonical,new Anime(name,canonical,image==null?"":image.absUrl("src"),displayType(type),status));
        }return List.copyOf(out.values());
    }
    private static List<String> segments(HttpUrl url){List<String> out=new ArrayList<>();for(String part:url.pathSegments())if(!part.isBlank())out.add(part);return out;}
    static String displayType(String value){String v=value==null?"":value.trim();return switch(v.toLowerCase(Locale.ROOT)){case "ova"->"OVA";case "ona"->"ONA";case "tv","serie"->"Serie";case "pelicula","película","movie"->"Película";case "especial","especiales"->"Especial";default->v;};}
    static String status(String value){String v=SourceText.normalized(value==null?"":value);if(v.contains("emision")||v.contains("emisi"))return "En emisión";if(v.contains("conclu")||v.contains("finaliz"))return "Finalizado";if(v.contains("proxim")||v.contains("estren"))return "Próximamente";return "";}
    public List<Filter> filters()throws Exception{return filterCache.get("filters",()->{
        Document d=document(endpoint+"/directorio");List<Filter> out=new ArrayList<>();
        for(Element select:d.select("form[action*=/directorio] select[name]")){
            String name=select.attr("name");String key=switch(name){case "filtro"->"sort";case "genero"->"genre";case "estado"->"status";case "fecha"->"year";case "letra"->"letra";case "orden"->"orden";default->"";};if(key.isBlank())continue;
            LinkedHashMap<String,String> options=new LinkedHashMap<>();for(Element option:select.select("option")){String value=option.attr("value");String label=option.text().trim();if(label.isBlank())continue;options.putIfAbsent(value,label);}if(options.size()<2)continue;
            String label=switch(name){case "filtro"->"Ordenar";case "genero"->"Género";case "estado"->"Estado";case "fecha"->"Año";case "letra"->"Letra";default->"Orden";};
            List<String> values=new ArrayList<>(),labels=new ArrayList<>();for(var entry:options.entrySet()){values.add(entry.getKey());labels.add(entry.getValue());}
            out.add(new Filter(key,label,List.copyOf(values),List.copyOf(labels)));
        }return List.copyOf(out);
    });}
    public Detail detail(Anime anime)throws Exception{return details.get(anime.url(),()->loadDetail(anime));}
    public Detail metadata(Anime anime)throws Exception{return detail(anime);}
    private Detail loadDetail(Anime anime)throws Exception{
        Document d=document(anime.url());Element heading=d.selectFirst("h1.anid-title");String title=heading==null?"":heading.text().trim();if(title.isBlank())title=anime.title();
        Element posterEl=d.selectFirst("img.anid-poster-img");String poster=posterEl==null?"":posterEl.absUrl("src");Element synopsis=d.selectFirst("p.anid-synopsis");String description=synopsis==null?"":synopsis.text().trim();
        String type="",state="";for(Element span:d.select(".anid-meta-line span")){String value=span.text().trim();if(value.isBlank()||value.equals("\u2022"))continue;if(type.isBlank()&&!value.toLowerCase(Locale.ROOT).matches(".*(\\d+\\s+episod|emisi|conclu|finaliz|estreno|proxim).*"))type=displayType(value);if(state.isBlank()&&!status(value).isBlank())state=status(value);}
        HttpUrl href=HttpUrl.parse(anime.url());String slug=href!=null&&!segments(href).isEmpty()?segments(href).get(0):"";if(slug.isBlank())throw new IOException("HentaiJK: enlace de anime inválido");
        Matcher idMatch=Pattern.compile("data-anime=\"(\\d+)\"").matcher(d.html());if(!idMatch.find())throw new IOException("HentaiJK: identificador de episodios ausente");String animeId=idMatch.group(1);
        Element csrf=d.selectFirst("meta[name=csrf-token]");if(csrf==null||csrf.attr("content").isBlank())throw new IOException("HentaiJK: token de sesión ausente");String token=csrf.attr("content");
        TreeMap<Double,Episode> ordered=new TreeMap<>();int page=1,last=1;do{
            JSONObject pageData;try{pageData=new JSONObject(post(endpoint+"/ajax/episodes/"+animeId+"/"+page,token,anime.url()));}catch(JSONException invalid){throw new IOException("HentaiJK: listado de episodios inválido",invalid);}
            last=Math.max(1,pageData.optInt("last_page",1));JSONArray rows=pageData.optJSONArray("data");if(rows==null)break;
            for(int n=0;n<rows.length();n++){JSONObject row=rows.optJSONObject(n);if(row==null)continue;String number=row.optString("number","");if(!number.matches("\\d+(?:\\.\\d+)?"))continue;String image=row.optString("image","");String cdn=endpoint.equals("https://hentaijk.com")?"https://cdn.hentaijk.com":endpoint;String thumb=image.startsWith("https://")?image:(image.isBlank()?"":cdn+"/assets/images/animes/video/image/"+image);double order=Double.parseDouble(number);ordered.put(order,new Episode("Episodio "+number,endpoint+"/"+slug+"/"+number+"/",thumb));}
            page++;
        }while(page<=last&&page<=50);
        Anime resolved=new Anime(title,endpoint+"/"+slug+"/",poster,type,state);return new Detail(resolved,description,List.copyOf(ordered.values()),List.of(),type,"",state,"");
    }
    public List<Server> servers(Episode episode)throws Exception{return serversCache.get(episode.url(),()->{
        Document d=document(episode.url());String html=d.html();Matcher block=Pattern.compile("var\\s+servers\\s*=\\s*(\\[[\\s\\S]*?\\]);").matcher(html);if(!block.find())throw new IOException("HentaiJK: faltan servidores del episodio");
        JSONArray rows;try{rows=new JSONArray(block.group(1));}catch(JSONException invalid){throw new IOException("HentaiJK: servidores inválidos",invalid);}
        LinkedHashMap<String,Server> out=new LinkedHashMap<>();
        for(int n=0;n<rows.length();n++){JSONObject row=rows.optJSONObject(n);if(row==null)continue;String name=serverName(row.optString("server",""));if(name.isBlank())continue;String remote=row.optString("remote","");String url;try{url=new String(Base64.getDecoder().decode(remote),StandardCharsets.UTF_8).trim();}catch(IllegalArgumentException invalid){continue;}HttpUrl parsed=HttpUrl.parse(url);if(parsed==null||!parsed.isHttps())continue;out.putIfAbsent(name+"|"+url,new Server(name,url,"SUB"));}
        return out.values().stream().sorted(Comparator.comparingInt(s->SourceServers.rank("hentaijk",s.name()))).toList();
    });}
    static String serverName(String raw){return switch(raw.toLowerCase(Locale.ROOT)){case "mega"->"Mega";case "streamwish"->"Streamwish";case "voe"->"Voe";case "mixdrop"->"Mixdrop";case "mp4upload"->"MP4Upload";case "filemoon"->"Filemoon";default->"";};}
    public Stream resolve(Server server,String episode)throws Exception{if(!defaultServers().contains(server.name()))throw new IOException("HentaiJK: servidor no disponible: "+server.name());return streams.get(server.url()+"|"+server.language()+"|"+episode,()->StreamExtractors.resolve(server,episode));}
    public void invalidate(Server server,String episode){streams.remove(server.url()+"|"+server.language()+"|"+episode);serversCache.remove(episode);}
    public List<RecentEpisode> recent()throws Exception{
        Document d=document(endpoint+"/");LinkedHashMap<String,RecentEpisode> out=new LinkedHashMap<>();
        for(Element link:d.select("a.ref-card[href]")){
            HttpUrl href=HttpUrl.parse(link.absUrl("href"));if(href==null)continue;List<String> parts=segments(href);if(parts.size()!=2)continue;String slug=parts.get(0),number=parts.get(1);if(!number.matches("\\d+(?:\\.\\d+)?"))continue;
            Element title=link.selectFirst("h3.ref-card-title");String name=title==null?"":title.text().trim();if(name.isBlank())continue;Element img=link.selectFirst("img[src]");String thumb=img==null?"":img.absUrl("src");String poster=img==null?"":img.attr("data-animepic");if(poster.isBlank())poster=thumb;
            String episodeUrl=endpoint+"/"+slug+"/"+number+"/";Anime anime=new Anime(name,endpoint+"/"+slug+"/",poster,"","");out.putIfAbsent(episodeUrl,new RecentEpisode(anime,new Episode("Episodio "+number,episodeUrl,thumb),""));
        }return List.copyOf(out.values());
    }
    public List<CalendarEntry> calendar(){return List.of();}
}
