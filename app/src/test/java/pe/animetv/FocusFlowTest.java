package pe.animetv;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;
import static pe.animetv.Models.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28,qualifiers="w960dp-h540dp-land-xhdpi")
public class FocusFlowTest {
    public static class FeedActivity extends MainActivity {
        static volatile CountDownLatch gate;
        static volatile List<RecentEpisode> feed=List.of();
        static volatile List<CalendarEntry> schedule=List.of();
        protected Source createSource(){return new Source(){
            public String id(){return "fake";} public String name(){return "Fake";} public String baseUrl(){return "https://example.org";}
            public List<Anime> catalog(String q,int p,Map<String,String> f){return List.of(new Anime("Catalogo","https://example.org/c1","","Serie"));}
            public List<pe.animetv.Models.Filter> filters(){return List.of();}
            public Detail detail(Anime a){return new Detail(a,"",List.of(new Episode("Episodio 1",a.url()+"/1")),List.of(),"Serie","2026","En emisión");}
            public List<Server> servers(Episode e){return List.of();} public Stream resolve(Server s,String u){return null;}
            public List<RecentEpisode> recent(){CountDownLatch g=gate;if(g!=null)try{g.await();}catch(InterruptedException e){Thread.currentThread().interrupt();}return feed;}
            public List<CalendarEntry> calendar(){return schedule;}
        };}
    }
    private ActivityController<FeedActivity> controller;private FeedActivity activity;
    @Before public void prepare(){
        FeedActivity.gate=null;
        FeedActivity.feed=List.of(
            new RecentEpisode(new Anime("Reciente Uno","https://example.org/r1","","Serie"),new Episode("Episodio 1","https://example.org/r1/1"),""),
            new RecentEpisode(new Anime("Reciente Dos","https://example.org/r2","","Serie"),new Episode("Episodio 2","https://example.org/r2/2"),""));
        FeedActivity.schedule=List.of(
            new CalendarEntry(new Anime("Lunes","https://example.org/c1","","Serie"),1,"10:00",600),
            new CalendarEntry(new Anime("Hoy","https://example.org/c2","","Serie"),java.time.LocalDate.now().getDayOfWeek().getValue(),"11:00",660));
        new Store(RuntimeEnvironment.getApplication()).clearContinueWatching();
    }
    @After public void stop(){if(controller!=null)controller.pause().stop().destroy();}
    private void launch(){controller=Robolectric.buildActivity(FeedActivity.class).setup();activity=controller.get();}
    private Object field(String name){try{java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(activity);}catch(Exception e){throw new RuntimeException(e);}}
    private void layout(){View decor=activity.getWindow().getDecorView();decor.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));decor.layout(0,0,1920,1080);}
    private void settle(){controller.visible().windowFocusChanged(true);for(int n=0;n<5;n++){Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(120));layout();}}
    private void waitFor(BooleanSupplier condition)throws Exception{for(int n=0;n<100&&!condition.getAsBoolean();n++){Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(80));layout();Thread.sleep(20);}settle();}
    private View findTagged(View view,String tag){if(tag.equals(String.valueOf(view.getTag())))return view;if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int n=0;n<group.getChildCount();n++){View found=findTagged(group.getChildAt(n),tag);if(found!=null)return found;}}return null;}
    private View focus(){return ((View)field("root")).findFocus();}
    private View nav(String label){return ((LinearLayout)field("header")).findViewWithTag(label);}
    private void right(View view){view.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));}
    private void open(String label){nav(label).performClick();settle();}

    @Test public void rightFromHomeFocusesContinueWatchingBeforeRecent()throws Exception{
        Store store=new Store(RuntimeEnvironment.getApplication());Anime seen=new Anime("Visto","https://example.org/seen","","Serie");
        store.rememberAnime(seen);store.lastEpisode(seen.url(),"https://example.org/seen/2");store.progress("https://example.org/seen/2",60000,180000);
        launch();settle();
        waitFor(()->findTagged((View)field("catalogView"),"https://example.org/r1")!=null);
        right(nav("Inicio"));settle();
        View focused=focus();assertNotNull(focused);assertEquals("continue:"+seen.url(),String.valueOf(focused.getTag()));
    }
    @Test public void rightFromHomeWithoutHistoryFocusesFirstRecentCard()throws Exception{
        launch();settle();
        waitFor(()->findTagged((View)field("catalogView"),"https://example.org/r1")!=null);
        right(nav("Inicio"));settle();
        View focused=focus();assertNotNull(focused);assertEquals("https://example.org/r1",String.valueOf(focused.getTag()));
        View picker=findTagged((View)field("sectionBanner"),"source-picker");assertNotNull(picker);assertNotSame(picker,focused);
    }
    @Test public void rightFromSettingsFocusesSelectedCategoryTab()throws Exception{
        launch();settle();open("Ajustes");nav("Ajustes").requestFocus();right(nav("Ajustes"));settle();
        View focused=focus();assertNotNull(focused);assertTrue(focused.isSelected());assertEquals("settings-category:Reproducción",String.valueOf(focused.getTag()));
    }
    @Test public void rightFromCalendarFocusesSelectedDayTab()throws Exception{
        launch();settle();open("Calendario");
        int day=(Integer)field("calendarDay");
        waitFor(()->findTagged((View)field("catalogView"),String.valueOf(day))!=null);
        nav("Calendario").requestFocus();right(nav("Calendario"));settle();
        View focused=focus();assertNotNull(focused);assertEquals(day,focused.getTag());
    }
    @Test public void changingFavoriteCategoryKeepsFocusOnNewSelectedTab()throws Exception{
        Store store=new Store(RuntimeEnvironment.getApplication());store.addCategory("Anime");store.favorite(new Anime("Fav","https://example.org/fav","","Serie"),"Anime",true);
        launch();settle();open("Favoritos");
        TvRowsView rows=(TvRowsView)field("catalogView");View animeTab=null;
        for(View item:rows.model.items)if(item instanceof TvRowsView.Rail)for(View tab:((TvRowsView.Rail)item).model.items)if("Anime".equals(String.valueOf(tab.getContentDescription())))animeTab=tab;
        assertNotNull(animeTab);animeTab.performClick();
        waitFor(()->focus()!=null&&focus().isSelected()&&"Anime".equals(String.valueOf(focus().getContentDescription())));
        View focused=focus();assertNotNull(focused);assertTrue(focused.isSelected());assertEquals("Anime",String.valueOf(focused.getContentDescription()));
    }
    @Test public void rightDuringHomeLoadingWaitsForFeedAndSkipsSourcePicker()throws Exception{
        FeedActivity.gate=new CountDownLatch(1);launch();settle();
        View inicio=nav("Inicio");inicio.requestFocus();right(inicio);settle();
        assertSame("Focus stays on menu while there is nothing to select",inicio,focus());
        FeedActivity.gate.countDown();
        waitFor(()->{View focused=focus();return focused!=null&&"https://example.org/r1".equals(String.valueOf(focused.getTag()));});
        View focused=focus();assertNotNull(focused);assertEquals("https://example.org/r1",String.valueOf(focused.getTag()));
    }
}
