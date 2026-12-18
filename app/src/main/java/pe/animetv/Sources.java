package pe.animetv;
import java.util.*;import java.io.IOException;import okhttp3.HttpUrl;import static pe.animetv.Models.*;

/** App composition root. Internal modules are registered here; no downloaded code is loaded. */
final class Sources {
    private Sources(){}
    private static final String ADULT_PLACEHOLDER_ID="adult";
    private static final Map<String,Source> REGISTRY=register(new AnimeAv1Source(),new TioAnimeSource(),new LatanimeSource(),new AnimeLatinoHdSource(),new JkAnimeSource());
    private static final Map<String,Source> ADULT_REGISTRY=register(new HentaiLaSource(),new HentaiJkSource(),new HentaiTkSource(),new Av123Source());
    private static final Source ADULT_PLACEHOLDER=new Source(){
        public String id(){return ADULT_PLACEHOLDER_ID;}
        public String name(){return "Modo +18";}
        public String baseUrl(){return "https://example.invalid";}
        public List<Anime> catalog(String query,int page,Map<String,String> filters){return List.of();}
        public List<Filter> filters(){return List.of();}
        public Detail detail(Anime anime)throws Exception{throw new IOException("Aún no hay fuentes +18 instaladas.");}
        public List<Server> servers(Episode episode){return List.of();}
        public Stream resolve(Server server,String episodeUrl)throws Exception{throw new IOException("Aún no hay fuentes +18 instaladas.");}
        public List<RecentEpisode> recent(){return List.of();}
        public List<CalendarEntry> calendar(){return List.of();}
    };
    private static Map<String,Source> register(Source... modules){LinkedHashMap<String,Source> out=new LinkedHashMap<>();for(Source source:modules){if(out.putIfAbsent(source.id(),source)!=null)throw new IllegalArgumentException("Fuente duplicada: "+source.id());}return Collections.unmodifiableMap(out);}
    private static Map<String,Source> registry(boolean adult){return adult?ADULT_REGISTRY:REGISTRY;}
    static String defaultId(boolean adult){Map<String,Source> map=registry(adult);return map.isEmpty()?(adult?ADULT_PLACEHOLDER_ID:"animeav1"):map.keySet().iterator().next();}
    static List<String> ids(){return ids(false);}
    static List<String> ids(boolean adult){return List.copyOf(registry(adult).keySet());}
    static Source create(String id){return create(id,false);}
    static Source create(String id,boolean adult){Map<String,Source> map=registry(adult);Source source=id==null?null:map.get(id);if(source!=null)return source;return adult?ADULT_PLACEHOLDER:map.get("animeav1");}
    static String nameForUrl(String url,Source fallback){return forUrl(url,fallback,false).name();}
    static List<String> servers(String id){return servers(id,false);}
    static List<String> servers(String id,boolean adult){return create(id,adult).defaultServers();}
    static boolean realUrl(String url){return realUrl(url,false);}
    static boolean realUrl(String url,boolean adult){HttpUrl parsed=HttpUrl.parse(url);if(parsed==null||!parsed.isHttps())return false;for(Source source:registry(adult).values())if(source.domains().contains(parsed.host()))return true;return false;}
    static Source forUrl(String url,Source fallback){return forUrl(url,fallback,false);}
    static Source forUrl(String url,Source fallback,boolean adult){HttpUrl parsed=url==null?null:HttpUrl.parse(url);if(parsed==null)return fallback;for(Source source:registry(adult).values())if(source.domains().contains(parsed.host()))return fallback!=null&&source.id().equals(fallback.id())?fallback:source;return fallback;}
}
