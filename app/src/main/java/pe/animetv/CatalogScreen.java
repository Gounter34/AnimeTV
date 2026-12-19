package pe.animetv;

import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.*;
import static pe.animetv.Models.*;

/** Catalog loading, filters, pagination and result grids. */
final class CatalogScreen {
    private final MainActivity host;
    CatalogScreen(MainActivity host){this.host=host;}
    void loadCatalog(int selectedPage){
        if(selectedPage<1)return;
        boolean navigating=host.section.equals("Catálogo")&&selectedPage!=host.page;host.page=selectedPage;
        LinearLayout body=host.begin("Catálogo");host.title(body,host.query.isEmpty()?"Encuentra tu próximo anime":"Resultados: "+host.query,"Página "+host.page+(host.filters.values().stream().anyMatch(v->!v.isEmpty())?" · filtros activos":" · todas las historias"));
        LinearLayout chips=filterChips();if(chips!=null)body.addView(chips,new LinearLayout.LayoutParams(-1,-2));
        TextView loading=host.text("Cargando catálogo…",18);loading.setTextColor(TvUi.MUTED);loading.setPadding(host.dp(8),host.dp(12),host.dp(4),host.dp(10));body.addView(loading);int token=host.requestGeneration;String capturedQuery=host.query;Map<String,String> capturedFilters=Map.copyOf(host.filters);LinearLayout pages=host.row();pages.setGravity(android.view.Gravity.CENTER);pages.setPadding(0,host.dp(10),0,host.dp(2));pages.setTag("catalog-pager");
        host.foregroundTask=host.io.submit(()->{
            try{
                List<Anime> items=catalogPage(capturedQuery,selectedPage,capturedFilters);
                host.main.post(()->{
                    if(!host.valid(token))return;host.sectionReady=true;body.removeView(loading);host.pendingCatalogFocus=navigating&&!items.isEmpty();displayGrid(body,items);body.addView(pages);
                    View previous=addPreviousPage(pages,selectedPage);
                    if(items.isEmpty()){body.addView(host.text(host.adultMode&&Sources.ids(true).isEmpty()?"A\u00fan no hay fuentes +18 instaladas.":"No hay resultados. Prueba otra búsqueda o limpia los filtros.",18));if(previous!=null)restorePageControl(previous,token);}
                });
                if(!items.isEmpty())try{
                    List<Anime> next=catalogPage(capturedQuery,selectedPage+1,capturedFilters);
                    if(CatalogPagination.hasMore(items,next))host.main.post(()->{if(host.valid(token)){View button=pageButton("Siguiente ›","next","catalog-next",()->loadCatalog(selectedPage+1));button.setFocusableInTouchMode(true);addAction(pages,button);}});
                }catch(Exception unavailable){/* Keep current page usable; never invent a next page. */}
            }catch(Exception failure){host.main.post(()->{
                if(!host.valid(token))return;loading.setText("No se pudo cargar: "+failure.getMessage());body.addView(pages);View previous=addPreviousPage(pages,selectedPage);
                body.addView(host.button("Reintentar","retry",()->loadCatalog(selectedPage)));if(previous!=null)restorePageControl(previous,token);
            });}
        });
    }
    private LinearLayout filterChips(){
        if(host.filters.isEmpty()||host.filters.values().stream().allMatch(v->v==null||v.isBlank()))return null;
        LinearLayout row=host.row();row.setGravity(android.view.Gravity.CENTER_VERTICAL);row.setPadding(host.dp(8),host.dp(6),host.dp(8),host.dp(4));
        for(var entry:new ArrayList<>(host.filters.entrySet())){
            String key=entry.getKey(),value=entry.getValue();if(value==null||value.isBlank())continue;
            String label=filterLabel(key)+": "+value;
            LinearLayout chip=host.button(label,null,()->{host.filters.remove(key);loadCatalog(1);});
            chip.setContentDescription("Quitar filtro "+label);chip.setTag("active-filter:"+key);chip.setMinimumHeight(host.dp(34));chip.setPadding(host.dp(14),host.dp(6),host.dp(14),host.dp(6));((TextView)chip.getChildAt(0)).setTextSize(13.5f);GradientDrawable bg=TvUi.background(host,0x292E8BFF,0);bg.setCornerRadius(host.dp(17));bg.setStroke(host.dp(1),0x5266CCFF);chip.setBackground(bg);
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,-2);size.rightMargin=host.dp(8);row.addView(chip,size);
        }
        LinearLayout clear=host.button("Limpiar filtros",null,()->{host.filters.clear();loadCatalog(1);});clear.setMinimumHeight(host.dp(34));clear.setPadding(host.dp(14),host.dp(6),host.dp(14),host.dp(6));((TextView)clear.getChildAt(0)).setTextSize(13.5f);clear.setTag("clear-filters");LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,-2);size.rightMargin=host.dp(4);row.addView(clear,size);
        return row;
    }
    private static String filterLabel(String key){return switch(key){case "genre","genero","genero[]"->"Género";case "type","type[]"->"Tipo";case "status"->"Estado";case "sort"->"Orden";case "year","fecha"->"Año";case "letra"->"Letra";case "categoria"->"Categoría";default->Character.toUpperCase(key.charAt(0))+key.substring(1);};}
    private LinearLayout pageButton(String caption,String icon,String tag,Runnable action){
        LinearLayout control=host.button(caption,icon,action);control.setTag(tag);control.setMinimumHeight(host.dp(40));control.setPadding(host.dp(16),host.dp(8),host.dp(16),host.dp(8));((TextView)control.getChildAt(1)).setTextSize(14.5f);return control;
    }
    private List<Anime> catalogPage(String query,int page,Map<String,String> selected)throws Exception{
        return host.catalogCache.get(query+"|"+page+"|"+new TreeMap<>(selected),()->List.copyOf(host.source.catalog(query,page,selected)));
    }
    private View addPreviousPage(LinearLayout parent,int selected){
        if(selected<=1)return null;View previous=pageButton("‹ Anterior","previous","catalog-previous",()->loadCatalog(selected-1));previous.setFocusableInTouchMode(true);addAction(parent,previous);TextView pageLabel=host.text("Página "+selected,14);pageLabel.setTextColor(TvUi.MUTED);pageLabel.setPadding(host.dp(14),host.dp(8),host.dp(14),host.dp(8));parent.addView(pageLabel,Math.min(parent.getChildCount(),parent.indexOfChild(previous)+1));return previous;
    }
    private void restorePageControl(View target,int token){host.main.post(()->{if(host.valid(token)&&host.detailView==null&&host.section.equals("Catálogo")&&host.catalogView instanceof TvRowsView)((TvRowsView)host.catalogView).restoreFocus(target);});}
    void resumePagination(){
        if(!host.section.equals("Catálogo")||!(host.catalogView instanceof TvRowsView))return;
        for(View item:((TvRowsView)host.catalogView).model.items)if("catalog-pager".equals(item.getTag())&&item instanceof LinearLayout&&item.findViewWithTag("catalog-next")==null){
            LinearLayout pages=(LinearLayout)item;int selected=host.page,token=host.requestGeneration;String searchQuery=host.query;Map<String,String> values=Map.copyOf(host.filters);
            host.foregroundTask=host.io.submit(()->{try{List<Anime> current=catalogPage(searchQuery,selected,values),next=current.isEmpty()?List.of():catalogPage(searchQuery,selected+1,values);if(CatalogPagination.hasMore(current,next))host.main.post(()->{if(host.valid(token)&&pages.findViewWithTag("catalog-next")==null){View advance=pageButton("Siguiente ›","next","catalog-next",()->loadCatalog(selected+1));advance.setFocusableInTouchMode(true);addAction(pages,advance);}});}catch(Exception unavailable){/* Keep the original cards and their focus on return. */}});return;
        }
    }
    void displayGrid(LinearLayout parent,List<Anime> items){
        if(!host.section.equals("Catálogo")||host.detailView!=null){LinearLayout shelf=host.shelf(parent);for(Anime anime:items)host.addShelfCard(shelf,host.portrait(anime,"",()->host.showDetail(anime)));return;}
        int columns=Math.max(3,Math.min(6,(int)(host.getResources().getDisplayMetrics().widthPixels/host.getResources().getDisplayMetrics().density-104)/140));LinearLayout line=null;for(int n=0;n<items.size();n++){Anime anime=items.get(n);if(n%columns==0){line=host.row();parent.addView(line);}host.addCard(line,host.portrait(anime,"",()->host.showDetail(anime)));}host.pad(line,items.size(),columns);if(host.pendingCatalogFocus)host.main.post(()->{if(host.detailView==null&&host.section.equals("Catálogo"))host.pendingCatalogFocus=!focusFirstCatalogAnime();});
    }
    View findPoster(View view){
        if(view instanceof TvUi.PosterCard)return view;
        if(view instanceof TvRowsView){for(View child:((TvRowsView)view).model.items){View found=findPoster(child);if(found!=null)return found;}}
        else if(view instanceof TvRowsView.Rail){for(View child:((TvRowsView.Rail)view).model.items){View found=findPoster(child);if(found!=null)return found;}}
        else if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int n=0;n<group.getChildCount();n++){View found=findPoster(group.getChildAt(n));if(found!=null)return found;}}
        return null;
    }
    boolean focusFirstCatalogAnime(){if(!(host.catalogView instanceof TvRowsView))return false;View first=findPoster(host.catalogView);if(first==null)return false;((TvRowsView)host.catalogView).restoreFocus(first);return true;}
    void showFilters(){
        if(host.filtersLoading||(host.filtersDialog!=null&&host.filtersDialog.isShowing()))return;host.filtersLoading=true;int token=host.requestGeneration,ticket=++host.filtersGeneration;host.filtersTask=host.controls.submit(()->{try{List<Filter> available=host.source.filters();host.main.post(()->{if(!host.valid(token)||ticket!=host.filtersGeneration)return;host.filtersLoading=false;Map<String,String> pending=new LinkedHashMap<>(host.filters);LinearLayout body=host.column();body.setPadding(host.dp(4),host.dp(4),host.dp(4),host.dp(4));Dialog drawer=TvUi.dialog(host,"Filtros",body,true);host.filtersDialog=drawer;drawer.setOnDismissListener(d->{if(host.filtersDialog==drawer)host.filtersDialog=null;});
            for(Filter f:available){int index=f.values().indexOf(pending.getOrDefault(f.key(),""));LinearLayout field=TvUi.setting(host,f.label(),index<0?"Todos":f.labels().get(index),()->{});field.setOnClickListener(v->{LinearLayout options=host.column();options.setPadding(host.dp(4),host.dp(4),host.dp(4),host.dp(4));Dialog picker=host.dialog(f.label(),options);for(int k=0;k<f.values().size();k++){final int chosen=k;dialogAction(options,f.labels().get(k),null,()->{pending.put(f.key(),f.values().get(chosen));((TextView)field.getChildAt(1)).setText(f.labels().get(chosen));picker.dismiss();});}dialogAction(options,"Cancelar","close",picker::dismiss);});LinearLayout.LayoutParams rowSize=new LinearLayout.LayoutParams(-1,-2);rowSize.bottomMargin=host.dp(8);body.addView(field,rowSize);}
            dialogAction(body,"Aplicar filtros","filter",()->{host.filters.clear();host.filters.putAll(pending);drawer.dismiss();loadCatalog(1);});dialogAction(body,"Limpiar","retry",()->{host.filters.clear();drawer.dismiss();loadCatalog(1);});dialogAction(body,"Cancelar","close",drawer::dismiss);
        });}catch(Exception e){host.main.post(()->{if(host.valid(token)&&ticket==host.filtersGeneration){host.filtersLoading=false;host.message("No se pudieron cargar los filtros.");}});}});
    }
    private void addAction(LinearLayout parent,View child){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(host.dp(4),host.dp(4),host.dp(4),host.dp(4));parent.addView(child,p);}
    private void dialogAction(LinearLayout parent,String caption,String icon,Runnable action){
        LinearLayout control=host.button(caption,icon,action);control.setGravity(android.view.Gravity.CENTER);LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2);size.topMargin=host.dp(5);size.bottomMargin=host.dp(5);parent.addView(control,size);
    }
}
