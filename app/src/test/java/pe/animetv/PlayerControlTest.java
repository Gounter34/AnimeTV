package pe.animetv;
import android.content.Intent;import android.view.*;import android.widget.*;import androidx.media3.common.*;import androidx.media3.exoplayer.ExoPlayer;import java.lang.reflect.*;import java.util.*;import org.junit.*;import org.junit.runner.RunWith;import org.robolectric.*;import org.robolectric.annotation.Config;import org.robolectric.android.controller.ActivityController;import static org.junit.Assert.*;import static pe.animetv.Models.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk=28,qualifiers="w960dp-h540dp-land-xhdpi")
public class PlayerControlTest {
 public static class FakePlayer extends PlayerActivity {protected Source createSource(){return new TvScreenTest.FakeActivity().createSource();}}
 private FakePlayer activity;private ActivityController<FakePlayer> controller;private long position=10000;private boolean playing=false;
 @Test public void speedPickerPersistsSelectionWithoutSeeking()throws Exception{Method method=PlayerActivity.class.getDeclaredMethod("chooseSpeed");method.setAccessible(true);method.invoke(activity);android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertEquals(8,dialog.getListView().getAdapter().getCount());dialog.getListView().performItemClick(null,5,5);assertEquals(1.5f,new Store(activity).speed(),0);assertEquals(10000,position);new Store(activity).speed(1f);}
 private void set(String name,Object value)throws Exception{Field f=PlayerActivity.class.getDeclaredField(name);f.setAccessible(true);f.set(activity,value);}
 private Object get(String name)throws Exception{Field f=PlayerActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(activity);}
 @Test public void timelineHasCurrentTimeLeftAndTotalAtRight()throws Exception{position=750000;((Runnable)get("ticker")).run();TextView current=(TextView)get("clock"),total=(TextView)get("totalClock");assertEquals("12:30",current.getText());assertEquals("25:00",total.getText());Method show=PlayerActivity.class.getDeclaredMethod("showControls",boolean.class);show.setAccessible(true);show.invoke(activity,true);View root=(View)get("root");root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));root.layout(0,0,1920,1080);LinearLayout times=(LinearLayout)current.getParent();assertTrue(times.getWidth()>1500);assertEquals(0,current.getLeft());assertEquals(times.getWidth(),total.getRight());assertEquals(total.getTop(),current.getTop());}
 @Test public void multipleLanguagesShowAudioChoiceThenOnlyChosenServers()throws Exception{set("servers",List.of(new Server("Voe","sub","SUB"),new Server("Voe","lat","LAT"),new Server("Byse","cast","CAST")));Method choose=PlayerActivity.class.getDeclaredMethod("chooseServer");choose.setAccessible(true);choose.invoke(activity);android.app.Dialog language=org.robolectric.shadows.ShadowDialog.getLatestDialog();View latino=language.getWindow().getDecorView().findViewWithTag("episode-language:LAT");assertNotNull(latino);assertNotNull(language.getWindow().getDecorView().findViewWithTag("episode-language:CAST"));assertNull(language.getWindow().getDecorView().findViewWithTag("episode-server:Voe"));latino.performClick();android.app.Dialog servers=org.robolectric.shadows.ShadowDialog.getLatestDialog();assertFalse(language.isShowing());assertNotNull(servers.getWindow().getDecorView().findViewWithTag("episode-server:Voe"));assertNull(servers.getWindow().getDecorView().findViewWithTag("episode-server:Byse"));assertEquals("LAT",get("episodeLanguage"));servers.dismiss();new Store(activity).language("SUB");}
 @Test public void singleLanguageGoesStraightToServers()throws Exception{set("servers",List.of(new Server("YourUpload","sub","SUB")));Method choose=PlayerActivity.class.getDeclaredMethod("chooseServer");choose.setAccessible(true);choose.invoke(activity);android.app.Dialog servers=org.robolectric.shadows.ShadowDialog.getLatestDialog();assertNotNull(servers.getWindow().getDecorView().findViewWithTag("episode-server:YourUpload"));assertNull(servers.getWindow().getDecorView().findViewWithTag("episode-language:SUB"));servers.dismiss();}
 @Before public void start()throws Exception{Intent intent=new Intent().putStringArrayListExtra("episodes",new ArrayList<>(List.of("https://example.org/1","https://example.org/2","https://example.org/3"))).putStringArrayListExtra("names",new ArrayList<>(List.of("1","2","3"))).putExtra("index",1).putExtra("title","Prueba");controller=Robolectric.buildActivity(FakePlayer.class,intent).setup();activity=controller.get();
  Timeline timeline=new Timeline(){public int getWindowCount(){return 1;}public int getPeriodCount(){return 1;}public Window getWindow(int i,Window w,long p){return w;}public Period getPeriod(int i,Period p,boolean ids){return p;}public int getIndexOfPeriod(Object uid){return 0;}public Object getUidOfPeriod(int i){return "test";}};
  ExoPlayer fake=(ExoPlayer)Proxy.newProxyInstance(ExoPlayer.class.getClassLoader(),new Class<?>[]{ExoPlayer.class},(proxy,method,args)->{switch(method.getName()){case "getCurrentTimeline":return timeline;case "isCommandAvailable":return true;case "getCurrentPosition":return position;case "getDuration":return 1500000L;case "getPlaybackState":return Player.STATE_READY;case "getPlayWhenReady":return playing;case "getCurrentTracks":return Tracks.EMPTY;case "seekTo":if(args.length==1)position=(long)args[0];return null;case "play":playing=true;return null;case "pause":playing=false;return null;default:if(method.getReturnType()==boolean.class)return false;if(method.getReturnType()==int.class)return 0;if(method.getReturnType()==long.class)return 0L;return null;}});set("player",fake);set("firstFrame",false);set("controlsVisible",false);
 }
 @Test public void hiddenTimelineKeepsCurrentTime()throws Exception{position=750000;((Runnable)get("ticker")).run();assertEquals(500,((SeekBar)get("seek")).getProgress());assertTrue(((TextView)get("clock")).getText().toString().startsWith("12:30"));assertEquals(false,get("controlsVisible"));}
 @Test public void headingChangesEpisodeAndToolsHaveAGap()throws Exception{assertEquals("Prueba",((TextView)get("episodeHeading")).getText());assertEquals("Capítulo 2",((TextView)get("episodeNumber")).getText());Method change=PlayerActivity.class.getDeclaredMethod("changeEpisode",int.class);change.setAccessible(true);change.invoke(activity,2);assertEquals("Prueba",((TextView)get("episodeHeading")).getText());assertEquals("Capítulo 3",((TextView)get("episodeNumber")).getText());View episodesButton=((LinearLayout)get("actions")).findViewWithTag("Episodios");assertEquals(TvUi.dp(activity,10),((LinearLayout.LayoutParams)episodesButton.getLayoutParams()).leftMargin);}
 @Test public void failedStartupDoesNotEraseResumePosition()throws Exception{Store store=(Store)get("store");store.position("https://example.org/2",300000);position=0;Method m=PlayerActivity.class.getDeclaredMethod("rememberPosition");m.setAccessible(true);m.invoke(activity);assertEquals(300000,store.position("https://example.org/2"));}
 @Test public void watchedAt95PercentPersistsDuringReplay()throws Exception{Store store=(Store)get("store");store.progress("watched",950,1000);assertTrue(store.watched("watched"));assertEquals(950,store.progress("watched"));store.progress("watched",10,1000);assertTrue(store.watched("watched"));}
 @Test public void backgroundKeepsPausedServerAndPosition()throws Exception{set("firstFrame",true);Server server=new Server("Byse","https://example.org/embed","SUB");set("activeServer",server);position=300000;controller.pause();assertEquals(server,get("returningServer"));assertEquals(true,get("returningPaused"));assertEquals(300000,((Store)get("store")).position("https://example.org/2"));}
 @Test public void songButtonUsesConfiguredSeconds()throws Exception{Store store=(Store)get("store");store.seconds("opening",85);Method rebuild=PlayerActivity.class.getDeclaredMethod("rebuildActions");rebuild.setAccessible(true);rebuild.invoke(activity);View song=((LinearLayout)get("actions")).findViewWithTag("song");assertNotNull(song);song.performClick();assertEquals(95000,position);}
 @Test public void playButtonIsCenteredAcrossScreen()throws Exception{Method rebuild=PlayerActivity.class.getDeclaredMethod("rebuildActions");rebuild.setAccessible(true);rebuild.invoke(activity);Method show=PlayerActivity.class.getDeclaredMethod("showControls",boolean.class);show.setAccessible(true);show.invoke(activity,true);FrameLayout root=(FrameLayout)get("root");root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));root.layout(0,0,1920,1080);View play=(View)get("playButton");int[] at=new int[2],origin=new int[2];play.getLocationOnScreen(at);root.getLocationOnScreen(origin);assertEquals(960,at[0]-origin[0]+play.getWidth()/2,2);}
 @Test public void timelineRemoteUses30SecondsAndConfiguredStep()throws Exception{Method show=PlayerActivity.class.getDeclaredMethod("showControls",boolean.class);show.setAccessible(true);show.invoke(activity,true);View root=(View)get("root");root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));root.layout(0,0,1920,1080);((SeekBar)get("seek")).requestFocus();assertTrue(((SeekBar)get("seek")).hasFocus());activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));assertEquals(40000,position);((Store)get("store")).seconds("timeline",20);activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_LEFT));assertEquals(20000,position);}
 @Test public void automaticModeFallsBackThroughEveryRemainingServerInOrder()throws Exception{
  List<String> tried=Collections.synchronizedList(new ArrayList<>());
  Source fake=(Source)Proxy.newProxyInstance(Source.class.getClassLoader(),new Class<?>[]{Source.class},(proxy,method,args)->{switch(method.getName()){case "id":return "animeav1";case "resolve":tried.add(((Server)args[0]).name());throw new java.io.IOException("fallo");default:return null;}});
  set("source",fake);set("episodeLanguage","SUB");set("servers",List.of(new Server("Byse","b","SUB"),new Server("MP4Upload","m","SUB"),new Server("Voe","v","SUB"),new Server("HLS","h","SUB")));
  ((Store)get("store")).serverDefault("animeav1","auto");Method next=PlayerActivity.class.getDeclaredMethod("nextCandidate");next.setAccessible(true);next.invoke(activity);
  for(int n=0;n<150&&tried.size()<4;n++){Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();Thread.sleep(10);}
  assertEquals(List.of("Voe","HLS","MP4Upload","Byse"),tried);
 }
 @Test public void startupTimeoutSwitchesEarlyWhenAlternativesRemainButWaitsForLastServer()throws Exception{
  Server mega=new Server("Mega","m","SUB"),voe=new Server("Voe","v","SUB");set("activeServer",mega);set("servers",List.of(mega,voe));set("episodeLanguage","SUB");
  @SuppressWarnings("unchecked") List<Server> attempted=(List<Server>)get("attempted");attempted.clear();attempted.add(mega);
  Method timeout=PlayerActivity.class.getDeclaredMethod("startupTimeout");timeout.setAccessible(true);assertEquals(9000L,timeout.invoke(activity));
  attempted.add(voe);assertEquals(20000L,timeout.invoke(activity));
 }
 @Test public void serverQualityLabelsOnlyDescribePickerOptions(){assertEquals("Voe - 720p",PlayerActivity.serverCaption(new Server("Voe","test","SUB")));assertEquals("Byse - 1080p",PlayerActivity.serverCaption(new Server("Byse","test","SUB")));assertEquals("MP4Upload - 1080p",PlayerActivity.serverCaption(new Server("MP4Upload","test","SUB")));assertEquals("HLS - 1080p",PlayerActivity.serverCaption(new Server("HLS","test","SUB")));}
 @Test public void allSourcesDefaultToAutomaticServerSelection(){Store store=new Store(activity);for(String id:List.of("animeav1","tioanime","latanime","animelatinohd","jkanime","hentaila","hentaijk","hentaitk","123av"))assertEquals(id,"auto",store.serverDefault(id));}
 @Test public void groupedAudioServerPickerDisplaysLatinoAndCastellanoSeparately()throws Exception{set("servers",List.of(new Server("Voe","test/lat","LAT"),new Server("Voe","test/cast","CAST")));Method method=PlayerActivity.class.getDeclaredMethod("chooseServer");method.setAccessible(true);method.invoke(activity);android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();List<String> labels=new ArrayList<>();for(View view:descendants((ViewGroup)dialog.getWindow().getDecorView()))if(view instanceof TextView)labels.add(((TextView)view).getText().toString());assertTrue(labels.contains("Latino"));assertTrue(labels.contains("Castellano"));dialog.dismiss();}
 @Test public void serverPickerLeavesCloseButtonOutsideScrollableOptions()throws Exception{set("servers",List.of(new Server("Voe","test/voe","SUB"),new Server("Byse","test/byse","SUB"),new Server("MP4Upload","test/mp4","SUB")));Method method=PlayerActivity.class.getDeclaredMethod("chooseServer");method.setAccessible(true);method.invoke(activity);android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();LinearLayout box=(LinearLayout)((ViewGroup)dialog.getWindow().getDecorView().findViewById(android.R.id.content)).getChildAt(0);ScrollView scroll=(ScrollView)box.getChildAt(2);assertEquals(1f,((LinearLayout.LayoutParams)scroll.getLayoutParams()).weight,0);box.measure(View.MeasureSpec.makeMeasureSpec(920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(700,View.MeasureSpec.EXACTLY));box.layout(0,0,920,700);assertTrue(box.getChildAt(3).getBottom()<=700);dialog.dismiss();}
 @Test public void playbackOptionsUseRightDrawer()throws Exception{Method method=PlayerActivity.class.getDeclaredMethod("playerOptions");method.setAccessible(true);method.invoke(activity);android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();assertEquals(Gravity.END,dialog.getWindow().getAttributes().gravity);assertEquals(TvUi.dp(activity,360),dialog.getWindow().getAttributes().width);dialog.dismiss();}
 @Test public void serverPickerDisplaysBoth1080Labels()throws Exception{
  set("servers",List.of(new Server("HLS","test/hls","SUB"),new Server("MP4Upload","test/mp4","SUB")));
  Method method=PlayerActivity.class.getDeclaredMethod("chooseServer");method.setAccessible(true);method.invoke(activity);
  android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  List<String> labels=new ArrayList<>();
  for(View view:descendants((ViewGroup)dialog.getWindow().getDecorView()))if(view instanceof TextView)labels.add(((TextView)view).getText().toString());
  assertTrue(labels.contains("HLS - 1080p"));assertTrue(labels.contains("MP4Upload - 1080p"));dialog.dismiss();
 }
 @After public void stop(){controller.pause().stop().destroy();}
 @Test public void remoteSeeksWhilePausedWithoutFirstFrame(){activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));assertEquals(15000,position);activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_LEFT));assertEquals(10000,position);assertFalse(playing);}
 @Test public void centerTogglesWithoutOpeningControls()throws Exception{activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_CENTER));assertTrue(playing);assertEquals(false,get("controlsVisible"));}
 private List<View> descendants(ViewGroup group){List<View> out=new ArrayList<>();for(int n=0;n<group.getChildCount();n++){View child=group.getChildAt(n);out.add(child);if(child instanceof ViewGroup)out.addAll(descendants((ViewGroup)child));}return out;}
 @Test public void simplifiedControlsHaveThreeTransportIconsAndEpisodePicker()throws Exception{Method m=PlayerActivity.class.getDeclaredMethod("rebuildActions");m.setAccessible(true);m.invoke(activity);LinearLayout actions=(LinearLayout)get("actions");int icons=0;boolean found=false,episodes=false;for(View v:descendants(actions)){if(!(v instanceof LinearLayout))continue;LinearLayout control=(LinearLayout)v;String label=String.valueOf(control.getContentDescription());if(control.getChildAt(0) instanceof TvUi.Icon)icons++;if(label.startsWith("Adelantar")){control.performClick();found=true;}if(label.equals("Episodios"))episodes=true;assertFalse(label.contains("opening"));assertFalse(label.contains("ending"));}assertEquals(5,icons);assertTrue(episodes);assertTrue(found);assertEquals(15000,position);assertEquals(TvUi.dp(activity,60),((View)get("playButton")).getLayoutParams().height);}
 @Test public void remoteShowsAccumulatedSeekMessage()throws Exception{for(int n=0;n<3;n++)activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));assertEquals(25000,position);assertEquals("+15 s",((TextView)get("status")).getText());for(int n=0;n<3;n++)activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_LEFT));assertEquals(10000,position);assertEquals("-15 s",((TextView)get("status")).getText());}

 private void controlsReady()throws Exception{
  set("generation",((Integer)get("generation"))+1);controller.visible().windowFocusChanged(true);
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  View root=(View)get("root");root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));root.layout(0,0,1920,1080);
 }
 private void up(){activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_UP));activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_DPAD_UP));}
 @Test public void upShowsButtonsThenTimelineThenHidesWithoutPausing()throws Exception{
  controlsReady();playing=true;up();assertEquals(true,get("controlsVisible"));assertTrue(((View)get("playButton")).hasFocus());
  up();assertTrue(((View)get("seek")).hasFocus());up();assertEquals(false,get("controlsVisible"));assertTrue(playing);
 }
 @Test public void controlsDisappearAfterFiveSecondsWithoutChangingPlayback()throws Exception{
  controlsReady();playing=true;up();Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(4900));assertEquals(true,get("controlsVisible"));
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(150));assertEquals(false,get("controlsVisible"));assertTrue(playing);assertEquals(10000,position);
 }
 @Test public void eachKeyResetsControlsTimerAndHeldUpDoesNotSkipStages()throws Exception{
  controlsReady();up();activity.dispatchKeyEvent(new KeyEvent(0,0,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_UP,4));assertTrue(((View)get("playButton")).hasFocus());
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(4));up();assertTrue(((View)get("seek")).hasFocus());
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(4));assertEquals(true,get("controlsVisible"));
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_DOWN));assertTrue(((View)get("playButton")).hasFocus());
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(5));assertEquals(false,get("controlsVisible"));
 }
 @Test public void chapterLabelIsSeparateAtTopLeftAndHidesWithControls()throws Exception{
  controlsReady();up();TextView number=(TextView)get("episodeNumber");FrameLayout.LayoutParams layout=(FrameLayout.LayoutParams)number.getLayoutParams();
  assertEquals(Gravity.TOP|Gravity.START,layout.gravity);assertSame(get("root"),number.getParent());assertEquals(View.VISIBLE,number.getVisibility());
  activity.getIntent().putExtra("title","Un título extremadamente largo que no debe incluir el número del capítulo");Method update=PlayerActivity.class.getDeclaredMethod("updateEpisodeHeading");update.setAccessible(true);update.invoke(activity);
  assertEquals(activity.getIntent().getStringExtra("title"),((TextView)get("episodeHeading")).getText());assertEquals("Capítulo 2",number.getText());
  up();up();assertEquals(View.GONE,number.getVisibility());
 }

 @Test public void longAbsenceInvalidatesCachedServerBeforeResumingSavedMinute()throws Exception{
  java.util.concurrent.atomic.AtomicInteger invalidated=new java.util.concurrent.atomic.AtomicInteger();java.util.concurrent.atomic.AtomicReference<String> episode=new java.util.concurrent.atomic.AtomicReference<>();
  Source fake=(Source)Proxy.newProxyInstance(Source.class.getClassLoader(),new Class<?>[]{Source.class},(proxy,method,args)->{
   switch(method.getName()){case "invalidate":invalidated.incrementAndGet();episode.set((String)args[1]);return null;case "resolve":throw new java.io.IOException("test offline");case "id":return "fake";default:return null;}
  });
  set("source",fake);set("foreground",false);set("returningServer",new Server("Byse","https://example.org/embed","SUB"));set("activeStream",new Stream("https://example.org/expired.m3u8","https://example.org"));set("resolvedAt",-120000L);set("requestedPosition",1140000L);
  activity.onResume();assertEquals(1,invalidated.get());assertEquals("https://example.org/2",episode.get());assertEquals(1140000L,get("requestedPosition"));assertNull(get("activeStream"));
 }

 @Test public void backgroundCancelsPendingExtraction()throws Exception{java.util.concurrent.FutureTask<Void> pending=new java.util.concurrent.FutureTask<>(()->null);set("extractionTask",pending);controller.pause();assertTrue(pending.isCancelled());assertNull(get("extractionTask"));}

 @Test public void mediaRewindAndFastForwardUseConfiguredStep()throws Exception{
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_FAST_FORWARD));assertEquals(15000,position);
  ((Store)get("store")).seconds("forward",10);
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_REWIND));assertEquals(5000,position);
  ((Store)get("store")).seconds("forward",5);
 }
 @Test public void mediaNextAndPreviousChangeEpisodeAndStopAtEnds()throws Exception{
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_NEXT));assertEquals(2,get("index"));
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_NEXT));assertEquals(2,get("index"));assertEquals("No hay siguiente episodio.",((TextView)get("status")).getText().toString());
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PREVIOUS));assertEquals(1,get("index"));
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PREVIOUS));assertEquals(0,get("index"));
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PREVIOUS));assertEquals(0,get("index"));assertEquals("No hay episodio anterior.",((TextView)get("status")).getText().toString());
 }
 @Test public void mediaPlayAndPauseFollowPlaybackState(){
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PLAY));assertTrue(playing);
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PLAY));assertTrue(playing);
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PAUSE));assertFalse(playing);
  activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PAUSE));assertFalse(playing);
 }
 @Test public void advancingToEndAsksWhenAutoNextIsDisabled()throws Exception{
  new Store(activity).autoNext(0);position=1498000;activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));
  assertEquals(1500000,position);android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertTrue(dialog.isShowing());dialog.dismiss();new Store(activity).autoNext(10);
 }
 @Test public void autoNextCountsDownAndBackCancelsBeforeChangingEpisode()throws Exception{
  Store store=(Store)get("store");store.autoNext(10);position=1500000;activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));
  assertTrue(((TextView)get("status")).getText().toString().contains("Siguiente episodio en 10 s"));assertEquals(1,get("index"));
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(9));assertEquals(1,get("index"));assertTrue(((TextView)get("status")).getText().toString().contains("1 s"));
  activity.onBackPressed();assertTrue(((TextView)get("status")).getText().toString().contains("cancelado"));Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(3));assertEquals(1,get("index"));
 }
 @Test public void autoNextAdvancesAfterCountdown()throws Exception{
  Store store=(Store)get("store");store.autoNext(10);position=1500000;activity.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_DPAD_RIGHT));
  assertEquals(1,get("index"));Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(10));assertEquals(2,get("index"));store.autoNext(10);
 }
 @Test public void resizeModeIsAppliedPersistedAndRestoredByPlayer()throws Exception{
  Store store=(Store)get("store");androidx.media3.ui.PlayerView view=(androidx.media3.ui.PlayerView)get("surface");
  assertEquals(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT,view.getResizeMode());
  Method choose=PlayerActivity.class.getDeclaredMethod("chooseResize");choose.setAccessible(true);choose.invoke(activity);
  android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertEquals(3,dialog.getListView().getAdapter().getCount());
  dialog.getListView().performItemClick(null,1,1);
  int zoom=androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM;
  assertEquals(zoom,view.getResizeMode());assertEquals(zoom,store.resizeMode());assertEquals("Imagen: Recortar",((TextView)get("status")).getText().toString());
  store.resizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);
 }
 @Test public void imageOptionIsListedInPlaybackDrawer()throws Exception{
  Store store=(Store)get("store");store.resizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM);
  Method method=PlayerActivity.class.getDeclaredMethod("playerOptions");method.setAccessible(true);method.invoke(activity);
  android.app.Dialog dialog=org.robolectric.shadows.ShadowDialog.getLatestDialog();
  boolean listed=false;for(View view:descendants((ViewGroup)dialog.getWindow().getDecorView()))if(view instanceof TextView&&"Imagen".contentEquals(((TextView)view).getText()))listed=true;
  assertTrue(listed);dialog.dismiss();store.resizeMode(androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT);
 }
 @Test public void rebufferingShowsLoadingNoticeAndDiagnostic()throws Exception{
  Object original=get("player");Timeline timeline=((ExoPlayer)original).getCurrentTimeline();
  ExoPlayer buffering=(ExoPlayer)Proxy.newProxyInstance(ExoPlayer.class.getClassLoader(),new Class<?>[]{ExoPlayer.class},(p,m,a)->{switch(m.getName()){case "getPlaybackState":return Player.STATE_BUFFERING;case "getCurrentPosition":return 42000L;case "getCurrentTimeline":return timeline;case "getDuration":return 1500000L;default:if(m.getReturnType()==boolean.class)return false;if(m.getReturnType()==int.class)return 0;if(m.getReturnType()==long.class)return 0L;return null;}});
  set("player",buffering);((Runnable)get("rebuffering")).run();
  assertEquals("Cargando…",((TextView)get("status")).getText().toString());assertEquals(View.VISIBLE,((View)get("status")).getVisibility());
  assertTrue(((Store)get("store")).diagnostics().contains("Recarga en posición=42000"));
 }
 @Test public void finishingEpisodeRemovesItFromContinueWatching()throws Exception{
  Store store=(Store)get("store");activity.getIntent().putExtra("animeUrl","https://example.org/anime").putExtra("title","Prueba");
  store.rememberAnime(new Anime("Prueba","https://example.org/anime","https://example.org/img.jpg"));store.lastEpisode("https://example.org/anime","https://example.org/2");store.progress("https://example.org/2",60000,1500000);
  set("firstFrame",true);position=1430000;((Runnable)get("ticker")).run();
  assertEquals(0,store.history().length());assertTrue(store.watched("https://example.org/2"));assertEquals(1430000,store.position("https://example.org/2"));
 }
 @Test public void movingToNextEpisodeReappearsInContinueWatchingWithArtwork()throws Exception{
  Store store=(Store)get("store");activity.getIntent().putExtra("animeUrl","https://example.org/anime").putExtra("title","Prueba");
  store.rememberAnime(new Anime("Prueba","https://example.org/anime","https://example.org/img.jpg"));store.lastEpisode("https://example.org/anime","https://example.org/2");
  Method change=PlayerActivity.class.getDeclaredMethod("changeEpisode",int.class);change.setAccessible(true);change.invoke(activity,2);
  assertEquals(1,store.history().length());assertEquals("https://example.org/anime",store.history().optJSONObject(0).optString("url"));assertEquals("https://example.org/img.jpg",store.history().optJSONObject(0).optString("image"));
  assertEquals("https://example.org/3",store.lastEpisode("https://example.org/anime"));
 }
 @Test public void unexpectedSourceDataIsShownInSpanish()throws Exception{
  Method readable=PlayerActivity.class.getDeclaredMethod("readable",Exception.class);readable.setAccessible(true);
  String message=String.valueOf(readable.invoke(activity,new NumberFormatException("For input string: \"x\"")));
  assertTrue(message.contains("datos inesperados"));assertFalse(message.contains("For input string"));
 }
 @Test public void choosingWatchedEpisodeRestartsFromScratchWithoutPrompt()throws Exception{
  Store store=(Store)get("store");String url="https://example.org/3";store.progress(url,960,1000);assertTrue(store.watched(url));
  Method choose=PlayerActivity.class.getDeclaredMethod("chooseEpisode");choose.setAccessible(true);choose.invoke(activity);
  android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();dialog.getListView().performItemClick(null,2,2);
  Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  assertFalse(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().isShowing());
  assertFalse(store.watched(url));assertEquals(0,store.position(url));assertEquals(0,store.progress(url));assertEquals(2,get("index"));
 }
 @Test public void malformedPlaylistIntentFinishesWithoutCrashing(){
  Intent intent=new Intent().putStringArrayListExtra("episodes",new ArrayList<>(List.of("https://example.org/1"))).putStringArrayListExtra("names",new ArrayList<String>()).putExtra("index",0);
  ActivityController<FakePlayer> bad=Robolectric.buildActivity(FakePlayer.class,intent).setup();try{assertTrue(bad.get().isFinishing());}finally{bad.pause().stop().destroy();}
 }
 @Test public void speedPickerKeepsFocusOnSpeedButtonAfterChange()throws Exception{
  ((Store)get("store")).speed(1f);controlsReady();up();
  LinearLayout actions=(LinearLayout)get("actions");View speedButton=actions.findViewWithTag("speed");assertNotNull(speedButton);assertTrue(speedButton.requestFocus());
  Method choose=PlayerActivity.class.getDeclaredMethod("chooseSpeed");choose.setAccessible(true);choose.invoke(activity);
  android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();dialog.getListView().performItemClick(null,5,5);
  View root=(View)get("root");root.measure(View.MeasureSpec.makeMeasureSpec(1920,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.EXACTLY));root.layout(0,0,1920,1080);
  controller.windowFocusChanged(true);
  View restored=actions.findViewWithTag("speed");assertNotNull(restored);assertEquals("Velocidad · 1.5×",String.valueOf(restored.getContentDescription()));assertTrue(restored.hasFocus());
  ((Store)get("store")).speed(1f);
 }
}
