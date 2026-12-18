package pe.animetv;
import android.view.*;
import android.widget.*;
import java.util.*;
import static pe.animetv.Models.*;

/** Episode toolbar, collapsible ranges for long series and the compact/gallery lists. */
final class EpisodeBrowser {
    final MainActivity host;final LinearLayout panel;final Detail detail;final List<View> episodeRows=new ArrayList<>();
    boolean descending=true,compact;int group;View anchor;LinearLayout order,mode;TvRowsView.Rail ranges;
    EpisodeBrowser(MainActivity host,LinearLayout panel,Detail detail){this.host=host;this.panel=panel;this.detail=detail;this.compact=host.store.episodeList();}
    void create(){
        LinearLayout toolbar=host.row();toolbar.setTag("episode-toolbar");toolbar.setPadding(0,0,0,host.dp(12));toolbar.setGravity(Gravity.CENTER_VERTICAL);TextView label=host.text("Capítulos · "+detail.episodes().size(),24);label.setTypeface(null,android.graphics.Typeface.BOLD);label.setPadding(host.dp(2),host.dp(4),host.dp(4),host.dp(4));toolbar.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        if(detail.episodes().isEmpty()){panel.addView(toolbar);return;}
        if(detail.episodes().size()>100)group=EpisodeWindow.groups(detail.episodes().size())-1;
        order=host.button("","ascending",()->{descending=!descending;group=descending?EpisodeWindow.groups(detail.episodes().size())-1:0;updateToolbar();renderRanges();renderEpisodes();});toolbar.addView(order);LinearLayout.LayoutParams modeSize=new LinearLayout.LayoutParams(-2,-2);modeSize.leftMargin=host.dp(8);
        mode=host.button("",compact?"thumbnail":"list",()->{compact=!compact;host.store.episodeList(compact);updateToolbar();renderEpisodes();});toolbar.addView(mode,modeSize);updateToolbar();panel.addView(toolbar);anchor=toolbar;
        if(detail.episodes().size()>100){ranges=new TvRowsView.Rail(host);panel.addView(ranges);anchor=ranges;renderRanges();}
        renderEpisodes();
    }
    void updateToolbar(){
        order.removeAllViews();order.setPadding(host.dp(11),host.dp(11),host.dp(11),host.dp(11));order.setMinimumWidth(host.dp(46));order.setMinimumHeight(host.dp(46));order.setGravity(Gravity.CENTER);order.addView(new TvUi.Icon(host,descending?"descending":"ascending"),new LinearLayout.LayoutParams(host.dp(22),host.dp(22)));order.setContentDescription(descending?"Orden descendente; cambiar a ascendente":"Orden ascendente; cambiar a descendente");
        mode.removeAllViews();mode.setPadding(host.dp(11),host.dp(11),host.dp(11),host.dp(11));mode.setMinimumWidth(host.dp(46));mode.setMinimumHeight(host.dp(46));mode.setGravity(Gravity.CENTER);mode.addView(new TvUi.Icon(host,compact?"thumbnail":"list"),new LinearLayout.LayoutParams(host.dp(22),host.dp(22)));mode.setContentDescription(compact?"Mostrar miniaturas":"Mostrar lista compacta");
    }
    void renderRanges(){
        if(ranges==null)return;ranges.model.removeAllViews();int count=EpisodeWindow.groups(detail.episodes().size());
        for(int n=0;n<count;n++){final int selected=descending?count-1-n:n;View control=host.button(EpisodeWindow.label(detail.episodes().size(),selected),null,()->{group=group==selected?-1:selected;markRange();renderEpisodes();});control.setTag(selected);control.setContentDescription("Bloque de capítulos "+EpisodeWindow.label(detail.episodes().size(),selected));control.setMinimumHeight(host.dp(36));control.setPadding(host.dp(12),host.dp(6),host.dp(12),host.dp(6));ranges.model.addView(control,new LinearLayout.LayoutParams(host.dp(92),host.dp(36)));}
        markRange();
    }
    void markRange(){
        if(ranges==null)return;for(View v:ranges.model.items){boolean selected=Objects.equals(v.getTag(),group);v.setSelected(selected);TextView caption=(TextView)((LinearLayout)v).getChildAt(0);caption.setText(EpisodeWindow.label(detail.episodes().size(),(Integer)v.getTag()));caption.setTextColor(selected?TvUi.TEXT:TvUi.MUTED);TvUi.refreshFocus(v);v.setContentDescription((selected?"Contraer bloque ":"Expandir bloque ")+EpisodeWindow.label(detail.episodes().size(),(Integer)v.getTag()));}
    }
    View.OnKeyListener compactNavigation(View item){return (v,key,event)->{if(event.getAction()!=KeyEvent.ACTION_DOWN||(key!=KeyEvent.KEYCODE_DPAD_DOWN&&key!=KeyEvent.KEYCODE_DPAD_UP))return false;int target=episodeRows.indexOf(item)+(key==KeyEvent.KEYCODE_DPAD_DOWN?1:-1);if(target<0||target>=episodeRows.size())return false;View next=episodeRows.get(target);if(panel instanceof TvRowsView.RowModel&&((TvRowsView.RowModel)panel).grid.getParent() instanceof TvRowsView)((TvRowsView)((TvRowsView.RowModel)panel).grid.getParent()).restoreFocus(next);else next.requestFocus();return true;};}
    void renderEpisodes(){
        for(View old:episodeRows)panel.removeView(old);episodeRows.clear();
        int insert=panel instanceof TvRowsView.RowModel?((TvRowsView.RowModel)panel).items.indexOf(anchor)+1:panel.indexOfChild(anchor)+1;
        if(group<0)return;List<Integer> indices=EpisodeWindow.indices(detail.episodes().size(),group,descending);LinearLayout line=null;
        for(int n=0;n<indices.size();n++){
            final int index=indices.get(n);Episode episode=detail.episodes().get(index);
            if(compact){LinearLayout item=host.compactEpisode(episode,()->host.play(detail,index));item.setTag("episode-row");episodeRows.add(item);LongOk.bind(item,held->host.episodeMenu(detail,index,item,held),compactNavigation(item));LinearLayout.LayoutParams compactSize=new LinearLayout.LayoutParams(-1,host.dp(44));compactSize.bottomMargin=host.dp(8);panel.addView(item,insert++,compactSize);continue;}
            if(n%4==0){line=host.row();line.setTag("episode-row");episodeRows.add(line);panel.addView(line,insert++,new LinearLayout.LayoutParams(-1,-2));}
            long position=host.store.position(episode.url());FrameLayout episodeCard=(FrameLayout)host.landscape(episode.name(),position>0?"Continuar · "+position/60000+" min":"",episode.image().isBlank()?detail.anime().image():episode.image(),()->host.play(detail,index));host.addProgress(episodeCard,episode.url());LongOk.bind(episodeCard,held->host.episodeMenu(detail,index,episodeCard,held));host.addCard(line,episodeCard);
        }
        host.pad(line,indices.size(),4);
    }
}
