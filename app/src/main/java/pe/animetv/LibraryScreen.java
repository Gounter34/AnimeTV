package pe.animetv;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import static pe.animetv.Models.*;

/** Home, calendar, favorites and continue-watching screens, kept separate from the main shell. */
final class LibraryScreen {
    private final MainActivity host;
    LibraryScreen(MainActivity host){this.host=host;}
    void continueWatching(LinearLayout body,JSONArray history){
        LinearLayout line=host.shelf(body);
        for(int n=0;n<Math.min(10,history.length());n++){
            JSONObject a=history.optJSONObject(n);if(a==null)continue;Anime anime=new Anime(a.optString("title"),a.optString("url"),a.optString("image"));
            String last=host.store.lastEpisode(anime.url()),artwork=host.store.backdrop(anime.url());
            if(!last.isBlank()&&host.store.finished(last))continue;
            FrameLayout card=(FrameLayout)host.landscape(anime.title(),"",artwork.isBlank()?anime.image():artwork,()->{host.returnFocus=host.root.findFocus();host.showDetail(anime);});
            final int historyIndex=n;card.setTag("continue:"+anime.url());LongOk.bind(card,held->removeContinueMenu(anime,historyIndex,held));
            TextView label=(TextView)card.getChildAt(2);label.setMaxLines(2);label.setTextSize(17);label.setPadding(host.dp(14),host.dp(8),host.dp(14),host.dp(12));
            LinearLayout origin=SourceBrand.badge(host,Sources.forUrl(anime.url(),host.source,host.adultMode),10);GradientDrawable chipBg=TvUi.background(host,0xB30A0E16,0x1FFFFFFF);chipBg.setCornerRadius(host.dp(14));chipBg.setStroke(host.dp(1),0x1FFFFFFF);origin.setBackground(chipBg);origin.setPadding(host.dp(8),host.dp(4),host.dp(11),host.dp(4));FrameLayout.LayoutParams badge=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);badge.setMargins(host.dp(12),host.dp(12),host.dp(9),0);card.addView(origin,badge);
            LinearLayout episodeBadge=host.row();episodeBadge.setTag("continue-episode");episodeBadge.setGravity(Gravity.CENTER_VERTICAL);episodeBadge.setPadding(host.dp(8),host.dp(4),host.dp(11),host.dp(4));GradientDrawable episodeBg=TvUi.background(host,0xB30A0E16,0x1FFFFFFF);episodeBg.setCornerRadius(host.dp(14));episodeBg.setStroke(host.dp(1),0x1FFFFFFF);episodeBadge.setBackground(episodeBg);TextView episodeLabel=TvUi.text(host,"",10,TvUi.TEXT);episodeLabel.setSingleLine(true);episodeBadge.addView(episodeLabel);FrameLayout.LayoutParams episodeBadgeSize=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);episodeBadgeSize.setMargins(host.dp(9),host.dp(12),host.dp(12),0);card.addView(episodeBadge,episodeBadgeSize);
            host.observeProgress(card,()->{String current=host.store.lastEpisode(anime.url());long duration=host.store.duration(current),position=host.store.position(current);label.setText(continueLabel(anime.title(),duration>0?Math.max(0,(duration-position)/60000)+" min restantes":""));String chapter=host.store.lastEpisodeName(anime.url());if(chapter.isBlank())chapter=episodeFromUrl(current);episodeLabel.setText(chapter);episodeBadge.setVisibility(chapter.isBlank()?View.GONE:View.VISIBLE);episodeBadge.setContentDescription(chapter.isBlank()?"":("Capítulo en curso: "+chapter));});
            host.addProgress(card,()->host.store.lastEpisode(anime.url()));LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(host.dp(300),-2);size.rightMargin=host.dp(16);line.addView(card,size);
        }
    }
    private static String episodeFromUrl(String url){
        if(url==null||url.isBlank())return "";
        String path=url;int query=path.indexOf('?'),hash=path.indexOf('#');if(query>=0)path=path.substring(0,query);if(hash>=0)path=path.substring(0,hash);
        while(path.endsWith("/"))path=path.substring(0,path.length()-1);
        String last=path.substring(Math.max(path.lastIndexOf('/'),path.lastIndexOf('-'))+1);
        return last.matches("\\d+(?:\\.\\d+)?")?"Episodio "+last:"";
    }
    private CharSequence continueLabel(String title,String remaining){
        if(remaining==null||remaining.isBlank())return title;
        android.text.SpannableString styled=new android.text.SpannableString(title+"\n"+remaining);
        styled.setSpan(new android.text.style.ForegroundColorSpan(TvUi.ACCENT2),title.length()+1,styled.length(),0);
        styled.setSpan(new android.text.style.RelativeSizeSpan(0.82f),title.length()+1,styled.length(),0);
        styled.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),0,title.length(),0);
        return styled;
    }
    void removeContinueMenu(Anime anime,int index,boolean held){
        LinearLayout body=host.column();Dialog menu=host.dialog("Seguir viendo",body);
        body.addView(host.text("¿Quieres eliminar este episodio de Seguir viendo?",17));body.addView(host.text(anime.title(),15));body.addView(host.text("Tu progreso queda guardado.",12));body.addView(new View(host),new LinearLayout.LayoutParams(-1,host.dp(6)));
        View remove=host.button("Eliminar de Seguir viendo","close",()->{host.store.removeContinueWatching(anime.url());menu.dismiss();refreshContinueHome(index);});remove.setTag("continue-remove");LinearLayout.LayoutParams removeSize=new LinearLayout.LayoutParams(-1,-2);removeSize.bottomMargin=host.dp(8);body.addView(remove,removeSize);
        View cancel=host.button("Cancelar",null,menu::dismiss);cancel.setTag("continue-cancel");body.addView(cancel,new LinearLayout.LayoutParams(-1,-2));
        LongOk.consumeHeldRelease(menu,held);
    }
    private void refreshContinueHome(int index){
        home();TvRowsView rows=(TvRowsView)host.catalogView;JSONArray history=host.store.history();
        if(history.length()==0){View nav=host.header.findViewWithTag("Inicio");if(nav!=null)nav.requestFocus();return;}
        JSONObject next=history.optJSONObject(Math.min(index,Math.min(9,history.length()-1)));if(next==null){View nav=host.header.findViewWithTag("Inicio");if(nav!=null)nav.requestFocus();return;}String tag="continue:"+next.optString("url");
        host.main.post(()->{if(!host.section.equals("Inicio")||host.catalogView!=rows)return;for(View item:rows.model.items)if(item instanceof TvRowsView.Rail)for(View card:((TvRowsView.Rail)item).model.items)if(tag.equals(card.getTag())){rows.restoreFocus(card);return;}});
    }
    void clearContinueMenu(LinearLayout field){
        LinearLayout body=host.column();Dialog menu=host.dialog("Limpiar Seguir viendo",body);
        body.addView(host.text("¿Quieres eliminar todos los episodios de Seguir viendo?",17));body.addView(host.text("Tu progreso queda guardado.",12));body.addView(new View(host),new LinearLayout.LayoutParams(-1,host.dp(6)));
        View clear=host.button("Limpiar Seguir viendo","close",()->{host.store.clearContinueWatching();((TextView)field.getChildAt(1)).setText("Sin episodios");field.setContentDescription("Limpiar Seguir viendo, Sin episodios");menu.dismiss();});clear.setTag("continue-clear-confirm");LinearLayout.LayoutParams clearSize=new LinearLayout.LayoutParams(-1,-2);clearSize.bottomMargin=host.dp(8);body.addView(clear,clearSize);
        View cancel=host.button("Cancelar",null,menu::dismiss);cancel.setTag("continue-cancel");body.addView(cancel,new LinearLayout.LayoutParams(-1,-2));
    }
    void home(){
        host.homeHistory=host.homeLibraryState();
        LinearLayout body=host.begin("Inicio");host.title(body,"Hoy hay algo nuevo para ver","Últimos capítulos publicados");
        if(host.adultMode&&Sources.ids(true).isEmpty()){host.sectionReady=true;TextView note=host.text("Modo +18 activo. A\u00fan no hay fuentes +18 instaladas.",17);note.setTextColor(TvUi.MUTED);note.setPadding(host.dp(8),host.dp(18),host.dp(8),host.dp(8));body.addView(note);return;}
        JSONArray favorites=host.store.favorites();List<Anime> fresh=new ArrayList<>();for(int n=0;n<favorites.length();n++){JSONObject f=favorites.optJSONObject(n);if(f!=null&&host.store.hasNewEpisode(f.optString("url")))fresh.add(new Anime(f.optString("title"),f.optString("url"),f.optString("image"),"",""));}
        if(!fresh.isEmpty()){
            body.addView(host.sectionHeader("Nuevos episodios","De tus favoritos"),new LinearLayout.LayoutParams(-1,-2));LinearLayout freshRail=host.shelf(body);
            for(Anime anime:fresh){String label=host.store.newEpisodeLabel(anime.url());View card=host.portrait(anime,label.isBlank()?"Nuevo episodio":label,()->host.showDetail(anime));if(card instanceof FrameLayout)host.cards.addNewBadge((FrameLayout)card);host.addShelfCard(freshRail,card);}
        }
        host.refreshNewEpisodes();
        host.store.pruneContinueWatching();JSONArray history=host.store.history();if(history.length()>0){body.addView(host.sectionHeader("Seguir viendo",history.length()==1?"1 episodio en curso":history.length()+" episodios en curso"),new LinearLayout.LayoutParams(-1,-2));continueWatching(body,history);}
        body.addView(host.sectionHeader("Capítulos recientes","Estrenos de hoy"),new LinearLayout.LayoutParams(-1,-2));TextView loading=host.text("Consultando estrenos…",17);loading.setTextColor(TvUi.MUTED);loading.setPadding(host.dp(8),host.dp(10),host.dp(4),host.dp(10));body.addView(loading);int token=host.requestGeneration;
        host.foregroundTask=host.io.submit(()->{try{List<RecentEpisode> feed=host.recentCache.get("recent",()->List.copyOf(host.source.recent()));host.main.post(()->{if(!host.valid(token))return;host.sectionReady=true;body.removeView(loading);LinearLayout line=null;for(int n=0;n<feed.size();n++){RecentEpisode item=feed.get(n);host.store.backdrop(item.anime().url(),item.episode().image());if(n%10==0){if(n>0)body.addView(host.sectionHeader("Más capítulos recientes",""),new LinearLayout.LayoutParams(-1,-2));line=host.shelf(body);}View card=host.portrait(item.anime(),item.episode().name()+(item.published().isBlank()?"":" · "+item.published()),()->host.showDetail(item.anime()));host.addShelfCard(line,card);}if(feed.isEmpty())body.addView(host.text("La fuente no devolvió capítulos recientes.",17));host.main.post(()->host.resolvePendingEntryFocus(true));});}catch(Exception e){host.main.post(()->{if(host.valid(token)){loading.setText("No se pudieron cargar los estrenos: "+e.getMessage());body.addView(host.button("Reintentar","retry",this::home));host.main.post(()->host.resolvePendingEntryFocus(true));}});}});
    }
    void calendar(){
        LinearLayout body=host.begin("Calendario");host.title(body,"Calendario","Tu semana de anime · horario local referencial");TextView loading=host.text("Consultando horario…",17);body.addView(loading);int token=host.requestGeneration;
        host.foregroundTask=host.io.submit(()->{try{List<CalendarEntry> entries=host.calendarCache.get("calendar",()->List.copyOf(host.source.calendar()));host.main.post(()->{if(!host.valid(token))return;host.sectionReady=true;body.removeView(loading);renderCalendar(body,entries);host.main.post(()->host.resolvePendingEntryFocus(true));});}catch(Exception e){host.main.post(()->{if(host.valid(token)){loading.setText("No se pudo consultar el calendario.");body.addView(host.button("Reintentar","retry",this::calendar));host.main.post(()->host.resolvePendingEntryFocus(true));}});}});
    }
    private LinearLayout dayTab(int day,int dateNumber){
        String[] shortDays={"LUN","MAR","MIÉ","JUE","VIE","SÁB","DOM"};
        LinearLayout tab=host.column();tab.setGravity(Gravity.CENTER);tab.setPadding(host.dp(8),host.dp(8),host.dp(8),host.dp(8));
        TextView week=TvUi.text(host,shortDays[day-1],11,TvUi.MUTED);week.setLetterSpacing(.12f);week.setTypeface(null,android.graphics.Typeface.BOLD);week.setGravity(Gravity.CENTER);week.setTag("day-week");week.setPadding(0,0,0,host.dp(1));tab.addView(week);
        TextView number=TvUi.text(host,String.valueOf(dateNumber),26,TvUi.TEXT);number.setTypeface(null,android.graphics.Typeface.BOLD);number.setGravity(Gravity.CENTER);number.setTag("day-number");number.setPadding(0,0,0,0);tab.addView(number);
        return tab;
    }
    void renderCalendar(LinearLayout body,List<CalendarEntry> entries){
        List<View> daysContent=new ArrayList<>();String[] days={"Lunes","Martes","Miércoles","Jueves","Viernes","Sábado","Domingo"};
        java.time.LocalDate today=java.time.LocalDate.now();java.time.LocalDate monday=today.minusDays(today.getDayOfWeek().getValue()-1);
        TvRowsView.Rail tabsRail=new TvRowsView.Rail(host);body.addView(tabsRail,new LinearLayout.LayoutParams(-1,-2));TvRowsView.RowModel tabs=tabsRail.model;
        int screenDp=host.getResources().getDisplayMetrics().widthPixels/Math.max(1,(int)host.getResources().getDisplayMetrics().density);int available=Math.max(host.dp(460),screenDp-250);int tabWidth=Math.max(host.dp(112),Math.min(host.dp(214),(available-6*host.dp(14))/7));
        Runnable show=()->{
            for(View old:daysContent)body.removeView(old);daysContent.clear();
            List<CalendarEntry> selected=new ArrayList<>();for(CalendarEntry e:entries)if(e.day()==host.calendarDay)selected.add(e);
            TextView heading=host.text(days[host.calendarDay-1]+" · "+selected.size()+" animes",23);heading.setTypeface(null,android.graphics.Typeface.BOLD);heading.setPadding(host.dp(8),host.dp(14),host.dp(8),host.dp(8));body.addView(heading);daysContent.add(heading);
            TvRowsView.Rail rail=new TvRowsView.Rail(host);body.addView(rail);daysContent.add(rail);for(CalendarEntry e:selected)host.addShelfCard(rail.model,host.portrait(e.anime(),e.publication().isBlank()?e.label():e.publication(),()->host.showDetail(e.anime())));
            if(selected.isEmpty()){TextView empty=host.text("Sin publicaciones en este día.",16);empty.setTextColor(TvUi.MUTED);empty.setPadding(host.dp(8),host.dp(8),host.dp(4),host.dp(10));body.addView(empty);daysContent.add(empty);}
            List<CalendarEntry> upcoming=new ArrayList<>();for(CalendarEntry e:entries)if(e.day()!=host.calendarDay&&upcoming.size()<10)upcoming.add(e);
            if(!upcoming.isEmpty()){
                LinearLayout upcomingHead=host.sectionHeader("Próximos días","Resto de la semana");body.addView(upcomingHead,new LinearLayout.LayoutParams(-1,-2));daysContent.add(upcomingHead);
                TvRowsView.Rail more=new TvRowsView.Rail(host);body.addView(more);daysContent.add(more);
                for(CalendarEntry e:upcoming){String caption=days[Math.max(1,Math.min(7,e.day()))-1]+" · "+(e.publication().isBlank()?e.label():e.publication());host.addShelfCard(more.model,host.portrait(e.anime(),caption,()->host.showDetail(e.anime())));}
            }
            for(View v:tabs.items){
                boolean on=Objects.equals(v.getTag(),host.calendarDay);v.setSelected(on);TvUi.refreshFocus(v);
                View week=v.findViewWithTag("day-week"),number=v.findViewWithTag("day-number");
                if(week instanceof TextView)((TextView)week).setTextColor(on?0xFFE6F4FF:TvUi.MUTED);
                if(number instanceof TextView)((TextView)number).setTextColor(on?0xFFFFFFFF:0xFFDCE7F5);
            }
        };
        for(int n=1;n<=7;n++){final int day=n;int dateNumber=monday.plusDays(n-1).getDayOfMonth();LinearLayout tab=dayTab(day,dateNumber);tab.setTag(day);tab.setContentDescription(days[n-1]+" "+dateNumber);TvUi.focus(tab);tab.setOnClickListener(v->{host.calendarDay=day;show.run();});tabsRail.model.addView(tab,new LinearLayout.LayoutParams(tabWidth,host.dp(72)));}
        show.run();
    }
    void showFavorites(){
        host.favoriteState=host.favoritesScreenState();
        JSONArray saved=host.store.favorites();
        Map<String,Integer> counts=new HashMap<>();for(int n=0;n<saved.length();n++){JSONObject f=saved.optJSONObject(n);if(f!=null)counts.merge(f.optString("category","Por defecto"),1,Integer::sum);}
        LinearLayout body=host.begin("Favoritos");host.title(body,"Favoritos","Tu colección · "+saved.length()+(saved.length()==1?" anime guardado":" animes guardados"));LinearLayout categories=host.shelf(body);
        List<String> names=new ArrayList<>();names.add("Todos");names.addAll(host.store.categories());for(String category:names){
            LinearLayout tab=host.button(category,null,()->{host.favoriteCategory=category;host.focusFavoritesTab=true;showFavorites();});
            TextView amount=TvUi.text(host,String.valueOf(category.equals("Todos")?saved.length():counts.getOrDefault(category,0)),12,TvUi.MUTED);amount.setTypeface(null,android.graphics.Typeface.BOLD);amount.setPadding(host.dp(7),0,host.dp(3),0);amount.setGravity(Gravity.CENTER_VERTICAL);tab.addView(amount,new LinearLayout.LayoutParams(-2,-1));
            tab.setContentDescription(category);tab.setSelected(category.equals(host.favoriteCategory));TvUi.refreshFocus(tab);host.addAction(categories,tab);
        }
        host.addAction(categories,host.button("Nueva categoría","heart",()->categoryInput(null)));host.addAction(categories,host.button("Gestionar","settings",this::manageCategories));
        Map<String,String> categoryByUrl=new HashMap<>();List<Anime> items=new ArrayList<>();for(int n=0;n<saved.length();n++){JSONObject f=saved.optJSONObject(n);if(f==null)continue;String category=f.optString("category","Por defecto");categoryByUrl.put(f.optString("url"),category);if(host.favoriteCategory.equals("Todos")||category.equals(host.favoriteCategory))items.add(new Anime(f.optString("title"),f.optString("url"),f.optString("image")));}
        if(items.isEmpty()){TextView empty=host.text("Guarda un anime con el corazón para verlo aquí.",18);empty.setTextColor(TvUi.MUTED);empty.setPadding(host.dp(8),host.dp(10),host.dp(4),host.dp(10));body.addView(empty);}else favoriteGrid(body,items,categoryByUrl);
        if(host.focusFavoritesTab){host.focusFavoritesTab=false;View current=host.catalogView;host.main.post(()->{if(!host.section.equals("Favoritos")||host.catalogView!=current||!(host.catalogView instanceof TvRowsView))return;TvRowsView rows=(TvRowsView)host.catalogView;for(View item:rows.model.items)if(item instanceof TvRowsView.Rail)for(View tab:((TvRowsView.Rail)item).model.items)if(tab.isSelected()){rows.restoreFocus(tab);return;}});}
        host.main.post(()->host.resolvePendingEntryFocus(true));
    }
    private void favoriteGrid(LinearLayout body,List<Anime> items,Map<String,String> categories){
        int columns=Math.max(3,Math.min(6,(int)(host.getResources().getDisplayMetrics().widthPixels/host.getResources().getDisplayMetrics().density-104)/140));LinearLayout line=null;
        for(int n=0;n<items.size();n++){Anime anime=items.get(n);if(n%columns==0){line=host.row();body.addView(line);}View card=host.portrait(anime,categories.getOrDefault(anime.url(),""),()->host.showDetail(anime));if(card instanceof FrameLayout&&host.store.hasNewEpisode(anime.url()))host.cards.addNewBadge((FrameLayout)card);host.addCard(line,card);}
        host.pad(line,items.size(),columns);
    }
    private void categoryInput(String oldName){
        EditText field=new EditText(host);field.setSingleLine(true);if(oldName!=null)field.setText(oldName);
        new AlertDialog.Builder(host).setTitle(oldName==null?"Nueva categoría":"Renombrar categoría").setView(field).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,n)->{if(oldName==null)host.store.addCategory(field.getText().toString());else host.store.renameCategory(oldName,field.getText().toString());host.favoriteCategory="Por defecto";showFavorites();}).show();
    }
    private void manageCategories(){
        List<String> names=host.store.categories();names.remove(0);if(names.isEmpty()){categoryInput(null);return;}
        new AlertDialog.Builder(host).setTitle("Categorías").setItems(names.toArray(new String[0]),(d,n)->new AlertDialog.Builder(host).setTitle(names.get(n)).setItems(new String[]{"Renombrar","Eliminar y mover a Por defecto"},(x,k)->{if(k==0)categoryInput(names.get(n));else{host.store.deleteCategory(names.get(n));host.favoriteCategory="Por defecto";showFavorites();}}).show()).show();
    }
}
