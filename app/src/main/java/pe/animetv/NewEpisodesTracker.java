package pe.animetv;
import android.os.Handler;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;
import static pe.animetv.Models.*;

/** Checks airing favorites in the background (throttled, own thread) and reports when the new-episode list changed. */
final class NewEpisodesTracker {
    static final long INTERVAL_MS=300000L;
    private final Store store;private final Handler main;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"new-episodes");t.setDaemon(true);return t;});
    private final AtomicBoolean checking=new AtomicBoolean(false);private long lastCheck;
    NewEpisodesTracker(Store store,Handler main){this.store=store;this.main=main;}
    void refresh(Runnable onChanged){
        if(checking.get())return;long now=android.os.SystemClock.elapsedRealtime();
        if(lastCheck!=0&&now>=lastCheck&&now-lastCheck<INTERVAL_MS)return;
        JSONArray favorites=store.favorites();final List<Anime> candidates=new ArrayList<>();
        for(int n=0;n<favorites.length();n++){JSONObject f=favorites.optJSONObject(n);if(f==null)continue;String url=f.optString("url");String status=store.status(url).toLowerCase(Locale.ROOT);if(!Sources.realUrl(url,store.adult)||!status.startsWith("en emisi"))continue;candidates.add(new Anime(f.optString("title"),url,f.optString("image"),"",""));}
        if(candidates.isEmpty()||!checking.compareAndSet(false,true))return;
        lastCheck=now;final String before=store.newEpisodesSignature();
        worker.execute(()->{
            try{
                for(Anime item:candidates){if(Thread.currentThread().isInterrupted())break;try{Detail detail=Sources.forUrl(item.url(),null,store.adult).detail(item);if(detail.episodes().isEmpty())continue;Episode latest=detail.episodes().get(detail.episodes().size()-1);store.observeLatestEpisode(item.url(),latest.url(),latest.name(),detail.status());}catch(Exception ignored){}}
            }finally{checking.set(false);}
            if(!before.equals(store.newEpisodesSignature()))main.post(onChanged);
        });
    }
    void shutdown(){worker.shutdownNow();}
}
