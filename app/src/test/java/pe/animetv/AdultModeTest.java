package pe.animetv;

import android.app.AlertDialog;
import android.content.DialogInterface;import android.content.Intent;import android.os.Looper;import android.view.*;import android.widget.*;
import java.lang.reflect.*;import java.util.*;
import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.android.controller.ActivityController;import org.robolectric.annotation.Config;import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;import static pe.animetv.Models.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28,qualifiers="w960dp-h540dp-land-xhdpi")
public class AdultModeTest {
    private ActivityController<TvScreenTest.FakeActivity> controller;private MainActivity activity;private Store normal;
    @Before public void start(){controller=Robolectric.buildActivity(TvScreenTest.FakeActivity.class).setup().visible().windowFocusChanged(true);activity=controller.get();normal=new Store(activity);settle();}
    @After public void stop(){controller.pause().stop().destroy();}
    private void settle(){for(int n=0;n<8;n++){Shadows.shadowOf(Looper.getMainLooper()).idle();}}
    private Object field(Object target,String name)throws Exception{for(Class<?> c=target.getClass();c!=null;c=c.getSuperclass())try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f.get(target);}catch(NoSuchFieldException ignored){}throw new NoSuchFieldException(name);}
    private Object call(String name,Class<?>[] types,Object...args)throws Exception{Method m=MainActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(activity,args);}
    private View logo()throws Exception{return ((View)field(activity,"root")).findViewWithTag("brand-logo");}
    private void taps(int count)throws Exception{View brand=logo();assertNotNull(brand);for(int n=0;n<count;n++)brand.performClick();settle();}
    private AlertDialog dialog(){AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();assertNotNull("Confirmation dialog expected",d);assertTrue(d.isShowing());return d;}
    private void choose(int button){dialog().getButton(button).performClick();Shadows.shadowOf(Looper.getMainLooper()).idle();settle();}
    private List<String> sections()throws Exception{LinearLayout header=(LinearLayout)field(activity,"header");List<String> tags=new ArrayList<>();for(int n=1;n<header.getChildCount();n++)tags.add(String.valueOf(header.getChildAt(n).getTag()));return tags;}
    private View findView(View root,Object tag){if(tag.equals(root.getTag()))return root;if(root instanceof TvRowsView){for(View item:((TvRowsView)root).model.items){View found=findView(item,tag);if(found!=null)return found;}}else if(root instanceof TvRowsView.Rail){for(View item:((TvRowsView.Rail)root).model.items){View found=findView(item,tag);if(found!=null)return found;}}else if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int n=0;n<group.getChildCount();n++){View found=findView(group.getChildAt(n),tag);if(found!=null)return found;}}return null;}

    @Test public void gateNeedsFiveTapsAndCancelDoesNotEnterAdultMode()throws Exception{
        View brand=logo();assertNotNull(brand);assertTrue(brand.isClickable());LinearLayout header=(LinearLayout)field(activity,"header");View inicio=header.findViewWithTag("Inicio");assertTrue(inicio.requestFocus());activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_UP));assertTrue("Logo must be reachable with Up from Inicio",brand.hasFocus());
        taps(4);assertFalse((Boolean)field(activity,"adultMode"));
        taps(1);assertEquals("Confirmation must appear only on the fifth tap",true,dialog().isShowing());
        choose(DialogInterface.BUTTON_NEGATIVE);assertFalse((Boolean)field(activity,"adultMode"));
        assertEquals(List.of("Inicio","Cat\u00e1logo","Calendario","Favoritos","Ajustes"),sections());
    }
    @Test public void enteringAdultModeIsolatesDataAndHidesCalendar()throws Exception{
        Anime normalFavorite=new Anime("Normal","https://example.org/normal-fav",""),normalHistory=new Anime("Historial","https://example.org/normal-hist","");
        normal.favorite(normalFavorite,"Por defecto",true);normal.rememberAnime(normalHistory);normal.lastEpisode(normalHistory.url(),"https://example.org/normal-ep");normal.progress("https://example.org/normal-ep",5000,60000);
        taps(5);choose(DialogInterface.BUTTON_POSITIVE);
        assertTrue((Boolean)field(activity,"adultMode"));assertEquals("Inicio",field(activity,"section"));
        assertEquals(List.of("Inicio","Cat\u00e1logo","Favoritos","Ajustes"),sections());
        Store adult=(Store)field(activity,"store");assertTrue(adult.adult);assertFalse(adult.isFavorite(normalFavorite.url()));assertEquals(0,adult.history().length());assertEquals(0,adult.position("https://example.org/normal-ep"));
        assertTrue(normal.isFavorite(normalFavorite.url()));assertEquals(1,normal.history().length());assertEquals(5000,normal.position("https://example.org/normal-ep"));
        Anime adultFavorite=new Anime("Adulto","https://example.org/adult-fav",""),adultHistory=new Anime("Adulto hist","https://example.org/adult-hist","");
        adult.favorite(adultFavorite,"Por defecto",true);adult.rememberAnime(adultHistory);adult.lastEpisode(adultHistory.url(),"https://example.org/adult-ep");adult.progress("https://example.org/adult-ep",8000,60000);
        call("showFavorites",new Class<?>[]{});settle();View root=(View)field(activity,"root");assertNotNull(findView(root,adultFavorite.url()));assertNull(findView(root,normalFavorite.url()));
        tapExit();
        assertFalse((Boolean)field(activity,"adultMode"));assertEquals("Inicio",field(activity,"section"));assertEquals(List.of("Inicio","Cat\u00e1logo","Calendario","Favoritos","Ajustes"),sections());
        Store back=(Store)field(activity,"store");assertFalse(back.adult);assertTrue(back.isFavorite(normalFavorite.url()));assertFalse(back.isFavorite(adultFavorite.url()));assertEquals(5000,back.position("https://example.org/normal-ep"));assertEquals(0,back.position("https://example.org/adult-ep"));
        Store adultAgain=new Store(activity,true,Sources.defaultId(true));assertTrue(adultAgain.isFavorite(adultFavorite.url()));assertEquals(8000,adultAgain.position("https://example.org/adult-ep"));assertEquals(1,adultAgain.history().length());
        call("showFavorites",new Class<?>[]{});settle();root=(View)field(activity,"root");assertNotNull(findView(root,normalFavorite.url()));assertNull(findView(root,adultFavorite.url()));
    }
    private void tapExit()throws Exception{taps(5);choose(DialogInterface.BUTTON_POSITIVE);}
    private int countText(View root,String text){int total=root instanceof TextView&&text.contentEquals(((TextView)root).getText())?1:0;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int n=0;n<group.getChildCount();n++)total+=countText(group.getChildAt(n),text);}return total;}
    @Test public void adultSourcePickerUsesAccurateLanguageLabels()throws Exception{
        taps(5);choose(DialogInterface.BUTTON_POSITIVE);settle();
        call("sourcesInfo",new Class<?>[]{});settle();View decor=org.robolectric.shadows.ShadowDialog.getLatestDialog().getWindow().getDecorView();
        assertEquals(3,countText(decor,"Subtitulado"));assertEquals(1,countText(decor,"Voces en japonés"));assertEquals(0,countText(decor,"Subtitulado y doblado"));
        org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss();
    }
    @Test public void adultModeShowsSkeletonAndSettingsExit()throws Exception{
        taps(5);choose(DialogInterface.BUTTON_POSITIVE);assertTrue((Boolean)field(activity,"adultMode"));
        View root=(View)field(activity,"root");assertEquals("hentaila",((Store)field(activity,"store")).source());
        call("settings",new Class<?>[]{});settle();
        TvRowsView rows=(TvRowsView)field(activity,"catalogView");LinearLayout dashboard=(LinearLayout)rows.model.items.get(1);TvRowsView options=(TvRowsView)dashboard.getChildAt(1);
        call("renderSettingsCategory",new Class<?>[]{String.class,LinearLayout.class},"Avanzado",options.model);settle();
        View exit=null;for(View item:options.model.items)if("exit-adult-mode".equals(item.getTag()))exit=item;assertNotNull(exit);
        exit.performClick();settle();assertEquals(true,dialog().isShowing());choose(DialogInterface.BUTTON_NEGATIVE);assertTrue((Boolean)field(activity,"adultMode"));
    }
    private TextView findText(View root,String text){if(root instanceof TextView&&text.contentEquals(((TextView)root).getText()))return (TextView)root;if(root instanceof ViewGroup){ViewGroup group=(ViewGroup)root;for(int n=0;n<group.getChildCount();n++){TextView found=findText(group.getChildAt(n),text);if(found!=null)return found;}}return null;}
    @Test public void sourcesAndPlayerRespectAdultProfile()throws Exception{
        assertEquals(List.of("hentaila","hentaijk","hentaitk","123av"),Sources.ids(true));assertFalse(Sources.ids(false).contains("hentaila"));assertTrue(Sources.ids(false).contains("animeav1"));assertEquals("HentaiLA",Sources.create("hentaila",true).name());assertEquals("Modo +18",Sources.create("animeav1",true).name());assertTrue(Sources.realUrl("https://hentaila.com/media/x",true));assertFalse(Sources.realUrl("https://animeav1.com/media/x",true));assertTrue(Sources.realUrl("https://animeav1.com/media/x",false));
        Intent intent=new Intent().putStringArrayListExtra("episodes",new ArrayList<>(List.of("https://example.org/adult-ep"))).putStringArrayListExtra("names",new ArrayList<>(List.of("1"))).putExtra("index",0).putExtra("title","Prueba +18").putExtra("adult",true).putExtra("animeUrl","https://example.org/adult-anime").putExtra("source","adult");
        ActivityController<PlayerControlTest.FakePlayer> pc=Robolectric.buildActivity(PlayerControlTest.FakePlayer.class,intent).setup();
        try{Store current=(Store)field(pc.get(),"store");assertTrue(current.adult);current.progress("https://example.org/adult-player-ep",1000,10000);assertEquals(1000,current.position("https://example.org/adult-player-ep"));assertEquals(0,new Store(pc.get()).position("https://example.org/adult-player-ep"));}
        finally{pc.pause().stop().destroy();}
    }
}
