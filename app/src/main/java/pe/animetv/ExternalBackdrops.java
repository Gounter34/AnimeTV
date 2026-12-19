package pe.animetv;
import java.io.IOException;import okhttp3.*;import org.json.*;
/** Resolves horizontal banner and public score from AniList (Jikan fallback) when sources do not expose them. */
final class ExternalBackdrops {
    static final String ENDPOINT="https://graphql.anilist.co",JIKAN_ENDPOINT="https://api.jikan.moe/v4/anime";
    private static final TimedCache<Meta> CACHE=new TimedCache<>(96,6*3600000);
    private static final TimedCache<Meta> MISSES=new TimedCache<>(96,15000);
    private static final OkHttpClient JIKAN=SourceNetwork.HTTP.newBuilder().callTimeout(4,java.util.concurrent.TimeUnit.SECONDS).readTimeout(4,java.util.concurrent.TimeUnit.SECONDS).build();
    private static long lastRequest;
    record Meta(String banner,double score){}
    private ExternalBackdrops(){}
    static String find(String title)throws Exception{return find(title,ENDPOINT);}
    static String find(String title,String endpoint)throws Exception{return meta(title,endpoint).banner();}
    static double score(String title)throws Exception{return score(title,ENDPOINT);}
    static double score(String title,String endpoint)throws Exception{return meta(title,endpoint).score();}
    static Meta meta(String title)throws Exception{return meta(title,ENDPOINT,JIKAN_ENDPOINT);}
    static Meta meta(String title,String anilistEndpoint)throws Exception{return meta(title,anilistEndpoint,JIKAN_ENDPOINT);}
    static synchronized Meta meta(String title,String anilistEndpoint,String jikanEndpoint)throws Exception{
        String cleaned=title==null?"":title.trim();if(cleaned.isEmpty())return new Meta("",0);
        Meta cached=CACHE.get(cleaned,()->null);if(cached!=null)return cached;CACHE.remove(cleaned);
        Meta miss=MISSES.get(cleaned,()->null);if(miss!=null)return miss;MISSES.remove(cleaned);
        Result resolved=resolve(cleaned,anilistEndpoint,jikanEndpoint);Meta result=resolved.meta();
        if(result.banner().isBlank()&&result.score()<=0){if(!resolved.retryable())MISSES.put(cleaned,result);}
        else CACHE.put(cleaned,result);
        return result;
    }
    private record Result(Meta meta,boolean retryable){}
    private static Result resolve(String cleaned,String anilistEndpoint,String jikanEndpoint){
        String family=Recommendations.family(cleaned);boolean hasFamily=!family.isBlank()&&!family.equalsIgnoreCase(cleaned);
        boolean retryable=false;
        Search first=searchAniList(cleaned,cleaned,anilistEndpoint);retryable|=first.retryable();Meta result=first.meta();boolean found=first.found();
        if(result.banner().isBlank()&&result.score()<=0&&hasFamily){Search familySearch=searchAniList(family,cleaned,anilistEndpoint);retryable|=familySearch.retryable();if(familySearch.found()||!familySearch.meta().banner().isBlank()||familySearch.meta().score()>0){result=familySearch.meta();found=true;}}
        if(result.score()<=0&&result.banner().isBlank()&&!found){
            String[] tokens=cleaned.split("\\s+");
            for(int drop=1;drop<=Math.min(2,tokens.length-2);drop++){
                String shorter=String.join(" ",java.util.Arrays.copyOfRange(tokens,drop,tokens.length));
                Search variant=searchAniList(shorter,cleaned,anilistEndpoint);retryable|=variant.retryable();if(variant.found()){result=variant.meta();break;}
            }
        }
        if(result.score()<=0){double mal=safeJikan(cleaned,jikanEndpoint);if(mal<=0&&hasFamily)mal=safeJikan(family,jikanEndpoint);if(mal>0)result=new Meta(result.banner(),mal);}
        return new Result(result,retryable);
    }
    private record Search(Meta meta,boolean found,boolean retryable){}
    private static Search searchAniList(String search,String target,String endpoint){
        for(int attempt=0;attempt<3;attempt++){
            try{
                okhttp3.Request request=aniListRequest(search,endpoint);
                pace();
                try(Response response=SourceNetwork.HTTP.newCall(request).execute()){
                    int code=response.code();
                    if(code==429||code>=500){if(attempt<2){sleepBackoff(attempt);continue;}return new Search(new Meta("",0),false,true);}
                    if(!response.isSuccessful()||response.body()==null)return new Search(new Meta("",0),false,false);
                    return parseSearch(response.body().string(),target);
                }
            }catch(InterruptedException cancelled){Thread.currentThread().interrupt();return new Search(new Meta("",0),false,false);}catch(Exception unavailable){if(attempt<2){if(sleepBackoff(attempt))continue;return new Search(new Meta("",0),false,false);}return new Search(new Meta("",0),false,true);}
        }
        return new Search(new Meta("",0),false,true);
    }
    private static boolean sleepBackoff(int attempt){
        try{Thread.sleep(attempt==0?800:1600);return true;}catch(InterruptedException cancelled){Thread.currentThread().interrupt();return false;}
    }
    private static Request aniListRequest(String search,String endpoint)throws Exception{
        JSONObject variables=new JSONObject();variables.put("search",search);
        JSONObject body=new JSONObject();body.put("query","query($search:String){Page(perPage:5){media(search:$search,type:ANIME){title{romaji english native} bannerImage averageScore meanScore}}}");body.put("variables",variables);
        return new Request.Builder().url(endpoint).post(RequestBody.create(body.toString(),MediaType.get("application/json"))).header("User-Agent",SourceNetwork.USER_AGENT).header("Accept","application/json").build();
    }
    private static synchronized void pace(){
        long wait=lastRequest+420-System.currentTimeMillis();
        if(wait>0)try{Thread.sleep(wait);}catch(InterruptedException cancelled){Thread.currentThread().interrupt();}
        lastRequest=System.currentTimeMillis();
    }
    private static Search parseSearch(String json,String target){
        try{
            JSONObject root=new JSONObject(json),data=root.optJSONObject("data");if(data==null)return new Search(new Meta("",0),false,false);
            JSONObject single=data.optJSONObject("Media");
            if(single!=null){Meta meta=parseMedia(single);return new Search(meta,meta.score()>0||!meta.banner().isBlank()||single.length()>0,false);}
            JSONArray list=data.optJSONObject("Page")==null?null:data.optJSONObject("Page").optJSONArray("media");
            if(list==null||list.length()==0)return new Search(new Meta("",0),false,false);
            String wanted=normalize(target),family=normalize(Recommendations.family(target));
            JSONObject best=null;int bestRank=99;
            for(int n=0;n<list.length();n++){
                JSONObject media=list.optJSONObject(n);if(media==null)continue;int rank=rank(media,wanted,family);if(rank<bestRank){bestRank=rank;best=media;}
            }
            if(best==null||bestRank>6)return new Search(new Meta("",0),false,false);
            return new Search(parseMedia(best),true,false);
        }catch(Exception malformed){return new Search(new Meta("",0),false,true);}
    }
    private static int rank(JSONObject media,String wanted,String family){
        JSONObject titles=media.optJSONObject("title");int best=99;if(titles==null)return 50;
        for(String key:new String[]{"romaji","english","native"}){
            String candidate=normalize(titles.optString(key,""));if(candidate.isEmpty())continue;
            if(candidate.equals(wanted)||candidate.equals(family))return 0;
            if(wanted.length()>=8&&(candidate.startsWith(wanted)||wanted.startsWith(candidate)))return 1;
            if(family.length()>=8&&(candidate.startsWith(family)||family.startsWith(candidate)))return 2;
            if(containsLoose(candidate,wanted)||containsLoose(wanted,candidate))best=Math.min(best,3);
        }
        return best;
    }
    private static boolean containsLoose(String a,String b){int shorter=Math.min(a.length(),b.length());if(shorter<12)return false;for(int n=0;n+12<=a.length();n++)if(b.contains(a.substring(n,n+12)))return true;return false;}
    private static String normalize(String value){return value==null?"":java.text.Normalizer.normalize(value,java.text.Normalizer.Form.NFKC).toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+","");}
    private static Meta parseMedia(JSONObject media){
        if(media==null)return new Meta("",0);
        String banner=media.optString("bannerImage","");if(!banner.startsWith("https://"))banner="";
        int raw=media.optInt("averageScore",0);if(raw<=0)raw=media.optInt("meanScore",0);
        double score=raw<=0?0:Math.round(raw/10.0*10)/10.0;if(score<1||score>10)score=0;
        return new Meta(banner,score);
    }
    private static double safeJikan(String search,String endpoint){try{return queryJikan(search,endpoint);}catch(Exception unavailable){return 0;}}
    static double queryJikan(String search,String endpoint)throws Exception{
        okhttp3.HttpUrl url=okhttp3.HttpUrl.get(endpoint).newBuilder().addQueryParameter("q",search).addQueryParameter("limit","1").addQueryParameter("sfw","true").build();
        Request request=new Request.Builder().url(url).header("User-Agent",SourceNetwork.USER_AGENT).header("Accept","application/json").build();
        for(int attempt=0;attempt<2;attempt++){
            pace();
            try(Response response=JIKAN.newCall(request).execute()){
                if((response.code()==429||response.code()>=500)&&attempt==0){if(sleepBackoff(0))continue;return 0;}
                if(!response.isSuccessful()||response.body()==null)return 0;
                return parseJikan(response.body().string());
            }
        }
        return 0;
    }
    static double parseJikan(String json){try{JSONArray data=new JSONObject(json).optJSONArray("data");if(data==null||data.length()==0)return 0;JSONObject first=data.optJSONObject(0);if(first==null||first.isNull("score"))return 0;double score=first.optDouble("score",0);return score>=1&&score<=10?Math.round(score*10)/10.0:0;}catch(Exception malformed){return 0;}}
    static Meta parseMeta(String json){
        try{
            JSONObject root=new JSONObject(json),data=root.optJSONObject("data");if(data==null)return new Meta("",0);
            JSONObject media=data.optJSONObject("Media");
            if(media==null){JSONArray list=data.optJSONObject("Page")==null?null:data.optJSONObject("Page").optJSONArray("media");if(list!=null&&list.length()>0)media=list.optJSONObject(0);}
            return parseMedia(media);
        }catch(Exception malformed){return new Meta("",0);}
    }
    static String parse(String json){return parseMeta(json).banner();}
    static double parseScore(String json){return parseMeta(json).score();}
}
