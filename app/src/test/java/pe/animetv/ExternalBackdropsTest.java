package pe.animetv;
import okhttp3.mockwebserver.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.RobolectricTestRunner;import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28)
public class ExternalBackdropsTest {
    @Test public void parsesOnlyHttpsBannerFromAniListResponse(){
        assertEquals("https://s4.anilist.co/file/banner.jpg",ExternalBackdrops.parse("{\"data\":{\"Media\":{\"bannerImage\":\"https://s4.anilist.co/file/banner.jpg\"}}}"));
        assertEquals("",ExternalBackdrops.parse("{\"data\":{\"Media\":{\"bannerImage\":null}}}"));
        assertEquals("",ExternalBackdrops.parse("{\"data\":{\"Media\":{\"bannerImage\":\"http://insecure.example/b.jpg\"}}}"));
        assertEquals("",ExternalBackdrops.parse("{\"errors\":[{\"message\":\"Not found\"}]}"));
        assertEquals("",ExternalBackdrops.parse("not json"));
    }
    @Test public void parsesDecimalScoreFromAverageOrMean(){
        assertEquals(8.2,ExternalBackdrops.parseScore("{\"data\":{\"Media\":{\"averageScore\":82,\"meanScore\":80}}}"),0.0001);
        assertEquals(7.5,ExternalBackdrops.parseScore("{\"data\":{\"Media\":{\"averageScore\":null,\"meanScore\":75}}}"),0.0001);
        assertEquals(0,ExternalBackdrops.parseScore("{\"data\":{\"Media\":{}}}"),0.0001);
        assertEquals(0,ExternalBackdrops.parseScore("{\"errors\":[]}"),0.0001);
    }
    @Test public void jikanIsUsedWhenAniListHasNoScore()throws Exception{
        assertEquals(7.6,ExternalBackdrops.parseJikan("{\"data\":[{\"score\":7.6}]}"),0.0001);
        assertEquals(0,ExternalBackdrops.parseJikan("{\"data\":[{\"score\":null}]}"),0.0001);
        assertEquals(0,ExternalBackdrops.parseJikan("{\"data\":[]}"),0.0001);
        assertEquals(0,ExternalBackdrops.parseJikan("not json"),0.0001);
        try(MockWebServer list=new MockWebServer();MockWebServer jikan=new MockWebServer()){
            list.start();jikan.start();
            list.enqueue(new MockResponse().setBody("{\"data\":{\"Media\":{\"bannerImage\":\"https://s4.anilist.co/file/j.jpg\",\"averageScore\":null}}}"));
            jikan.enqueue(new MockResponse().setBody("{\"data\":[{\"score\":7.6}]}"));
            ExternalBackdrops.Meta meta=ExternalBackdrops.meta("Jikan Fallback Unique Anime",list.url("/graphql").toString(),jikan.url("/anime").toString());
            assertEquals("https://s4.anilist.co/file/j.jpg",meta.banner());assertEquals(7.6,meta.score(),0.0001);
            RecordedRequest request=jikan.takeRequest(2,java.util.concurrent.TimeUnit.SECONDS);assertNotNull(request);assertTrue(request.getPath().contains("q=Jikan"));
        }
    }
    @Test public void scoreQueryUsesSameSingleLookupForBannerAndRating()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.start();
            server.enqueue(new MockResponse().setBody("{\"data\":{\"Media\":{\"bannerImage\":\"https://s4.anilist.co/file/x.jpg\",\"averageScore\":84}}}"));
            ExternalBackdrops.Meta meta=ExternalBackdrops.meta("Score Test Anime",server.url("/graphql").toString());
            assertEquals("https://s4.anilist.co/file/x.jpg",meta.banner());assertEquals(8.4,meta.score(),0.0001);
            assertEquals(8.4,ExternalBackdrops.score("Score Test Anime",server.url("/graphql").toString()),0.0001);
            assertEquals(1,server.getRequestCount());
        }
    }
    @Test public void scoresJapaneseAndEnglishTitlesWithoutStrippingNonLatinCharacters()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.start();
            server.enqueue(new MockResponse().setBody("{\"data\":{\"Page\":{\"media\":[{\"title\":{\"romaji\":\"Shingeki no Kyojin Test\",\"english\":\"Attack on Titan Test\",\"native\":\"進撃の巨人テスト\"},\"bannerImage\":null,\"averageScore\":85}]}}}"));
            server.enqueue(new MockResponse().setBody("{\"data\":{\"Page\":{\"media\":[{\"title\":{\"romaji\":\"Shingeki no Kyojin Test\",\"english\":\"Attack on Titan Test EN\",\"native\":\"進撃の巨人テスト\"},\"bannerImage\":null,\"averageScore\":86}]}}}"));
            String endpoint=server.url("/graphql").toString(),jikan=server.url("/jikan").toString();
            assertEquals(8.5,ExternalBackdrops.meta("進撃の巨人テスト",endpoint,jikan).score(),0.0001);
            assertEquals(8.6,ExternalBackdrops.meta("Attack on Titan Test EN",endpoint,jikan).score(),0.0001);
        }
    }
    @Test public void queriesAniListByTitleAndFallsBackToFamilyName()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.start();
            server.enqueue(new MockResponse().setBody("{\"data\":{\"Media\":{\"bannerImage\":null}}}"));
            server.enqueue(new MockResponse().setBody("{\"data\":{\"Media\":{\"bannerImage\":\"https://s4.anilist.co/file/family-banner.jpg\"}}}"));
            String banner=ExternalBackdrops.find("Unique Test Anime 2nd Season",server.url("/graphql").toString());
            assertEquals("https://s4.anilist.co/file/family-banner.jpg",banner);
            RecordedRequest first=server.takeRequest(2,java.util.concurrent.TimeUnit.SECONDS);assertTrue(first.getBody().readUtf8().contains("Unique Test Anime 2nd Season"));
            RecordedRequest second=server.takeRequest(2,java.util.concurrent.TimeUnit.SECONDS);String body=second.getBody().readUtf8();assertTrue(body,body.toLowerCase().contains("unique test anime"));
        }
    }
    @Test public void retriesRateLimitedScoreLookupAfterBackoff()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            server.start();
            server.enqueue(new MockResponse().setResponseCode(429));
            server.enqueue(new MockResponse().setBody("{\"data\":{\"Media\":{\"bannerImage\":null,\"averageScore\":82}}}"));
            assertEquals(8.2,ExternalBackdrops.score("Rate Limited Retry Anime",server.url("/graphql").toString()),0.0001);
            assertEquals(2,server.getRequestCount());
        }
    }
}
