package pe.animetv;
import org.junit.Test;import org.junit.runner.RunWith;import org.robolectric.RobolectricTestRunner;import org.robolectric.RuntimeEnvironment;import org.robolectric.annotation.Config;
import org.json.JSONArray;import static org.junit.Assert.*;import static pe.animetv.Models.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28)
public class StoreNewEpisodesTest {
    @Test public void firstObservationIsBaselineAndLaterEpisodeRaisesNewFlagUntilSeen(){
        Store store=new Store(RuntimeEnvironment.getApplication());
        Anime anime=new Anime("Nuevo","https://example.org/new-ep","");
        store.favorite(anime,"Por defecto",true);
        store.observeLatestEpisode(anime.url(),"ep-12","Episodio 12","En emisión");
        assertFalse(store.hasNewEpisode(anime.url()));assertEquals("",store.newEpisodesSignature());
        store.observeLatestEpisode(anime.url(),"ep-12","Episodio 12","En emisión");
        assertFalse(store.hasNewEpisode(anime.url()));
        store.observeLatestEpisode(anime.url(),"ep-13","Episodio 13","En emisión");
        assertTrue(store.hasNewEpisode(anime.url()));assertEquals("Episodio 13",store.newEpisodeLabel(anime.url()));
        assertTrue(store.newEpisodesSignature().contains(anime.url()+"=Episodio 13"));
        store.markLatestSeen(anime.url(),"ep-13","En emisión");
        assertFalse(store.hasNewEpisode(anime.url()));assertEquals("",store.newEpisodesSignature());
        store.observeLatestEpisode(anime.url(),"ep-13","Episodio 13","En emisión");
        assertFalse("Seen episode must not come back as new",store.hasNewEpisode(anime.url()));
    }
    @Test public void pruneDropsMetadataForAnimeOutsideFavoritesAndHistory(){
        Store store=new Store(RuntimeEnvironment.getApplication());
        Anime favorite=new Anime("Fav","https://example.org/prune-fav",""),seen=new Anime("Hist","https://example.org/prune-hist",""),other=new Anime("Otro","https://example.org/prune-other","");
        store.favorite(favorite,"Por defecto",true);store.rememberAnime(seen);
        for(Anime anime:new Anime[]{favorite,seen,other}){store.poster(anime.url(),"https://example.org/p.jpg");store.type(anime.url(),"Serie");store.score(anime.url(),8f);store.banner(anime.url(),"https://example.org/b.jpg");store.backdrop(anime.url(),"https://example.org/d.jpg");store.publication(anime.url(),"ayer");store.status(anime.url(),"En emisión");store.observeLatestEpisode(anime.url(),"ep-1","Episodio 1","En emisión");store.observeLatestEpisode(anime.url(),"ep-2","Episodio 2","En emisión");}
        int removed=store.pruneMetadata();
        assertTrue(removed>0);
        assertEquals("https://example.org/p.jpg",store.poster(favorite.url()));assertEquals(8f,store.score(favorite.url()),0.001f);assertEquals("Serie",store.type(seen.url()));
        assertEquals("",store.poster(other.url()));assertEquals(-1f,store.score(other.url()),0f);assertEquals("",store.type(other.url()));assertEquals("",store.banner(other.url()));assertEquals("",store.status(other.url()));
        assertFalse(store.hasNewEpisode(seen.url()));assertTrue(store.hasNewEpisode(favorite.url()));
        store.favorite(favorite,"Por defecto",false);assertFalse(store.hasNewEpisode(favorite.url()));
    }
    @Test public void restartEpisodeClearsWatchedStateAndResumePosition(){
        Store store=new Store(RuntimeEnvironment.getApplication());String url="https://example.org/restart-episode";
        store.progress(url,960,1000);assertTrue(store.watched(url));assertEquals(960,store.position(url));
        store.restartEpisode(url);assertFalse(store.watched(url));assertEquals(0,store.position(url));assertEquals(0,store.progress(url));
        store.progress(url,100,1000);assertFalse(store.watched(url));assertEquals(100,store.position(url));
        store.progress(url,960,1000);assertTrue(store.watched(url));
    }
    @Test public void corruptHistoryAndFavoritesEntriesAreIgnoredWithoutCrashing(){
        android.content.Context context=RuntimeEnvironment.getApplication();
        context.getSharedPreferences("anime-tv",0).edit().putString("history","[null,{\"url\":\"https://example.org/keep\",\"title\":\"Keep\"}]").putString("favorites","[null]").commit();
        Store store=new Store(context);
        assertFalse(store.isFavorite("https://example.org/keep"));
        store.rememberAnime(new Anime("Nuevo","https://example.org/added","","Serie"));
        JSONArray history=store.history();assertEquals(2,history.length());
        store.favorite(new Anime("Fav","https://example.org/fav","","Serie"),"Por defecto",true);
        assertTrue(store.isFavorite("https://example.org/fav"));assertEquals(1,store.favorites().length());
    }
    @Test public void scoreIsPersistedOnlyWhenPositive(){
        Store store=new Store(RuntimeEnvironment.getApplication());
        assertEquals(-1f,store.score("anime-score"),0f);store.score("anime-score",8.4f);assertEquals(8.4f,new Store(RuntimeEnvironment.getApplication()).score("anime-score"),0.001f);
        store.score("anime-score-zero",0f);assertEquals(-1f,store.score("anime-score-zero"),0f);
    }
}
