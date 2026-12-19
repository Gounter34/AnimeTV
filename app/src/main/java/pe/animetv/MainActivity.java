package pe.animetv;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.speech.RecognizerIntent;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import static pe.animetv.Models.*;
import pe.animetv.Models.Filter;

public class MainActivity extends Activity {
    final ExecutorService io=Executors.newFixedThreadPool(2),art=Executors.newFixedThreadPool(3),metadata=Executors.newFixedThreadPool(2);
    AnimeCards cards;
    ArtworkLoader artwork;
    SettingsScreen settingsScreen;
    LibraryScreen library;
    BackupController backup;
    CatalogScreen catalogScreen;
    DetailScreen detailScreen;
    private NewEpisodesTracker newEpisodesTracker;
    final Map<String,List<ImageView>> pendingImages=new HashMap<>();final Map<String,Future<?>> artworkTasks=new HashMap<>();final Map<ImageView,String> artworkKeys=new IdentityHashMap<>();final Map<ImageView,String> artworkUrls=new IdentityHashMap<>();final Map<ImageView,Runnable> artworkLoaded=new IdentityHashMap<>();final Map<ImageView,Runnable> artworkErrors=new IdentityHashMap<>(); final Set<String> externalBackdropRequests=java.util.concurrent.ConcurrentHashMap.newKeySet(); private android.speech.SpeechRecognizer speech; private boolean voicePending,voiceActive;
    private final List<Runnable> progressRefresh=new ArrayList<>();
    @Override protected void onResume(){super.onResume();if(store!=null)store.pruneContinueWatching();refreshProgress();refreshLibrarySections();refreshNewEpisodes();}
    String homeLibraryState(){return store.history().toString()+"|"+store.newEpisodesSignature();}
    String favoritesScreenState(){return store.favorites().toString()+"|"+store.newEpisodesSignature();}
    /** Favorites currently airing are checked in the background; a newer last episode raises the "Nuevo" flag. */
    void refreshNewEpisodes(){
        final long generation=requestGeneration;
        newEpisodesTracker.refresh(()->{if(isDestroyed()||detailView!=null||generation!=requestGeneration)return;if(section.equals("Inicio")){View focused=root.findFocus();Object tag=focused==null?null:focused.getTag();boolean restore=!header.hasFocus();home();if(restore&&catalogView instanceof TvRowsView){TvRowsView rows=(TvRowsView)catalogView;main.post(()->{if(detailView!=null||catalogView!=rows)return;View target=libraryCard(rows,tag);if(target==null)target=libraryCard(rows,null);if(target!=null)rows.restoreFocus(target);});}}else if(section.equals("Favoritos")&&!favoriteState.equals(favoritesScreenState()))showFavorites();});
    }
    void refreshProgress(){for(Runnable refresh:List.copyOf(progressRefresh))refresh.run();}
    private void refreshLibrarySections(){
        if(store==null||detailView!=null)return;
        boolean homeChanged=section.equals("Inicio")&&!homeHistory.equals(homeLibraryState()),favoritesChanged=section.equals("Favoritos")&&!favoriteState.equals(favoritesScreenState());
        if(!homeChanged&&!favoritesChanged)return;
        View focused=root.findFocus();Object tag=focused==null?null:focused.getTag();boolean restore=!header.hasFocus();
        if(homeChanged)home();else showFavorites();
        if(restore&&catalogView instanceof TvRowsView){TvRowsView rows=(TvRowsView)catalogView;main.post(()->{if(detailView!=null||catalogView!=rows)return;View target=libraryCard(rows,tag);if(target==null)target=libraryCard(rows,null);if(target!=null)rows.restoreFocus(target);else focusMenu();});}
    }
    private View libraryCard(View view,Object tag){
        if((view instanceof TvUi.PosterCard||view instanceof TvUi.EpisodeCard)&&(tag==null||tag.equals(view.getTag())))return view;
        if(view instanceof TvRowsView){for(View child:((TvRowsView)view).model.items){View found=libraryCard(child,tag);if(found!=null)return found;}}
        else if(view instanceof TvRowsView.Rail){for(View child:((TvRowsView.Rail)view).model.items){View found=libraryCard(child,tag);if(found!=null)return found;}}
        else if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int n=0;n<group.getChildCount();n++){View found=libraryCard(group.getChildAt(n),tag);if(found!=null)return found;}}
        return null;
    }
    void observeProgress(View view,Runnable refresh){refresh.run();view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewDetachedFromWindow(View v){progressRefresh.remove(refresh);}public void onViewAttachedToWindow(View v){if(!progressRefresh.contains(refresh))progressRefresh.add(refresh);refresh.run();}});}
    Recommendations recommendationLoader;
    final ExecutorService suggestions=Executors.newSingleThreadExecutor();
    Future<?> suggestionsTask,foregroundTask,filtersTask,warmTask;
    final ExecutorService controls=Executors.newSingleThreadExecutor(),preload=Executors.newSingleThreadExecutor();
    boolean filtersLoading;int filtersGeneration;Dialog filtersDialog;
    void cancelForeground(){if(foregroundTask!=null){foregroundTask.cancel(true);foregroundTask=null;}if(filtersTask!=null){filtersTask.cancel(true);filtersTask=null;}filtersLoading=false;filtersGeneration++;if(warmTask!=null){warmTask.cancel(true);warmTask=null;}if(filtersDialog!=null){filtersDialog.dismiss();filtersDialog=null;}}
    void cancelSuggestions(){if(suggestionsTask!=null){suggestionsTask.cancel(true);suggestionsTask=null;}}
    final TimedCache<List<RecentEpisode>> recentCache=new TimedCache<>(1,300000);
    final TimedCache<List<CalendarEntry>> calendarCache=new TimedCache<>(1,300000);
    final TimedCache<List<Anime>> catalogCache=new TimedCache<>(6,300000);
    private record SectionSnapshot(View view,View banner,int page,long time,String history){}
    private final LinkedHashMap<String,SectionSnapshot> sections=new LinkedHashMap<>(4,.75f,true);
    boolean sectionReady;String homeHistory="",favoriteState="";private long sectionBorn;
    private void navigate(String name,Runnable loader){
        if(name.equals(section)&&detailView==null&&sectionReady&&android.os.SystemClock.elapsedRealtime()-sectionBorn<300000)return;
        if(detailView==null&&sectionReady&&List.of("Inicio","Catálogo","Calendario").contains(section)){
            sections.put(section,new SectionSnapshot(catalogView,sectionBanner,page,sectionBorn,section.equals("Inicio")?homeHistory:""));
            while(sections.size()>3)sections.remove(sections.keySet().iterator().next());
        }
        SectionSnapshot saved=sections.remove(name);
        if(saved!=null&&android.os.SystemClock.elapsedRealtime()-saved.time()<300000&&(!name.equals("Inicio")||saved.history().equals(homeLibraryState()))){
            begin(name);content.removeAllViews();if(saved.view().getParent() instanceof ViewGroup)((ViewGroup)saved.view().getParent()).removeView(saved.view());catalogView=saved.view();sectionBanner=saved.banner();page=saved.page();sectionBorn=saved.time();if(name.equals("Inicio")){homeHistory=saved.history();}content.addView(catalogView,new LinearLayout.LayoutParams(-1,0,1));sectionReady=true;if(name.equals("Catálogo"))catalogScreen.resumePagination();
        }else loader.run();
    }
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW){sections.clear();images.evictAll();}}
    final Handler main=new Handler(Looper.getMainLooper());
    Source source;
    protected Source createSource() { return Sources.create(store.source(),adultMode); }
    final Map<String,String> filters=new LinkedHashMap<>();
    Store store;
    LinearLayout root,content,header,finder;
    private EditText search; private View searchButton;
    View catalogView,detailView,returnFocus,sectionBanner;
    int requestGeneration=0,page=1; boolean pendingCatalogFocus,pendingEntryFocus,focusFavoritesTab;
    String query="",section="Inicio",favoriteCategory="Por defecto";
    final android.util.LruCache<String,android.graphics.Bitmap> images=new android.util.LruCache<>(24*1024*1024) {
        protected int sizeOf(String key,android.graphics.Bitmap bitmap) { return bitmap.getByteCount(); }
    };
    private final Map<String,List<Runnable>> scoreWaiters=new HashMap<>();
    static final String NO_SCORE="★ -,-";
    void showRating(TextView view,float score){if(score<=0){view.setText(NO_SCORE);view.setContentDescription("Sin puntuación disponible");view.setVisibility(View.VISIBLE);return;}String value=String.format(Locale.ROOT,"%.1f",score);view.setText("★ "+value);view.setContentDescription("Puntuación "+value+" de 10");view.setVisibility(View.VISIBLE);}
    /** Starts rating lookup when a detail screen opens; cards only reuse cached values. */
    void prefetchScore(String url,String title){if(store.score(url)>0||!Sources.realUrl(url,adultMode)||title==null||title.isBlank()||scoreWaiters.containsKey(url))return;requestScore(url,title,()->{});}
    /** One AniList lookup per anime URL, shared by every visible card and the detail screen. */
    void requestScore(String url,String title,Runnable onDone){
        if(store.score(url)>0){onDone.run();return;}
        if(!Sources.realUrl(url,adultMode)||title==null||title.isBlank()){onDone.run();return;}
        List<Runnable> waiting=scoreWaiters.get(url);if(waiting!=null){waiting.add(onDone);return;}
        waiting=new ArrayList<>(List.of(onDone));scoreWaiters.put(url,waiting);
        metadata.execute(()->{float value=0;try{value=(float)ExternalBackdrops.score(title);}catch(Exception ignored){}final float score=value;main.post(()->{if(score>0)store.score(url,score);List<Runnable> callbacks=scoreWaiters.remove(url);if(callbacks!=null)for(Runnable callback:callbacks)callback.run();});});
    }
    boolean adultMode;
    private static final int LOGO_TAPS=5;private static final long LOGO_TAP_WINDOW_MS=3000L;
    private int logoTaps;private long logoWindowStart;
    private void configureMode(boolean adult){
        adultMode=adult;store=new Store(this,adult,Sources.defaultId(adult));store.pruneMetadata();
        source=createSource();cards=new AnimeCards(this);artwork=new ArtworkLoader(this);settingsScreen=new SettingsScreen(this);library=new LibraryScreen(this);backup=new BackupController(this);catalogScreen=new CatalogScreen(this);detailScreen=new DetailScreen(this);recommendationLoader=new Recommendations(source);
        newEpisodesTracker=new NewEpisodesTracker(store,main);
    }
    private void prepareModeSwitch(){
        cancelForeground();cancelSuggestions();++requestGeneration;
        if(newEpisodesTracker!=null)newEpisodesTracker.shutdown();
        if(artwork!=null)artwork.clear();
        if(speech!=null)speech.cancel();voiceActive=false;
        progressRefresh.clear();scoreWaiters.clear();sections.clear();recentCache.clear();calendarCache.clear();catalogCache.clear();externalBackdropRequests.clear();
        sectionBanner=null;catalogView=null;detailView=null;returnFocus=null;sectionReady=false;
        page=1;query="";filters.clear();favoriteCategory="Por defecto";
        pendingCatalogFocus=false;pendingEntryFocus=false;focusFavoritesTab=false;
        settingsCategory="Reproducci\u00f3n";settingsTabs=null;exitArmed=false;homeHistory="";favoriteState="";
        logoTaps=0;
    }
    private void switchMode(boolean adult){
        if(adult==adultMode)return;
        prepareModeSwitch();configureMode(adult);buildShell(false);
    }
    private void logoClicked(){
        long now=android.os.SystemClock.elapsedRealtime();
        if(logoTaps==0||now-logoWindowStart>LOGO_TAP_WINDOW_MS){logoTaps=0;logoWindowStart=now;}
        if(++logoTaps>=LOGO_TAPS){logoTaps=0;confirmModeSwitch();}
    }
    void confirmModeSwitch(){
        boolean leaving=adultMode;
        new AlertDialog.Builder(this).setTitle(leaving?"Salir del modo +18":"Modo +18")
            .setMessage(leaving?"\u00bfQuieres salir del modo +18 y volver a AnimeTV?":"Est\u00e1s ingresando al modo +18 de la app. \u00bfSeguro que quieres continuar?")
            .setNegativeButton("Cancelar",null)
            .setPositiveButton(leaving?"Salir":"Entrar",(dialog,which)->switchMode(!adultMode)).show();
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); ProtectedPages.attach(this);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        configureMode(false);buildShell(getIntent().getBooleanExtra("return-catalog",false));
    }
    private void buildShell(boolean openCatalog){
        if(openCatalog)getIntent().removeExtra("return-catalog");
        root=row(); root.setBackgroundColor(0xFF0A0E16); setContentView(root);
        header=column(); header.setPadding(dp(32),dp(8),dp(8),0); root.addView(header,new LinearLayout.LayoutParams(dp(164)+dp(32),-1));
        ImageView brand=new ImageView(this);brand.setImageResource(R.drawable.brand_cat_display);brand.setScaleType(ImageView.ScaleType.CENTER_CROP);brand.setContentDescription(adultMode?"AnimeTV modo +18":"AnimeTV");brand.setTag("brand-logo");brand.setPadding(0,0,0,0);GradientDrawable brandBg=TvUi.background(this,0xCC141C2A,0x3366CCFF);brandBg.setCornerRadius(dp(14));brandBg.setStroke(dp(1),0x3366CCFF);brand.setBackground(brandBg);brand.setClipToOutline(true);brand.setFocusable(false);brand.setClickable(true);brand.setOnClickListener(v->logoClicked());brand.setOnFocusChangeListener((v,focused)->{brandBg.setStroke(dp(focused?2:1),focused?TvUi.ACCENT2:0x3366CCFF);if(!focused)v.setFocusable(false);});LinearLayout branding=row();branding.setGravity(Gravity.CENTER_VERTICAL);branding.setPadding(0,dp(2),0,dp(4));branding.addView(brand,new LinearLayout.LayoutParams(dp(46),dp(46)));LinearLayout wordBox=row();wordBox.setGravity(Gravity.CENTER_VERTICAL);TextView wordmark=text(adultMode?"AnimeTV +18":"AnimeTV",22);wordmark.setTypeface(null,android.graphics.Typeface.BOLD);wordmark.setSingleLine(true);wordmark.setPadding(dp(12),0,0,0);android.text.SpannableString brandName=new android.text.SpannableString(adultMode?"AnimeTV +18":"AnimeTV");brandName.setSpan(new android.text.style.ForegroundColorSpan(TvUi.ACCENT2),5,7,0);if(adultMode)brandName.setSpan(new android.text.style.ForegroundColorSpan(0xFFFF7A90),8,brandName.length(),0);wordmark.setText(brandName);wordBox.addView(wordmark);branding.addView(wordBox);header.addView(branding,new LinearLayout.LayoutParams(-1,dp(68)));root.getViewTreeObserver().addOnGlobalFocusChangeListener((oldFocus,newFocus)->{if(header!=null&&header.getVisibility()==View.VISIBLE){boolean menuFocus=false;for(View v=newFocus;v!=null;v=v.getParent() instanceof View?(View)v.getParent():null)if(v==header){menuFocus=true;break;}menuExpanded(menuFocus);}});
        nav("Inicio","home",this::home); nav("Cat\u00e1logo","grid",()->loadCatalog(1)); if(!adultMode)nav("Calendario","calendar",this::calendar); nav("Favoritos","heart",this::showFavorites); nav("Ajustes","settings",this::settings);
        LinearLayout mainArea=column();root.addView(mainArea,new LinearLayout.LayoutParams(0,-1,1));
        finder=row();finder.setGravity(Gravity.CENTER_VERTICAL); finder.setPadding(dp(6),dp(12),dp(8),dp(8)); mainArea.addView(finder);
        search=new EditText(this); search.setSingleLine(true); search.setTextColor(TvUi.TEXT); search.setHintTextColor(TvUi.MUTED); search.setHint("Buscar anime\u2026"); search.setTextSize(17); search.setPadding(dp(18),0,dp(18),0); android.graphics.drawable.GradientDrawable searchBg=TvUi.background(this,0xFF121925,0x1FFFFFFF);searchBg.setCornerRadius(dp(23));searchBg.setStroke(dp(1),0x1FFFFFFF);search.setBackground(searchBg);
        finder.addView(search,new LinearLayout.LayoutParams(0,dp(46),1));
        searchButton=catalogAction("Buscar","search",this::submitSearch);finder.addView(searchButton,searchActionSize());search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);search.setOnEditorActionListener((v,action,event)-> {if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH||action==android.view.inputmethod.EditorInfo.IME_ACTION_NEXT||action==android.view.inputmethod.EditorInfo.IME_ACTION_DONE||(event!=null&&event.getKeyCode()==KeyEvent.KEYCODE_ENTER&&event.getAction()==KeyEvent.ACTION_DOWN)){submitSearch();return true;}return false;});search.setNextFocusForwardId(View.generateViewId());searchButton.setId(search.getNextFocusForwardId());
        finder.addView(catalogAction("Buscar por voz","voice",this::voice),searchActionSize());finder.addView(catalogAction("Filtros","filter",this::showFilters),searchActionSize());
        content=column(); content.setPadding(dp(6),0,dp(8),0); mainArea.addView(content,new LinearLayout.LayoutParams(-1,0,1));applySafeArea();menuExpanded(header.hasFocus());if(openCatalog)loadCatalog(1);else home();
    }
    private void nav(String label,String icon,Runnable action) { LinearLayout b=button(label,icon,()->navigate(label,action));b.setGravity(Gravity.CENTER_VERTICAL);b.setPadding(dp(12),dp(12),dp(8),dp(12));b.setTag(label);b.setOnFocusChangeListener((v,focused)->{TvUi.refreshFocus(v);if(focused)menuExpanded(true);else main.post(()->menuExpanded(header.hasFocus()));});b.setOnKeyListener((v,key,event)->{if(key==KeyEvent.KEYCODE_DPAD_RIGHT&&event.getAction()==KeyEvent.ACTION_DOWN){if(section.equals("Catálogo")){pendingCatalogFocus=!focusFirstCatalogAnime();}else enterSectionContent();return true;}return false;});TextView caption=(TextView)b.getChildAt(1);caption.setSingleLine(true);caption.setTextSize(16);caption.setTypeface(null,android.graphics.Typeface.BOLD);caption.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(4),0,dp(4));header.addView(b,p); }
    LinearLayout begin(String name) {
        cancelForeground();cancelSuggestions();++requestGeneration;sectionReady=false;sectionBorn=android.os.SystemClock.elapsedRealtime(); pendingCatalogFocus=false;pendingEntryFocus=false;section=name; detailView=null; returnFocus=null; header.setVisibility(View.VISIBLE); finder.setVisibility(name.equals("Catálogo")?View.VISIBLE:View.GONE);
        for(int i=1;i<header.getChildCount();i++) { View v=header.getChildAt(i); v.setSelected(name.equals(v.getTag())); TvUi.refreshFocus(v); }
        content.removeAllViews();TvRowsView rows=new TvRowsView(this);content.addView(rows,new LinearLayout.LayoutParams(-1,0,1));catalogView=rows;sectionBanner=null;return rows.model;
    }
    private void menuExpanded(boolean expanded){
        int width=dp(expanded?190:104);if(header.getLayoutParams().width!=width){header.getLayoutParams().width=width;header.requestLayout();}
        LinearLayout brand=(LinearLayout)header.getChildAt(0);brand.setGravity(expanded?Gravity.CENTER_VERTICAL:Gravity.CENTER);brand.getChildAt(1).setVisibility(expanded?View.VISIBLE:View.GONE);
        for(int n=1;n<header.getChildCount();n++){LinearLayout item=(LinearLayout)header.getChildAt(n);item.setGravity(expanded?Gravity.CENTER_VERTICAL:Gravity.CENTER);item.getChildAt(1).setVisibility(expanded?View.VISIBLE:View.GONE);item.setPadding(expanded?dp(12):0,expanded?dp(12):0,expanded?dp(8):0,expanded?dp(12):0);LinearLayout.LayoutParams iconParams=(LinearLayout.LayoutParams)item.getChildAt(0).getLayoutParams();iconParams.leftMargin=0;iconParams.rightMargin=expanded?dp(7):0;item.getChildAt(0).setLayoutParams(iconParams);}
    }
    void title(LinearLayout body,String title,String subtitle){
        LinearLayout banner=column();banner.setPadding(0,dp(16),0,dp(8));
        LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);
        View dot=new View(this);GradientDrawable dotBg=new GradientDrawable();dotBg.setShape(GradientDrawable.OVAL);dotBg.setColor(TvUi.ACCENT2);dot.setBackground(dotBg);LinearLayout.LayoutParams dotSize=new LinearLayout.LayoutParams(dp(9),dp(9));dotSize.rightMargin=dp(12);top.addView(dot,dotSize);
        String headingValue=section.equals("Catálogo")&&!query.isBlank()?"Resultados: "+query:(title==null||title.isBlank()?section:title);
        TextView heading=text("",28);heading.setTypeface(null,android.graphics.Typeface.BOLD);heading.setSingleLine(true);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);heading.setPadding(dp(0),dp(2),dp(4),dp(2));
        if(section.equals("Inicio")){android.text.SpannableString styled=new android.text.SpannableString(headingValue);int at=headingValue.indexOf("nuevo");if(at>=0)styled.setSpan(new android.text.style.ForegroundColorSpan(TvUi.ACCENT2),at,at+5,0);heading.setText(styled);}else heading.setText(headingValue);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout sourceBadge=TvUi.button(this,source.name(),null,this::sourcesInfo);sourceBadge.setFocusableInTouchMode(true);sourceBadge.setMinimumHeight(dp(28));sourceBadge.setPadding(dp(8),dp(2),dp(10),dp(2));((TextView)sourceBadge.getChildAt(0)).setTextSize(12);sourceBadge.addView(SourceBrand.icon(this,source.id(),15),0);((LinearLayout.LayoutParams)sourceBadge.getChildAt(0).getLayoutParams()).rightMargin=dp(7);sourceBadge.setTag("source-picker");sourceBadge.setContentDescription("Cambiar fuente. Fuente activa: "+source.name());top.addView(sourceBadge);banner.addView(top);
        TextView sub=text(subtitle,15);sub.setTextColor(TvUi.MUTED);sub.setPadding(dp(21),dp(4),dp(4),dp(2));banner.addView(sub);
        if(body instanceof TvRowsView.RowModel){sectionBanner=banner;body.addView(banner,0,new LinearLayout.LayoutParams(-1,-2));}else body.addView(banner);
    }
    LinearLayout sectionHeader(String title,String meta){
        LinearLayout head=row();head.setGravity(Gravity.CENTER_VERTICAL);head.setPadding(0,dp(6),0,dp(2));
        View dot=new View(this);GradientDrawable dotBg=new GradientDrawable();dotBg.setShape(GradientDrawable.OVAL);dotBg.setColor(TvUi.ACCENT2);dot.setBackground(dotBg);LinearLayout.LayoutParams dotSize=new LinearLayout.LayoutParams(dp(9),dp(9));dotSize.rightMargin=dp(11);head.addView(dot,dotSize);
        TextView label=text(title,24);label.setTypeface(null,android.graphics.Typeface.BOLD);label.setPadding(dp(0),dp(3),dp(12),dp(3));head.addView(label);
        if(meta!=null&&!meta.isBlank()){TextView extra=text(meta,14);extra.setTextColor(TvUi.MUTED);extra.setPadding(dp(2),dp(7),dp(10),dp(3));head.addView(extra);}
        View line=new View(this);line.setBackground(TvUi.gradient(this,0x24FFFFFF,0x00FFFFFF,0,0));LinearLayout.LayoutParams lineSize=new LinearLayout.LayoutParams(0,Math.max(1,dp(1)),1);lineSize.leftMargin=dp(6);head.addView(line,lineSize);
        return head;
    }
    int calendarDay=java.time.LocalDate.now().getDayOfWeek().getValue();
    private void continueWatching(LinearLayout body,JSONArray history){library.continueWatching(body,history);}
    void clearContinueMenu(LinearLayout field){library.clearContinueMenu(field);}
    private void home(){library.home();}
    private void calendar(){library.calendar();}
    private void removeContinueMenu(Anime anime,int index,boolean held){library.removeContinueMenu(anime,index,held);}
    private void renderCalendar(LinearLayout body,List<CalendarEntry> entries){library.renderCalendar(body,entries);}
    private void serverPreferencePicker(String id,LinearLayout field){settingsScreen.serverPreferencePicker(id,field);}

    boolean valid(int token) { return token==requestGeneration && !isDestroyed(); }
    private void submitSearch() { query=search.getText().toString().trim();((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);search.clearFocus();loadCatalog(1);searchButton.requestFocus(); }
    private void keyboardFallback(String message) { message(message);search.requestFocus();((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(search,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT); }
    private void voice() {
        if(android.os.Build.VERSION.SDK_INT>=23&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){voicePending=true;requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},41);return;}
        if(!android.speech.SpeechRecognizer.isRecognitionAvailable(this)){keyboardFallback("No hay servicio de voz disponible. Puedes usar el micrófono de Gboard.");return;}
        if(speech==null){speech=android.speech.SpeechRecognizer.createSpeechRecognizer(this);speech.setRecognitionListener(new android.speech.RecognitionListener(){
            public void onReadyForSpeech(Bundle b){message("Escuchando…");}public void onBeginningOfSpeech(){}public void onRmsChanged(float rms){}public void onBufferReceived(byte[] b){}public void onEndOfSpeech(){}public void onEvent(int type,Bundle b){}
            private void words(Bundle b,boolean finish){ArrayList<String> matches=b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);if(matches!=null&&!matches.isEmpty()){search.setText(matches.get(0));if(finish)submitSearch();}else if(finish)keyboardFallback("No se recibió texto. Puedes usar el micrófono del teclado.");}
            public void onResults(Bundle b){if(!voiceActive)return;voiceActive=false;words(b,true);}public void onPartialResults(Bundle b){if(voiceActive)words(b,false);}public void onError(int code){if(!voiceActive)return;voiceActive=false;keyboardFallback("La búsqueda por voz no pudo completarse ("+code+"). Usa el micrófono de Gboard o escribe el título.");}
        });}
        Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"es-PE").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);voiceActive=true;speech.startListening(intent);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==41&&voicePending){voicePending=false;if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)voice();else keyboardFallback("Puedes buscar con el micrófono de Gboard o escribiendo.");}}
    @Override protected void onActivityResult(int request,int result,Intent data) { super.onActivityResult(request,result,data); if(backup!=null&&backup.handleResult(request,result,data))return; if(request==40 && result==RESULT_OK && data!=null) { ArrayList<String> words=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS); if(words!=null && !words.isEmpty()) { search.setText(words.get(0)); query=words.get(0); loadCatalog(1); } } }
    private void loadCatalog(int selectedPage){catalogScreen.loadCatalog(selectedPage);}
    void displayGrid(LinearLayout parent,List<Anime> items){catalogScreen.displayGrid(parent,items);}
    private View findPoster(View view){return catalogScreen.findPoster(view);}
    private boolean focusFirstCatalogAnime(){return catalogScreen.focusFirstCatalogAnime();}
    /** First useful card when entering a section from the side menu: continue watching, then recent, selected calendar day or selected favorite tab. */
    private View sectionEntryCard(TvRowsView rows){
        for(View item:rows.model.items){
            if(!(item instanceof TvRowsView.Rail))continue;
            TvRowsView.Rail rail=(TvRowsView.Rail)item;if(rail.model.items.isEmpty())continue;
            if(section.equals("Calendario"))for(View v:rail.model.items)if(Objects.equals(v.getTag(),calendarDay))return v;
            if(section.equals("Favoritos"))for(View v:rail.model.items)if(v.isSelected())return v;
            return rail.model.items.get(0);
        }
        return null;
    }
    private void enterSectionContent(){
        if(detailView!=null||header==null)return;
        if(section.equals("Ajustes")&&settingsTabs!=null){View tab=settingsTabs.findViewWithTag("settings-category:"+settingsCategory);if(tab==null&&settingsTabs.getChildCount()>0)tab=settingsTabs.getChildAt(0);if(tab!=null){pendingEntryFocus=false;tab.requestFocus();return;}}
        if(!(catalogView instanceof TvRowsView)){View target=firstFocusable(content);if(target!=null)target.requestFocus();return;}
        TvRowsView rows=(TvRowsView)catalogView;
        int selected=rows.grid.getSelectedPosition();View row=selected>=0&&selected<rows.model.items.size()?rows.model.items.get(selected):null;
        if(row!=null&&row!=sectionBanner&&(row instanceof TvRowsView.Rail?!((TvRowsView.Rail)row).model.items.isEmpty():row.isFocusable())){pendingEntryFocus=false;rows.focusContent();return;}
        View card=sectionEntryCard(rows);
        if(card!=null){pendingEntryFocus=false;rows.restoreFocus(card);return;}
        pendingEntryFocus=true;
    }
    void resolvePendingEntryFocus(boolean loaded){
        if(!pendingEntryFocus||detailView!=null)return;
        if(header!=null&&header.hasFocus()){View focused=root.findFocus();if(focused==null||!section.equals(String.valueOf(focused.getTag()))){pendingEntryFocus=false;return;}}
        if(catalogView instanceof TvRowsView){View card=sectionEntryCard((TvRowsView)catalogView);if(card!=null){pendingEntryFocus=false;((TvRowsView)catalogView).restoreFocus(card);return;}}
        if(loaded){pendingEntryFocus=false;if(catalogView instanceof TvRowsView)((TvRowsView)catalogView).focusContent();}
    }
    LinearLayout shelf(LinearLayout parent) { TvRowsView.Rail rail=new TvRowsView.Rail(this);parent.addView(rail,new LinearLayout.LayoutParams(-1,-2));return rail.model; }
    private View firstFocusable(View view){if(view instanceof TvRowsView)return ((TvRowsView)view).grid;if(view.getVisibility()!=View.VISIBLE)return null;if(view.isFocusable()&&!(view instanceof ScrollView)&&!(view instanceof HorizontalScrollView))return view;if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int n=0;n<group.getChildCount();n++){View found=firstFocusable(group.getChildAt(n));if(found!=null)return found;}}return null;}
    View portrait(Anime anime,String subtitle,Runnable action){return cards.portrait(anime,subtitle,action);}
    View landscape(String title,String subtitle,String url,Runnable action){return cards.landscape(title,subtitle,url,action);}
    void addShelfCard(LinearLayout line,View card){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(140),-2);p.setMargins(0,0,dp(16),0);line.addView(card,p);}
    ImageView poster(String url){return artwork.poster(url);}
    void addProgress(FrameLayout card,String episode) {addProgress(card,()->episode,true);}
    void addProgress(FrameLayout card,java.util.function.Supplier<String> episodeUrl) {
        addProgress(card,episodeUrl,false);
    }
    void addProgress(FrameLayout card,java.util.function.Supplier<String> episodeUrl,boolean fadeWatched) {
        String episode=episodeUrl.get();
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);bar.setProgress(store.progress(episode));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(TvUi.ACCENT));card.addView(bar,new FrameLayout.LayoutParams(-1,dp(4),Gravity.BOTTOM));
        TextView check=text("✓",18);check.setPadding(dp(8),dp(4),dp(8),dp(4));check.setBackground(TvUi.background(this,0xCC101318,0));check.setVisibility(store.watched(episode)?View.VISIBLE:View.GONE);card.addView(check,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END));
        ImageView artwork=fadeWatched&&card.getChildAt(0) instanceof ImageView?(ImageView)card.getChildAt(0):null;
        android.graphics.ColorMatrix grayscale=new android.graphics.ColorMatrix();grayscale.setSaturation(0.15f);android.graphics.ColorMatrixColorFilter watchedFilter=new android.graphics.ColorMatrixColorFilter(grayscale);
        observeProgress(card,()->{String current=episodeUrl.get();boolean watched=store.watched(current);bar.setProgress(watched?1000:store.progress(current));bar.setVisibility(watched||store.duration(current)>0?View.VISIBLE:View.GONE);check.setVisibility(watched?View.VISIBLE:View.GONE);if(artwork!=null){artwork.setColorFilter(watched?watchedFilter:null);artwork.setAlpha(watched?0.65f:1f);}});
    }
    LinearLayout compactEpisode(Episode episode,Runnable action){
        TvUi.ProgressRow item=new TvUi.ProgressRow(this);item.setContentDescription(episode.name());item.setGravity(Gravity.CENTER_VERTICAL);item.setPadding(dp(12),dp(6),dp(12),dp(6));item.setMinimumHeight(dp(44));TvUi.focus(item);item.setOnClickListener(v->action.run());
        TextView caption=text(episode.name(),15);caption.setTypeface(null,android.graphics.Typeface.BOLD);caption.setSingleLine(true);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);item.addView(caption,new LinearLayout.LayoutParams(0,-2,1));TextView check=text("✓",18);check.setTag("episode-watched-check");check.setPadding(dp(12),0,0,0);item.addView(check,new LinearLayout.LayoutParams(-2,-2));
        observeProgress(item,()->{boolean watched=store.watched(episode.url());check.setVisibility(watched?View.VISIBLE:View.GONE);item.setContentDescription(episode.name()+(watched?", visto":""));item.setProgress(watched?1000:store.progress(episode.url()));});return item;
    }
    void addCard(LinearLayout line,View card) { LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-2,1); size.setMargins(0,dp(8),dp(12),dp(8)); line.addView(card,size); }
    void pad(LinearLayout line,int count,int columns) { if(line!=null && count%columns!=0)for(int n=count%columns;n<columns;n++)line.addView(new View(this),new LinearLayout.LayoutParams(0,1,1)); }
    void detachArtwork(ImageView view){artwork.detachArtwork(view);}
    void prefetchNeighbors(View focused,int targetWidth){artwork.prefetchNeighbors(focused,targetWidth);}
    void prefetchImage(String url,int targetWidth){artwork.prefetchImage(url,targetWidth);}
    void image(ImageView view,String url){artwork.image(view,url);}
    void image(ImageView view,String url,int targetWidth){artwork.image(view,url,targetWidth);}
    void image(ImageView view,String url,int targetWidth,Runnable onError){artwork.image(view,url,targetWidth,onError);}
    void image(ImageView view,String url,int targetWidth,Runnable onError,Runnable onLoaded){artwork.image(view,url,targetWidth,onError,onLoaded);}
    void showDetail(Anime anime){detailScreen.showDetail(anime);}
    private void addDetailHeader(LinearLayout panel,LinearLayout hero,String backdrop){detailScreen.addDetailHeader(panel,hero,backdrop);}
    private void renderDetail(LinearLayout panel,Detail detail,int token){detailScreen.renderDetail(panel,detail,token);}
    void episodeMenu(Detail detail,int index,View origin,boolean held){detailScreen.episodeMenu(detail,index,origin,held);}
    private void warmEpisode(Detail detail,String requested,int token){detailScreen.warmEpisode(detail,requested,token);}
    void play(Detail detail,int index){detailScreen.play(detail,index);}
    private void returnCatalog() { cancelForeground();cancelSuggestions();++requestGeneration; detailView=null; header.setVisibility(View.VISIBLE); finder.setVisibility(section.equals("Catálogo")?View.VISIBLE:View.GONE); content.removeAllViews(); if(catalogView!=null) { if(catalogView.getParent()!=null)((ViewGroup)catalogView.getParent()).removeView(catalogView); content.addView(catalogView,new LinearLayout.LayoutParams(-1,0,1)); if(returnFocus!=null&&catalogView instanceof TvRowsView)((TvRowsView)catalogView).restoreFocus(returnFocus);catalogScreen.resumePagination();refreshLibrarySections(); } else home(); }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getKeyCode()==KeyEvent.KEYCODE_DPAD_UP&&root!=null){
            View focused=root.findFocus(),logo=root.findViewWithTag("brand-logo");
            if(focused!=null&&logo!=null&&"Inicio".equals(String.valueOf(focused.getTag()))){logo.setFocusable(true);logo.requestFocus();return true;}
        }
        if(event.getAction()==KeyEvent.ACTION_DOWN&&detailView==null&&section.equals("Catálogo")&&catalogView instanceof TvRowsView){
            TvRowsView rows=(TvRowsView)catalogView;View focused=root.findFocus(),first=findPoster(rows);
            if(event.getKeyCode()==KeyEvent.KEYCODE_DPAD_UP&&focused instanceof TvUi.PosterCard&&first!=null&&rows.model.indexContaining(focused)==rows.model.indexContaining(first)){search.requestFocus();return true;}
            if(event.getKeyCode()==KeyEvent.KEYCODE_DPAD_DOWN&&finder.hasFocus()){if(focused!=search&&sectionBanner!=null){View picker=sectionBanner.findViewWithTag("source-picker");if(picker!=null){if(picker.isAttachedToWindow())picker.requestFocus();else rows.restoreFocus(picker);return true;}}if(focusFirstCatalogAnime())return true;}
        }

        if(event.getKeyCode()==KeyEvent.KEYCODE_DPAD_LEFT&&event.getAction()==KeyEvent.ACTION_DOWN&&detailView==null&&header!=null&&!header.hasFocus()){
            View focused=root.findFocus();boolean first=focused==search;
            for(View v=focused;v!=null&&v.getParent() instanceof View;v=(View)v.getParent())if(v instanceof TvRowsView.Rail){TvRowsView.Rail rail=(TvRowsView.Rail)v;first=rail.model.indexContaining(focused)==0;break;}
            if(!first&&catalogView instanceof TvRowsView&&focused!=null){TvRowsView rows=(TvRowsView)catalogView;int index=rows.model.indexContaining(focused);if(index>=0&&!(rows.model.items.get(index) instanceof TvRowsView.Rail))first=firstFocusable(rows.model.items.get(index))==focused;}
            if(first){focusMenu();return true;}
        }return super.dispatchKeyEvent(event);
    }
    private void focusMenu(){for(int n=1;n<header.getChildCount();n++)if(section.equals(header.getChildAt(n).getTag())){header.getChildAt(n).requestFocus();return;}}
    private static final long EXIT_CONFIRM_MS=2500;private boolean exitArmed;private long lastBackPress;private final Runnable disarmExit=()->exitArmed=false;
    @Override public void onBackPressed() {
        if(detailView!=null){exitArmed=false;returnCatalog();}
        else if(section.equals("Catálogo")&&page>1){exitArmed=false;loadCatalog(page-1);}
        else if(!header.hasFocus()){exitArmed=false;for(int n=1;n<header.getChildCount();n++)if(section.equals(header.getChildAt(n).getTag())){header.getChildAt(n).requestFocus();return;}}
        else if(exitArmed&&android.os.SystemClock.elapsedRealtime()-lastBackPress<=EXIT_CONFIRM_MS){exitArmed=false;main.removeCallbacks(disarmExit);super.onBackPressed();}
        else {exitArmed=true;lastBackPress=android.os.SystemClock.elapsedRealtime();main.removeCallbacks(disarmExit);main.postDelayed(disarmExit,EXIT_CONFIRM_MS);message("Pulsa Atrás otra vez para salir");}
    }
    private void showFavorites(){library.showFavorites();}
    Dialog dialog(String title,LinearLayout body){return TvUi.dialog(this,title,body,false);}
    private void showFilters(){catalogScreen.showFilters();}
    String settingsCategory="Reproducción";
    LinearLayout settingsTabs;
    private void settings(){settingsScreen.show();}
    private void renderSettingsCategory(String category,LinearLayout body){settingsScreen.renderCategory(category,body);}
    void exportBackup(){if(backup!=null)backup.exportBackup();}
    void importBackup(){if(backup!=null)backup.importBackup();}
    void afterBackupImport(String notice){sections.clear();homeHistory="";favoriteState="";favoriteCategory="Por defecto";focusFavoritesTab=false;refreshProgress();refreshLibrarySections();message(notice);}
    private void selectSource(String id){
        store.source(id);
        if(adultMode){boolean openCatalog=section.equals("Cat\u00e1logo");prepareModeSwitch();configureMode(adultMode);buildShell(openCatalog);}
        else{getIntent().putExtra("return-catalog",section.equals("Cat\u00e1logo"));recreate();}
    }
    private static String sourceLanguages(String id){return switch(id==null?"":id){case "latanime"->"Latino y castellano";case "tioanime","hentaila","hentaijk","hentaitk"->"Subtitulado";case "123av"->"Voces en japonés";default->"Subtitulado y doblado";};}
    private void sourcesInfo(){
        if(filtersTask!=null){filtersTask.cancel(true);filtersTask=null;}filtersLoading=false;filtersGeneration++;View opener=root.findFocus();LinearLayout body=column();Dialog picker=dialog("FUENTES DE ANIME",body);picker.setOnDismissListener(d->{if(opener!=null&&opener.isAttachedToWindow())opener.requestFocus();});

        if(adultMode&&Sources.ids(true).isEmpty()){body.addView(text("A\u00fan no hay fuentes +18 instaladas.",14));}
        for(String id:Sources.ids(adultMode)){
            Source available=Sources.create(id,adultMode);boolean active=source.id().equals(id);LinearLayout choice=row();choice.setGravity(Gravity.CENTER_VERTICAL);choice.setPadding(dp(10),dp(8),dp(10),dp(8));choice.setMinimumHeight(dp(66));
            ImageView icon=SourceBrand.icon(this,id,40);LinearLayout logoBox=row();logoBox.setGravity(Gravity.CENTER);logoBox.setBackground(TvUi.background(this,0xFF10131A,0));logoBox.addView(icon);choice.addView(logoBox,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout labels=column();labels.setPadding(dp(14),0,dp(10),0);TextView name=text(available.name(),18);name.setTypeface(null,android.graphics.Typeface.BOLD);labels.addView(name);labels.addView(TvUi.text(this,sourceLanguages(id),12,TvUi.MUTED));choice.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            TextView selected=TvUi.text(this,active?"✓":"",21,TvUi.ACCENT);choice.addView(selected,new LinearLayout.LayoutParams(dp(26),-2));TvUi.focus(choice);choice.setFocusableInTouchMode(true);choice.setSelected(active);TvUi.refreshFocus(choice);choice.setContentDescription(available.name()+(active?", fuente activa":""));choice.setTag("source-choice:"+id);
            choice.setOnClickListener(v->{picker.dismiss();if(!active)selectSource(id);});LinearLayout.LayoutParams gap=new LinearLayout.LayoutParams(-1,-2);gap.bottomMargin=dp(5);body.addView(choice,gap);
        }
        LinearLayout cancel=button("Cancelar","close",picker::dismiss);cancel.setGravity(Gravity.CENTER);cancel.setFocusableInTouchMode(true);cancel.setTag("source-cancel");cancel.setId(View.generateViewId());
        for(int n=0;n<body.getChildCount();n++)body.getChildAt(n).setId(View.generateViewId());
        for(int n=0;n<body.getChildCount();n++){View choice=body.getChildAt(n);choice.setNextFocusUpId((n==0?choice:body.getChildAt(n-1)).getId());choice.setNextFocusDownId((n+1<body.getChildCount()?body.getChildAt(n+1):cancel).getId());choice.setNextFocusLeftId(choice.getId());choice.setNextFocusRightId(choice.getId());}
        cancel.setNextFocusUpId(body.getChildAt(body.getChildCount()-1).getId());cancel.setNextFocusDownId(cancel.getId());
        // ScrollView's internal focus search cannot reach a footer outside its subtree.
        picker.setOnKeyListener((dialog,key,event)->{
            if(event.getAction()!=KeyEvent.ACTION_DOWN||(key!=KeyEvent.KEYCODE_DPAD_UP&&key!=KeyEvent.KEYCODE_DPAD_DOWN))return false;
            View focused=picker.getCurrentFocus();int index=focused==cancel?body.getChildCount():-1;for(int n=0;n<body.getChildCount();n++)if(focused==body.getChildAt(n))index=n;
            if(index<0)return false;int next=Math.max(0,Math.min(body.getChildCount(),index+(key==KeyEvent.KEYCODE_DPAD_DOWN?1:-1)));(next==body.getChildCount()?cancel:body.getChildAt(next)).requestFocus();return true;
        });
        LinearLayout panel=(LinearLayout)((ViewGroup)picker.getWindow().getDecorView().findViewById(android.R.id.content)).getChildAt(0);GradientDrawable rounded=TvUi.background(this,0xFF252831,0);rounded.setCornerRadius(dp(28));panel.setBackground(rounded);LinearLayout.LayoutParams cancelSize=new LinearLayout.LayoutParams(-1,-2);cancelSize.topMargin=dp(8);panel.addView(cancel,cancelSize);TextView heading=(TextView)panel.getChildAt(0);panel.removeView(heading);LinearLayout headingBox=column();headingBox.setGravity(Gravity.CENTER);TvUi.Icon puzzle=new TvUi.Icon(this,"puzzle");headingBox.addView(puzzle,new LinearLayout.LayoutParams(dp(28),dp(28)));heading.setGravity(Gravity.CENTER);heading.setTextSize(16);heading.setPadding(0,dp(10),0,dp(18));headingBox.addView(heading);panel.addView(headingBox,0);picker.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);picker.getWindow().setDimAmount(.7f);panel.post(()->{picker.getWindow().setLayout(Math.min(dp(480),getResources().getDisplayMetrics().widthPixels-dp(40)),Math.min(body.getMeasuredHeight()+dp(160),getResources().getDisplayMetrics().heightPixels-dp(40)));View active=body.findViewWithTag("source-choice:"+source.id());if(active!=null)active.requestFocus();});
    }

    private void addMenuAction(LinearLayout body,View control){LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2);size.topMargin=dp(6);size.bottomMargin=dp(6);body.addView(control,size);}
    void message(String value) { Toast.makeText(this,value,Toast.LENGTH_LONG).show(); }
    private void applySafeArea(){root.setPadding(0,0,0,0);if(header!=null){header.setPadding(dp(32),dp(8),dp(8),0);menuExpanded(header.hasFocus());}}
    int dp(int value) { return TvUi.dp(this,value); }
    LinearLayout column() { LinearLayout view=new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); return view; }
    LinearLayout row() { LinearLayout view=new LinearLayout(this); view.setGravity(Gravity.TOP); return view; }
    TextView text(String value,int size) { TextView view=TvUi.text(this,value,size,TvUi.TEXT); view.setPadding(dp(4),dp(5),dp(4),dp(5)); return view; }
    private LinearLayout.LayoutParams searchActionSize(){LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(46),dp(46));size.leftMargin=dp(8);return size;}
    private LinearLayout catalogAction(String label,String icon,Runnable action){LinearLayout button=button("",icon,action);button.setContentDescription(label);button.setFocusableInTouchMode(true);button.setMinimumHeight(dp(46));button.setMinimumWidth(dp(46));return button;}
    LinearLayout button(String value,String icon,Runnable action) { return TvUi.button(this,value,icon,action); }
    void addAction(LinearLayout parent,View child) { LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.setMargins(dp(4),dp(4),dp(4),dp(4)); parent.addView(child,p); }
    @Override protected void onPause(){voiceActive=false;if(speech!=null)speech.cancel();super.onPause();}
    @Override protected void onDestroy() { ProtectedPages.detach(this); ++requestGeneration; cancelForeground();cancelSuggestions();suggestions.shutdownNow();controls.shutdownNow();preload.shutdownNow();io.shutdownNow();if(newEpisodesTracker!=null)newEpisodesTracker.shutdown();if(artwork!=null)artwork.clear();art.shutdownNow();metadata.shutdownNow();if(speech!=null)speech.destroy(); main.removeCallbacksAndMessages(null); super.onDestroy(); }
}









