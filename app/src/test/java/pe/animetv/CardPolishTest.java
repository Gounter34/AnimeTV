package pe.animetv;
import android.graphics.Bitmap;import android.graphics.Color;
import android.os.Looper;import android.view.*;import android.widget.*;
import java.io.ByteArrayOutputStream;import java.lang.reflect.*;import java.util.*;import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.mockwebserver.*;import okio.Buffer;
import org.junit.*;import org.junit.runner.RunWith;
import org.robolectric.*;import org.robolectric.android.controller.ActivityController;import org.robolectric.annotation.Config;
import static org.junit.Assert.*;import static pe.animetv.Models.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w960dp-h540dp-land-xhdpi")
public class CardPolishTest {
    public static class DelayedActivity extends TvScreenTest.FakeActivity {
        static CountDownLatch metadataEntered=new CountDownLatch(1),metadataRelease=new CountDownLatch(1);
        protected Source createSource(){return new Source(){
            public String id(){return "fake";}public String name(){return "Fake";}public String baseUrl(){return "https://example.org";}
            public List<Anime> catalog(String q,int p,Map<String,String> f){return List.of();}
            public List<Models.Filter> filters(){return List.of();}
            public Detail detail(Anime a){metadataEntered.countDown();try{metadataRelease.await(5,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}Anime resolved=new Anime(a.title(),a.url(),a.image(),"Serie","En emisión");return new Detail(resolved,"Una historia",List.of(new Episode("Episodio 1",a.url()+"/1")),List.of(),"Serie","2026","En emisión");}
            public List<Server> servers(Episode e){return List.of();}public Stream resolve(Server s,String url){return null;}
            public List<RecentEpisode> recent(){return List.of();}public List<CalendarEntry> calendar(){return List.of();}
        };}
    }
    private final class Paths extends Dispatcher {
        final Map<String,AtomicInteger> counts=new ConcurrentHashMap<>();
        public MockResponse dispatch(RecordedRequest request){counts.computeIfAbsent(request.getPath(),key->new AtomicInteger()).incrementAndGet();return new MockResponse().setBody(new Buffer().write(png()));}
        int count(String path){AtomicInteger value=counts.get(path);return value==null?0:value.get();}
    }
    private static byte[] png(){Bitmap image=Bitmap.createBitmap(80,120,Bitmap.Config.ARGB_8888);image.eraseColor(Color.BLUE);ByteArrayOutputStream out=new ByteArrayOutputStream();image.compress(Bitmap.CompressFormat.PNG,100,out);image.recycle();return out.toByteArray();}
    private Object call(MainActivity a,String method,Class<?>[] types,Object...args)throws Exception{Method m=MainActivity.class.getDeclaredMethod(method,types);m.setAccessible(true);return m.invoke(a,args);}
    private Object field(MainActivity a,String name)throws Exception{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);}
    private void settle()throws Exception{for(int n=0;n<4;n++){Shadows.shadowOf(Looper.getMainLooper()).idle();Thread.sleep(15);}}
    private void layout(View view,int width,int height){view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));view.layout(0,0,width,height);}
    @Test public void skeletonStaysUntilMetadataAndRevealsAllContentAtOnce()throws Exception{
        DelayedActivity.metadataEntered=new CountDownLatch(1);DelayedActivity.metadataRelease=new CountDownLatch(1);
        ActivityController<DelayedActivity> controller=Robolectric.buildActivity(DelayedActivity.class).setup().visible().windowFocusChanged(true);MainActivity activity=controller.get();
        try{
            Anime anime=new Anime("Skeleton Test","https://example.org/anime/skeleton","","","");
            FrameLayout card=(FrameLayout)call(activity,"portrait",new Class<?>[]{Anime.class,String.class,Runnable.class},anime,"",(Runnable)()->{});
            View skeleton=card.findViewWithTag("card-skeleton"),poster=card.findViewWithTag("card-poster");TextView label=card.findViewWithTag("card-title");
            assertNotNull(skeleton);assertEquals(View.VISIBLE,skeleton.getVisibility());assertEquals(0f,poster.getAlpha(),.001f);assertEquals(0f,label.getAlpha(),.001f);
            FrameLayout screen=new FrameLayout(activity);screen.addView(card,new FrameLayout.LayoutParams(280,420));activity.setContentView(screen);settle();
            assertTrue("Metadata request must start",DelayedActivity.metadataEntered.await(2,TimeUnit.SECONDS));
            assertEquals("Skeleton remains visible while metadata is pending",View.VISIBLE,skeleton.getVisibility());assertEquals(0f,poster.getAlpha(),.001f);assertEquals(0f,label.getAlpha(),.001f);
            DelayedActivity.metadataRelease.countDown();
            for(int n=0;n<100&&skeleton.getVisibility()!=View.GONE;n++){settle();}
            assertEquals(View.GONE,skeleton.getVisibility());assertEquals(1f,poster.getAlpha(),.001f);assertEquals(1f,label.getAlpha(),.001f);assertEquals(View.VISIBLE,card.findViewWithTag("status").getVisibility());assertEquals("Serie",((TextView)card.findViewWithTag("type")).getText().toString());
        }finally{DelayedActivity.metadataRelease.countDown();controller.pause().stop().destroy();}
    }
    @Test public void focusingRailCardPrefetchesNeighborPosters()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            Paths paths=new Paths();server.setDispatcher(paths);server.start();
            ActivityController<TvScreenTest.FakeActivity> controller=Robolectric.buildActivity(TvScreenTest.FakeActivity.class).setup().visible().windowFocusChanged(true);MainActivity activity=controller.get();
            try{
                TvRowsView.Rail rail=new TvRowsView.Rail(activity);List<FrameLayout> cards=new ArrayList<>();
                for(int n=1;n<=8;n++){
                    Anime anime=new Anime("Anime "+n,server.url("/anime/"+n).toString(),server.url("/"+n+".png").toString(),"Serie","Finalizado");
                    FrameLayout card=(FrameLayout)call(activity,"portrait",new Class<?>[]{Anime.class,String.class,Runnable.class},anime,"",(Runnable)()->{});
                    rail.model.addView(card,new LinearLayout.LayoutParams(280,420));cards.add(card);
                }
                FrameLayout root=new FrameLayout(activity);root.addView(rail,new FrameLayout.LayoutParams(320,500));activity.setContentView(root);layout(root,320,500);settle();layout(root,320,500);
                FrameLayout target=cards.get(4);target.setFocusableInTouchMode(true);rail.restoreFocus(target);settle();
                assertTrue("Target card should own focus",target.hasFocus());
                View.OnFocusChangeListener focusListener=target.getOnFocusChangeListener();assertNotNull(focusListener);focusListener.onFocusChange(target,true);
                for(int n=0;n<120&&(paths.count("/3.png")==0||paths.count("/4.png")==0||paths.count("/6.png")==0||paths.count("/7.png")==0);n++){settle();Thread.sleep(25);}
                assertTrue("Two cards to the left must be prefetched",paths.count("/3.png")>0&&paths.count("/4.png")>0);
                assertTrue("Two cards to the right must be prefetched",paths.count("/6.png")>0&&paths.count("/7.png")>0);
            }finally{controller.pause().stop().destroy();}
        }
    }
    @Test public void prefetchedArtworkIsReusedWithoutSecondDownload()throws Exception{
        try(MockWebServer server=new MockWebServer()){
            Paths paths=new Paths();server.setDispatcher(paths);server.start();
            ActivityController<TvScreenTest.FakeActivity> controller=Robolectric.buildActivity(TvScreenTest.FakeActivity.class).setup().visible();MainActivity activity=controller.get();
            try{
                String url=server.url("/prefetched.png").toString();int width=activity.dp(180),key=width;
                call(activity,"prefetchImage",new Class<?>[]{String.class,int.class},url,width);
                android.util.LruCache images=(android.util.LruCache)field(activity,"images");
                for(int n=0;n<120&&images.get(url+"|"+key)==null;n++){settle();Thread.sleep(25);}
                assertNotNull(images.get(url+"|"+key));
                ImageView view=new ImageView(activity);activity.setContentView(view);call(activity,"image",new Class<?>[]{ImageView.class,String.class,int.class},view,url,width);
                assertNotNull("Prefetched bitmap is applied synchronously",view.getDrawable());assertEquals(1,paths.count("/prefetched.png"));
            }finally{controller.pause().stop().destroy();}
        }
    }
}
