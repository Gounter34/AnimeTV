package pe.animetv;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.reflect.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static pe.animetv.Models.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk=28,qualifiers="w960dp-h540dp-land-xhdpi")
public class BackupAndAutoNextTest {
    private void settle(){for(int n=0;n<5;n++){Shadows.shadowOf(Looper.getMainLooper()).idle();}}
    private Object call(MainActivity a,String name,Class<?>[] types,Object...args)throws Exception{Method m=MainActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(a,args);}
    private Object field(MainActivity a,String name)throws Exception{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);}
    @Test public void backupRoundTripRestoresFavoritesAndProgressWithoutTouchingPlaybackSettings()throws Exception{
        Context context=RuntimeEnvironment.getApplication();android.content.SharedPreferences prefs=context.getSharedPreferences(Store.NORMAL_PREFS,Context.MODE_PRIVATE);prefs.edit().clear().apply();
        try{
            Store original=new Store(context);original.source("tioanime");original.speed(1.5f);original.autoNext(15);original.language("DUB");original.serverDefault("animeav1","Voe");
            original.addCategory("Favoritos");Anime anime=new Anime("Serie Uno","https://example.org/uno","https://example.org/uno.jpg","Serie","En emisión");original.favorite(anime,"Favoritos",true);original.rememberAnime(anime);original.lastEpisode(anime.url(),"https://example.org/uno/2");original.lastEpisodeName(anime.url(),"Episodio 2");original.progress("https://example.org/uno/1",80000,180000);original.progress("https://example.org/uno/2",50000,180000);original.watched("https://example.org/uno/0",true);
            String backup=original.exportBackup();
            Store.BackupSummary inspected=Store.inspectBackup(backup);assertEquals(1,inspected.favorites());assertEquals(1,inspected.history());assertEquals(3,inspected.episodes());
            prefs.edit().clear().apply();Store imported=new Store(context);imported.source("jkanime");imported.speed(1.25f);imported.autoNext(5);imported.language("SUB");imported.serverDefault("animeav1","Mega");
            Store.BackupSummary summary=imported.importBackup(backup);assertEquals(1,summary.favorites());assertEquals(1,summary.history());
            assertTrue(imported.isFavorite(anime.url()));assertEquals("Favoritos",imported.favorites().optJSONObject(0).optString("category"));assertTrue(imported.categories().contains("Favoritos"));assertEquals("Episodio 2",imported.lastEpisodeName(anime.url()));assertEquals("https://example.org/uno/2",imported.lastEpisode(anime.url()));assertEquals(80000,imported.position("https://example.org/uno/1"));assertEquals(180000,imported.duration("https://example.org/uno/1"));assertTrue(imported.watched("https://example.org/uno/0"));assertEquals(1,imported.history().length());
            assertEquals("jkanime",imported.source());assertEquals(1.25f,imported.speed(),0f);assertEquals(5,imported.autoNext());assertEquals("SUB",imported.language());assertEquals("Mega",imported.serverDefault("animeav1"));
        }finally{prefs.edit().clear().apply();}
    }
    @Test public void combinedBackupKeepsNormalAndAdultModesSeparate()throws Exception{
        Context context=RuntimeEnvironment.getApplication();android.content.SharedPreferences normalPrefs=context.getSharedPreferences(Store.NORMAL_PREFS,Context.MODE_PRIVATE),adultPrefs=context.getSharedPreferences(Store.ADULT_PREFS,Context.MODE_PRIVATE);normalPrefs.edit().clear().apply();adultPrefs.edit().clear().apply();
        try{
            Store normal=new Store(context,false,Sources.defaultId(false)),adult=new Store(context,true,Sources.defaultId(true));
            Anime normalAnime=new Anime("Normal","https://example.org/normal",""),adultAnime=new Anime("Adulto","https://example.org/adult","");
            normal.favorite(normalAnime,"Por defecto",true);normal.progress("https://example.org/normal/1",1000,10000);
            adult.favorite(adultAnime,"Por defecto",true);adult.progress("https://example.org/adult/1",2000,10000);
            String both=Store.backupForModes(context,true,true);List<String> modes=Store.backupModes(both);assertTrue(modes.contains("normal"));assertTrue(modes.contains("adult"));
            normalPrefs.edit().clear().apply();adultPrefs.edit().clear().apply();
            new Store(context,false,Sources.defaultId(false)).importBackup(both);
            Store normalAfter=new Store(context,false,Sources.defaultId(false));assertEquals(1,normalAfter.favorites().length());assertTrue(normalAfter.isFavorite(normalAnime.url()));assertFalse(normalAfter.isFavorite(adultAnime.url()));assertEquals(1000,normalAfter.position("https://example.org/normal/1"));
            assertEquals(0,new Store(context,true,Sources.defaultId(true)).favorites().length());
            Store adultAfter=new Store(context,true,Sources.defaultId(true));adultAfter.importBackup(both);assertEquals(1,adultAfter.favorites().length());assertTrue(adultAfter.isFavorite(adultAnime.url()));assertEquals(2000,adultAfter.position("https://example.org/adult/1"));
            String onlyNormal=Store.backupForModes(context,true,false);assertEquals(List.of("normal"),Store.backupModes(onlyNormal));
            try{new Store(context,true,Sources.defaultId(true)).importBackup(onlyNormal);fail();}catch(org.json.JSONException expected){}
        }finally{normalPrefs.edit().clear().apply();adultPrefs.edit().clear().apply();}
    }
    @Test public void invalidBackupIsRejectedBeforeReplacingData(){
        Context context=RuntimeEnvironment.getApplication();android.content.SharedPreferences prefs=context.getSharedPreferences(Store.NORMAL_PREFS,Context.MODE_PRIVATE);prefs.edit().clear().apply();
        try{
            Store store=new Store(context);store.favorite(new Anime("Uno","https://example.org/uno",""),"Por defecto",true);
            try{Store.inspectBackup("{\"app\":\"Otro\",\"format\":1,\"data\":{}}");fail();}catch(org.json.JSONException expected){}
            try{store.importBackup("no es json");fail();}catch(org.json.JSONException expected){}
            assertEquals(1,store.favorites().length());
        }finally{prefs.edit().clear().apply();}
    }
    @Test public void settingsExposeAutoNextChoicesAndBackupIntents()throws Exception{
        ActivityController<TvScreenTest.FakeActivity> controller=Robolectric.buildActivity(TvScreenTest.FakeActivity.class).setup().visible().windowFocusChanged(true);MainActivity activity=controller.get();
        try{
            call(activity,"settings",new Class<?>[]{});settle();TvRowsView rows=(TvRowsView)field(activity,"catalogView");LinearLayout dashboard=(LinearLayout)rows.model.items.get(1);TvRowsView options=(TvRowsView)dashboard.getChildAt(1);
            call(activity,"renderSettingsCategory",new Class<?>[]{String.class,LinearLayout.class},"Reproducción",options.model);settle();
            View auto=options.model.items.stream().filter(v->"auto-next-setting".equals(v.getTag())).findFirst().orElseThrow();assertTrue(auto.isFocusable());assertTrue(((TextView)((LinearLayout)auto).getChildAt(1)).getText().toString().contains("10 seg"));
            auto.performClick();AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);dialog.getListView().performItemClick(null,1,1);assertEquals(5,new Store(activity).autoNext());assertTrue(((TextView)((LinearLayout)auto).getChildAt(1)).getText().toString().contains("5 seg"));new Store(activity).autoNext(10);
            call(activity,"renderSettingsCategory",new Class<?>[]{String.class,LinearLayout.class},"Avanzado",options.model);settle();
            View export=options.model.items.stream().filter(v->"backup-export-setting".equals(v.getTag())).findFirst().orElseThrow();export.performClick();AlertDialog modeDialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertNotNull(modeDialog);assertEquals(3,modeDialog.getListView().getAdapter().getCount());modeDialog.getListView().performItemClick(null,2,2);Intent exportIntent=Shadows.shadowOf(activity).getNextStartedActivity();assertNotNull(exportIntent);assertEquals(Intent.ACTION_CREATE_DOCUMENT,exportIntent.getAction());
            View restore=options.model.items.stream().filter(v->"backup-import-setting".equals(v.getTag())).findFirst().orElseThrow();restore.performClick();Intent importIntent=Shadows.shadowOf(activity).getNextStartedActivity();assertNotNull(importIntent);assertEquals(Intent.ACTION_OPEN_DOCUMENT,importIntent.getAction());
        }finally{new Store(activity).autoNext(10);controller.pause().stop().destroy();}
    }
}
