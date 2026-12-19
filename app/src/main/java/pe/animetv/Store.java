package pe.animetv;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;
import static pe.animetv.Models.*;

public final class Store {
    static final String NORMAL_PREFS="anime-tv",ADULT_PREFS="anime-tv-adult";
    final boolean adult;private final SharedPreferences p;private final String defaultSource;
    public Store(Context c) { this(c,NORMAL_PREFS,"animeav1",false); }
    public Store(Context c,boolean adult,String defaultSource){this(c,adult?ADULT_PREFS:NORMAL_PREFS,defaultSource,adult);}
    private Store(Context c,String name,String defaultSource,boolean adult){this.adult=adult;this.defaultSource=defaultSource;p=c.getSharedPreferences(name,Context.MODE_PRIVATE);}
    public float speed(){return p.getFloat("playback-speed",1f);}
    public void speed(float speed){if(!Float.isNaN(speed)&&!Float.isInfinite(speed)&&speed>=.25f&&speed<=2f)p.edit().putFloat("playback-speed",speed).apply();}
    public String source(){return p.getString("source",defaultSource);}
    public void source(String id){p.edit().putString("source",id).apply();}
    public String type(String url) { return p.getString("type:"+url,""); }
    public String poster(String url){return p.getString("poster:"+url,"");}
    public void poster(String url,String image){if(!image.isBlank())p.edit().putString("poster:"+url,image).apply();}
    public void type(String url,String type) { if(!type.isBlank())p.edit().putString("type:"+url,type).apply(); }
    public String status(String url){return System.currentTimeMillis()-p.getLong("status-time:"+url,0)<86400000?p.getString("status:"+url,""):"";}
    public void status(String url,String value){if(value.isBlank())return;long now=System.currentTimeMillis(),time=p.getLong("status-time:"+url,0);if(value.equals(p.getString("status:"+url,""))&&now>=time&&now-time<21600000L)return;p.edit().putString("status:"+url,value).putLong("status-time:"+url,now).apply();}
    /** Drops cached metadata for anime no longer present in favorites/history so the preferences file stays bounded. */
    public int pruneMetadata(){
        Set<String> keep=new HashSet<>(),favoritesUrls=new HashSet<>();JSONArray fav=favorites();for(int n=0;n<fav.length();n++){JSONObject f=fav.optJSONObject(n);if(f!=null){String url=f.optString("url");keep.add(url);favoritesUrls.add(url);}}
        JSONArray hist=history();for(int n=0;n<hist.length();n++){JSONObject h=hist.optJSONObject(n);if(h!=null)keep.add(h.optString("url"));}
        SharedPreferences.Editor edit=null;int removed=0;
        for(String key:new ArrayList<>(p.getAll().keySet())){
            String url=null;boolean favoriteOnly=false;
            if(key.startsWith("poster:")||key.startsWith("type:")||key.startsWith("status:")||key.startsWith("status-time:")||key.startsWith("publication:")||key.startsWith("backdrop:")||key.startsWith("banner:")||key.startsWith("score:"))url=key.substring(key.indexOf(':')+1);
            else if(key.startsWith("latest:")||key.startsWith("new-episode:")||key.startsWith("new-episode-label:")){url=key.substring(key.indexOf(':')+1);favoriteOnly=true;}
            if(url==null||url.isBlank())continue;
            if(favoriteOnly?favoritesUrls.contains(url):keep.contains(url))continue;
            if(edit==null)edit=p.edit();edit.remove(key);removed++;
        }
        if(edit!=null)edit.apply();return removed;
    }
    public String backdrop(String url){return p.getString("backdrop:"+url,"");}
    public void backdrop(String url,String image){if(!image.isBlank())p.edit().putString("backdrop:"+url,image).apply();}
    public String publication(String url){return p.getString("publication:"+url,"");}
    public void publication(String url,String value){if(!value.isBlank())p.edit().putString("publication:"+url,value).apply();}
    public int seconds(String key) { return p.getInt(key, key.equals("timeline")?30:key.equals("forward") || key.equals("backward") ? 5 : 85); }
    public void seconds(String key, int value) { p.edit().putInt(key, Math.max(1, Math.min(value, 600))).apply(); }
    /** Segundos de margen antes de pasar automáticamente al siguiente episodio; 0 lo desactiva. */
    public int autoNext(){return p.getInt("auto-next",10);}
    public void autoNext(int value){p.edit().putInt("auto-next",Math.max(0,Math.min(value,120))).apply();}
    public String language() { return p.getString("language","SUB"); }
    public void language(String language) { p.edit().putString("language",language).apply(); }
    public boolean automatic() { return p.getBoolean("automatic", true); }
    public void automatic(boolean value) { p.edit().putBoolean("automatic", value).apply(); }
    public String serverDefault(String source){return p.getString("server-default:"+source,p.getBoolean("automatic",true)?"auto":"ask");}
    public void serverDefault(String source,String server){p.edit().putString("server-default:"+source,server).apply();}
    @androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
    public int resizeMode() { return VideoResize.normalize(p.getInt("video-resize",androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT)); }
    public void resizeMode(int mode) { p.edit().putInt("video-resize",VideoResize.normalize(mode)).apply(); }
    public boolean textureSurface() { return p.getBoolean("texture-surface",true); }
    public void textureSurface(boolean value) { p.edit().putBoolean("texture-surface",value).apply(); }
    public String diagnostics() { return p.getString("diagnostics",""); }
    public void diagnostic(String line) { String old=diagnostics(); String next=old+"\n"+line; if(next.length()>4000)next=next.substring(next.length()-4000); p.edit().putString("diagnostics",next).apply(); }
    public long position(String url) { return p.getLong("position:" + url, 0); }
    public void position(String url, long value) { p.edit().putLong("position:" + url, Math.max(0, value)).apply(); }
    public long duration(String url) { return p.getLong("duration:"+url,0); }
    public boolean watched(String url) { return p.getBoolean("watched:"+url,false); }
    public void watched(String url,boolean value) {
        p.edit().putBoolean("watched:"+url,value).apply();
    }
    public void markPreviousEpisodes(List<Models.Episode> episodes,int exclusiveEnd) {
        if(exclusiveEnd<0||exclusiveEnd>episodes.size())throw new IllegalArgumentException("Episodio fuera de rango");
        SharedPreferences.Editor edit=p.edit();
        for(int n=0;n<exclusiveEnd;n++)edit.putBoolean("watched:"+episodes.get(n).url(),true);
        edit.apply();
    }
    public void unmarkPreviousEpisodes(List<Models.Episode> episodes,int exclusiveEnd) {
        if(exclusiveEnd<0||exclusiveEnd>episodes.size())throw new IllegalArgumentException("Episodio fuera de rango");
        SharedPreferences.Editor edit=p.edit();
        for(int n=0;n<exclusiveEnd;n++)edit.putBoolean("watched:"+episodes.get(n).url(),false);
        edit.apply();
    }
    public int progress(String url) { long d=duration(url);return d>0?(int)Math.min(1000,position(url)*1000/d):0; }
    public boolean finished(String url){ long d=duration(url);return watched(url)||(d>0&&position(url)>=d*0.95); }
    public void progress(String url,long position,long duration) { if(duration<=0)return; boolean complete=watched(url)||position>=duration*0.95; p.edit().putLong("position:"+url,Math.max(0,position)).putLong("duration:"+url,duration).putBoolean("watched:"+url,complete).apply(); if(complete)removeContinueForEpisode(url); }
    /** Completed episodes leave "Seguir viendo" even when progress was saved while pausing or leaving playback. */
    public void removeContinueForEpisode(String episodeUrl) {
        if(episodeUrl==null||episodeUrl.isBlank())return;
        JSONArray old=history(),kept=new JSONArray();boolean changed=false;
        for(int n=0;n<old.length();n++){JSONObject item=old.optJSONObject(n);if(item!=null&&episodeUrl.equals(lastEpisode(item.optString("url")))){changed=true;continue;}if(item!=null)kept.put(item);else changed=true;}
        if(changed){p.edit().putString("history",kept.toString()).apply();pruneMetadata();}
    }
    /** Drops legacy entries whose last episode is already watched or past 95%. */
    public boolean pruneContinueWatching() {
        JSONArray old=history(),kept=new JSONArray();boolean changed=false;
        for(int n=0;n<old.length();n++){JSONObject item=old.optJSONObject(n);if(item==null){changed=true;continue;}String last=lastEpisode(item.optString("url"));if(!last.isBlank()&&finished(last)){changed=true;continue;}kept.put(item);}
        if(changed){p.edit().putString("history",kept.toString()).apply();pruneMetadata();}return changed;
    }
    /** "Empezar de cero": clears saved progress and watched state so replay starts fresh. */
    public void restartEpisode(String url){if(url==null||url.isBlank())return;p.edit().remove("position:"+url).remove("duration:"+url).remove("watched:"+url).apply();}
    public float score(String url) { return p.getFloat("score:"+url,-1f); }
    public void score(String url,float value) { if(url!=null&&!url.isBlank()&&value>0)p.edit().putFloat("score:"+url,value).apply(); }
    public String newEpisodeLabel(String anime) { return p.getString("new-episode-label:"+anime,""); }
    public boolean hasNewEpisode(String anime) { return p.getBoolean("new-episode:"+anime,false); }
    /** First observation stores the baseline; a different latest episode later raises the new-episode flag. */
    public void observeLatestEpisode(String anime,String episodeUrl,String label,String status) {
        if(anime==null||anime.isBlank()||episodeUrl==null||episodeUrl.isBlank())return;
        if(status!=null&&!status.isBlank())status(anime,status);
        String known=p.getString("latest:"+anime,"");
        if(known.isBlank()){p.edit().putString("latest:"+anime,episodeUrl).putBoolean("new-episode:"+anime,false).putString("new-episode-label:"+anime,"").apply();return;}
        if(!known.equals(episodeUrl))p.edit().putString("latest:"+anime,episodeUrl).putBoolean("new-episode:"+anime,true).putString("new-episode-label:"+anime,label==null?"":label).apply();
    }
    /** Opening the anime marks its latest episode as seen and clears the new-episode flag. */
    public void markLatestSeen(String anime,String latestEpisodeUrl,String status) {
        if(anime==null||anime.isBlank())return;
        if(status!=null&&!status.isBlank())status(anime,status);
        android.content.SharedPreferences.Editor e=p.edit().putBoolean("new-episode:"+anime,false).putString("new-episode-label:"+anime,"");
        if(latestEpisodeUrl!=null&&!latestEpisodeUrl.isBlank())e.putString("latest:"+anime,latestEpisodeUrl);
        e.apply();
    }
    public String newEpisodesSignature() {
        StringBuilder out=new StringBuilder();JSONArray favorites=favorites();
        for(int n=0;n<favorites.length();n++){JSONObject f=favorites.optJSONObject(n);if(f==null)continue;String url=f.optString("url");if(hasNewEpisode(url))out.append(url).append('=').append(newEpisodeLabel(url)).append(';');}
        return out.toString();
    }
    public String banner(String url) { return p.getString("banner:"+url,""); }
    public void banner(String url,String value) { if(url!=null&&!url.isBlank()&&value!=null&&!value.isBlank())p.edit().putString("banner:"+url,value).apply(); }
    public String lastEpisode(String anime) { return p.getString("last-episode:"+anime,""); }
    public void lastEpisode(String anime,String episode) { if(anime!=null&&!anime.isBlank())p.edit().putString("last-episode:"+anime,episode).apply(); }
    public boolean episodeList(){return p.getBoolean("episode-list",false);}
    public void episodeList(boolean value){p.edit().putBoolean("episode-list",value).apply();}
    public String preferredHost() { return p.getString("preferred-host", ""); }
    public void preferredHost(String value) { p.edit().putString("preferred-host", value).apply(); }
    public String lastEpisodeName(String anime) { return anime==null?"":p.getString("last-episode-name:"+anime,""); }
    public void lastEpisodeName(String anime,String name) { if(anime!=null&&!anime.isBlank()&&name!=null&&!name.isBlank())p.edit().putString("last-episode-name:"+anime,name).apply(); }
    public List<String> categories() {
        List<String> out = new ArrayList<>(); out.add("Por defecto");
        try { JSONArray a = new JSONArray(p.getString("categories", "[]")); for(int i=0;i<a.length();i++) out.add(a.getString(i)); } catch(JSONException ignored) {}
        return out;
    }
    public void addCategory(String name) {
        name = name.trim(); if(name.isEmpty() || categories().contains(name)) return;
        List<String> names = categories(); names.remove(0); names.add(name);
        p.edit().putString("categories", new JSONArray(names).toString()).apply();
    }
    public JSONArray favorites() { try { return new JSONArray(p.getString("favorites", "[]")); } catch(JSONException e) { return new JSONArray(); } }
    public JSONArray history() { try { return new JSONArray(p.getString("history","[]")); } catch(JSONException e) { return new JSONArray(); } }
    public void removeContinueWatching(String animeUrl) {
        JSONArray kept=new JSONArray(),old=history();
        for(int n=0;n<old.length();n++){JSONObject item=old.optJSONObject(n);if(item!=null&&!item.optString("url").equals(animeUrl))kept.put(item);}
        p.edit().putString("history",kept.toString()).apply();pruneMetadata();
    }
    public void clearContinueWatching(){p.edit().putString("history","[]").apply();pruneMetadata();}
    public void rememberAnime(Anime anime) {
        type(anime.url(),anime.type());
        JSONArray old=history();String image=anime.image()==null?"":anime.image();
        if(image.isBlank())for(int n=0;n<old.length();n++){JSONObject item=old.optJSONObject(n);if(item!=null&&item.optString("url").equals(anime.url())){image=item.optString("image");break;}}
        JSONArray next=new JSONArray();
        try { next.put(new JSONObject().put("title",anime.title()).put("url",anime.url()).put("image",image)); } catch(JSONException ignored) {}
        for(int n=0;n<old.length() && next.length()<40;n++){JSONObject item=old.optJSONObject(n);if(item!=null&&!item.optString("url").equals(anime.url()))next.put(item);}
        p.edit().putString("history",next.toString()).apply();
    }
    public boolean isFavorite(String url) { JSONArray a=favorites(); for(int i=0;i<a.length();i++){JSONObject item=a.optJSONObject(i);if(item!=null&&item.optString("url").equals(url))return true;} return false; }
    public void favorite(Anime anime, String category, boolean enabled) {
        type(anime.url(),anime.type());
        JSONArray next = new JSONArray(), old=favorites();
        for(int i=0;i<old.length();i++){JSONObject item=old.optJSONObject(i);if(item!=null&&!item.optString("url").equals(anime.url()))next.put(item);}
        if(enabled) try { next.put(new JSONObject().put("title",anime.title()).put("url",anime.url()).put("image",anime.image()).put("category",category)); } catch(JSONException ignored) {}
        p.edit().putString("favorites",next.toString()).apply();
        pruneMetadata();
    }
    public void renameCategory(String oldName, String newName) {
        newName=newName.trim(); if(oldName.equals("Por defecto") || newName.isEmpty() || categories().contains(newName)) return;
        replaceCategory(oldName,newName);
    }
    public void deleteCategory(String name) { if(!name.equals("Por defecto")) replaceCategory(name,"Por defecto"); }
    private void replaceCategory(String oldName, String newName) {
        List<String> names=categories(); names.remove(0); names.remove(oldName);
        if(!newName.equals("Por defecto")) names.add(newName);
        JSONArray a=favorites(); for(int i=0;i<a.length();i++) try { if(a.getJSONObject(i).optString("category").equals(oldName)) a.getJSONObject(i).put("category",newName); } catch(JSONException ignored) {}
        p.edit().putString("categories",new JSONArray(names).toString()).putString("favorites",a.toString()).apply();
    }
    public record BackupSummary(int favorites,int history,int episodes){}
    private static final Set<String> BACKUP_EXACT=Set.of("categories","favorites","history");
    private static final List<String> BACKUP_TEXT=List.of("last-episode:","last-episode-name:","type:","poster:","status:","publication:","backdrop:","banner:");
    private static final List<String> BACKUP_LONG=List.of("position:","duration:","status-time:");
    private static boolean backupKey(String key){
        if(key==null)return false;if(BACKUP_EXACT.contains(key))return true;
        return matchesPrefix(key,BACKUP_TEXT)||matchesPrefix(key,BACKUP_LONG)||key.startsWith("watched:")||key.startsWith("score:");
    }
    /** Copia portátil de favoritos, categorías, Seguir viendo y progreso; no incluye ajustes de reproducción. */
    public String exportBackup(){
        JSONObject root=new JSONObject(),data=new JSONObject();
        try{
            root.put("app","AnimeTV");root.put("format",1);root.put("exportedAt",System.currentTimeMillis());
            root.put("data",backupDataObject());
        }catch(JSONException ignored){}
        return root.toString();
    }
    JSONObject backupDataObject(){
        JSONObject data=new JSONObject();
        try{
            Map<String,?> all=p.getAll();List<String> keys=new ArrayList<>(all.keySet());Collections.sort(keys);
            for(String key:keys){if(!backupKey(key))continue;Object value=all.get(key);if(value instanceof Set)value=new JSONArray((Set<?>)value);data.put(key,value);}
        }catch(JSONException ignored){}
        return data;
    }
    /** Copia formato 2 con uno o ambos modos: normal y +18 comparten estructura pero usan preferencias separadas. */
    public static String backupForModes(Context context,boolean includeNormal,boolean includeAdult)throws JSONException{
        if(!includeNormal&&!includeAdult)throw new JSONException("Elige al menos un modo");
        JSONObject root=new JSONObject(),modes=new JSONObject();
        root.put("app","AnimeTV");root.put("format",2);root.put("exportedAt",System.currentTimeMillis());
        if(includeNormal)modes.put("normal",new Store(context,false,Sources.defaultId(false)).backupDataObject());
        if(includeAdult)modes.put("adult",new Store(context,true,Sources.defaultId(true)).backupDataObject());
        root.put("modes",modes);
        return root.toString();
    }
    private static JSONObject backupRoot(String json)throws JSONException{
        if(json==null||json.isBlank())throw new JSONException("Copia vacía");
        JSONObject root=new JSONObject(json);
        if(!"AnimeTV".equals(root.optString("app")))throw new JSONException("Formato no reconocido");
        return root;
    }
    private static JSONObject backupData(String json,boolean adult)throws JSONException{
        JSONObject root=backupRoot(json);int format=root.optInt("format",0);
        if(format==1){JSONObject data=root.optJSONObject("data");if(data==null)throw new JSONException("Faltan datos");return data;}
        if(format==2){JSONObject modes=root.optJSONObject("modes");JSONObject data=modes==null?null:modes.optJSONObject(adult?"adult":"normal");if(data==null)throw new JSONException(adult?"La copia no incluye el modo +18":"La copia no incluye el modo normal");return data;}
        throw new JSONException("Formato no reconocido");
    }
    public static List<String> backupModes(String json)throws JSONException{
        JSONObject root=backupRoot(json);int format=root.optInt("format",0);
        if(format==1)return List.of("normal","adult");
        if(format!=2)throw new JSONException("Formato no reconocido");
        JSONObject modes=root.optJSONObject("modes");if(modes==null)throw new JSONException("Faltan datos");
        List<String> available=new ArrayList<>();if(modes.optJSONObject("normal")!=null)available.add("normal");if(modes.optJSONObject("adult")!=null)available.add("adult");
        if(available.isEmpty())throw new JSONException("La copia no contiene modos");
        return available;
    }
    private static JSONArray backupArray(JSONObject data,String key){
        Object value=data.opt(key);if(value instanceof JSONArray)return (JSONArray)value;
        if(value instanceof String)try{return new JSONArray((String)value);}catch(JSONException ignored){}
        return new JSONArray();
    }
    private static BackupSummary summarizeBackup(JSONObject data){
        JSONArray favorites=backupArray(data,"favorites"),history=backupArray(data,"history");Set<String> episodes=new HashSet<>();
        Iterator<String> keys=data.keys();while(keys.hasNext()){String key=keys.next();for(String prefix:new String[]{"position:","duration:","watched:"})if(key.startsWith(prefix))episodes.add(key.substring(prefix.length()));}
        return new BackupSummary(favorites.length(),history.length(),episodes.size());
    }
    public static BackupSummary inspectBackup(String json)throws JSONException{return summarizeBackup(backupData(json,false));}
    public static BackupSummary inspectBackup(String json,boolean adult)throws JSONException{return summarizeBackup(backupData(json,adult));}
    public BackupSummary importBackup(String json)throws JSONException{return importBackupData(backupData(json,adult));}
    BackupSummary importBackupData(JSONObject data){
        BackupSummary summary=summarizeBackup(data);SharedPreferences.Editor edit=p.edit();
        for(String key:new ArrayList<>(p.getAll().keySet()))if(backupKey(key))edit.remove(key);
        Iterator<String> keys=data.keys();while(keys.hasNext()){
            String key=keys.next();
            if(!backupKey(key))continue;
            if(BACKUP_EXACT.contains(key)||matchesPrefix(key,BACKUP_TEXT))edit.putString(key,data.optString(key,""));
            else if(matchesPrefix(key,BACKUP_LONG))edit.putLong(key,data.optLong(key,0));
            else if(key.startsWith("watched:"))edit.putBoolean(key,data.optBoolean(key,false));
            else if(key.startsWith("score:"))edit.putFloat(key,(float)data.optDouble(key,0));
        }
        edit.apply();pruneMetadata();return summary;
    }
    private static boolean matchesPrefix(String key,List<String> prefixes){for(String prefix:prefixes)if(key.startsWith(prefix))return true;return false;}
}


