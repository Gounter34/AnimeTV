package pe.animetv;

import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import static pe.animetv.Models.*;

/** Settings dashboard and category options; keeps preference UI out of MainActivity. */
final class SettingsScreen {
    private final MainActivity host;
    private static final int[] AUTO_NEXT_VALUES={0,5,10,15,20,30};
    private static final String[] AUTO_NEXT_LABELS={"Desactivado","5 segundos","10 segundos","15 segundos","20 segundos","30 segundos"};
    SettingsScreen(MainActivity host){this.host=host;}
    void show(){
        LinearLayout body=host.begin("Ajustes");host.title(body,"Ajustes","Personaliza la reproducción · guardado automático");LinearLayout layout=host.row();layout.setPadding(host.dp(8),host.dp(8),host.dp(8),host.dp(8));body.addView(layout,new LinearLayout.LayoutParams(-1,host.dp(400)));
        LinearLayout categories=host.column();host.settingsTabs=categories;categories.setPadding(0,host.dp(4),0,0);layout.addView(categories,new LinearLayout.LayoutParams(host.dp(216),-1));TvRowsView options=new TvRowsView(host);GradientDrawable optionsBg=TvUi.background(host,0xCC0E141D,0x14FFFFFF);optionsBg.setCornerRadius(host.dp(22));optionsBg.setStroke(host.dp(1),0x14FFFFFF);options.setBackground(optionsBg);options.grid.setPadding(host.dp(18),host.dp(12),host.dp(18),host.dp(12));LinearLayout.LayoutParams area=new LinearLayout.LayoutParams(0,-1,1);area.leftMargin=host.dp(22);layout.addView(options,area);
        String[] names={"Reproducción","Control remoto","Fuentes","Avanzado"},icons={"play","remote","server","settings"};
        for(int n=0;n<names.length;n++){
            String category=names[n];
            LinearLayout tab=host.button(category,icons[n],()->{renderCategory(category,options.model);options.focusContent();});
            tab.setId(View.generateViewId());tab.setTag("settings-category:"+category);tab.setGravity(Gravity.CENTER_VERTICAL);tab.setMinimumHeight(host.dp(60));tab.setPadding(host.dp(14),host.dp(12),host.dp(12),host.dp(12));
            tab.setOnFocusChangeListener((v,focused)->{if(focused){host.settingsCategory=category;for(int i=0;i<categories.getChildCount();i++){View t=categories.getChildAt(i);t.setSelected(t==tab);TvUi.refreshFocus(t);}renderCategory(category,options.model);}TvUi.refreshFocus(v);});
            tab.setSelected(category.equals(host.settingsCategory));TvUi.refreshFocus(tab);tab.setOnKeyListener((v,key,event)->{if(key==KeyEvent.KEYCODE_DPAD_RIGHT&&event.getAction()==KeyEvent.ACTION_DOWN){options.focusContent();return true;}return false;});
            LinearLayout.LayoutParams spacing=new LinearLayout.LayoutParams(-1,-2);spacing.bottomMargin=host.dp(10);categories.addView(tab,spacing);
        }
        options.setOnKeyListener((v,key,event)->{if(key==KeyEvent.KEYCODE_DPAD_LEFT&&event.getAction()==KeyEvent.ACTION_DOWN){View tab=categories.findViewWithTag("settings-category:"+host.settingsCategory);if(tab!=null)tab.requestFocus();return true;}return false;});
        renderCategory(host.settingsCategory,options.model);
    }
    private LinearLayout settingWithIcon(String label,String value,String icon){
        LinearLayout field=TvUi.setting(host,label,value,()->{});TextView name=(TextView)field.getChildAt(0);field.removeView(name);
        LinearLayout caption=host.row();caption.setGravity(Gravity.CENTER_VERTICAL);caption.addView(new TvUi.Icon(host,icon),new LinearLayout.LayoutParams(host.dp(22),host.dp(22)));name.setPadding(host.dp(10),0,host.dp(6),0);name.setMaxLines(2);caption.addView(name,new LinearLayout.LayoutParams(0,-2,1));field.addView(caption,0,new LinearLayout.LayoutParams(0,-2,1));
        return field;
    }
    void renderCategory(String category,LinearLayout body){
        host.settingsCategory=category;if(host.settingsTabs!=null)for(int n=0;n<host.settingsTabs.getChildCount();n++){View tab=host.settingsTabs.getChildAt(n);tab.setSelected(("settings-category:"+category).equals(tab.getTag()));TvUi.refreshFocus(tab);}
        body.removeAllViews();TextView heading=host.text(category,24);heading.setTypeface(null,android.graphics.Typeface.BOLD);heading.setPadding(host.dp(8),host.dp(6),host.dp(8),host.dp(12));body.addView(heading);
        if(category.equals("Control remoto")){
            String[] keys={"backward","forward","opening","timeline"},labels={"Retroceder","Adelantar","Saltar canción","Salto en la barra"},icons={"rewind","forward","opening","speed"};
            for(int n=0;n<keys.length;n++){String key=keys[n],label=labels[n];LinearLayout field=settingWithIcon(label,host.store.seconds(key)+" seg",icons[n]);field.setOnClickListener(v->secondsPicker(key,label,field));body.addView(field);}
            body.addView(host.text("Saltar canción avanza el tiempo configurado; no detecta el opening.",12));
        }else if(category.equals("Fuentes")){
            if(Sources.ids(host.adultMode).isEmpty()){body.addView(host.text("A\u00fan no hay fuentes +18 instaladas.",15));}
            else{
                body.addView(host.text("Servidor predeterminado por fuente",13));
                for(String id:Sources.ids(host.adultMode)){LinearLayout field=settingWithIcon("Servidor de "+Sources.create(id,host.adultMode).name(),serverPreferenceLabel(host.store.serverDefault(id)),"server");LinearLayout caption=(LinearLayout)field.getChildAt(0);caption.removeViewAt(0);caption.addView(SourceBrand.icon(host,id,24),0);field.setOnClickListener(v->serverPreferencePicker(id,field));body.addView(field);}
            }
        }else if(category.equals("Avanzado")){
            LinearLayout texture=settingWithIcon("Salida de video alternativa",host.store.textureSurface()?"Activada":"Desactivada","thumbnail");texture.setOnClickListener(v->{host.store.textureSurface(!host.store.textureSurface());((TextView)texture.getChildAt(1)).setText(host.store.textureSurface()?"Activada":"Desactivada");});body.addView(texture);body.addView(host.text("Si escuchas audio pero no ves imagen, cambia la salida y vuelve a abrir el episodio.",13));
            LinearLayout diagnostic=settingWithIcon("Informe de reproducción","Ver diagnóstico","list");diagnostic.setOnClickListener(v->{LinearLayout report=host.column();report.addView(host.text(host.store.diagnostics().isBlank()?"Sin datos todavía.":host.store.diagnostics(),13));host.dialog("Diagnóstico",report);});body.addView(diagnostic);
            LinearLayout export=settingWithIcon("Exportar favoritos y progreso","Crear copia","list");export.setTag("backup-export-setting");export.setOnClickListener(v->host.exportBackup());body.addView(export);
            LinearLayout restore=settingWithIcon("Importar favoritos y progreso","Restaurar copia","retry");restore.setTag("backup-import-setting");restore.setOnClickListener(v->host.importBackup());body.addView(restore);
            body.addView(host.text("La copia incluye favoritos, categorías, Seguir viendo y el progreso de episodios. No incluye ajustes de reproducción ni servidores.",13));
            if(host.adultMode){LinearLayout exit=settingWithIcon("Salir del modo +18","Volver a AnimeTV","close");exit.setTag("exit-adult-mode");exit.setOnClickListener(v->host.confirmModeSwitch());body.addView(exit);}
        }else{
            LinearLayout language=settingWithIcon("Audio preferido",PlaybackLanguages.label(host.store.language()),"audio");language.setOnClickListener(v->new AlertDialog.Builder(host).setTitle("Audio preferido").setItems(new String[]{"Subtitulado","Doblado","Latino","Castellano"},(d,n)->{host.store.language(new String[]{"SUB","DUB","LAT","CAST"}[n]);((TextView)language.getChildAt(1)).setText(PlaybackLanguages.label(host.store.language()));}).show());body.addView(language);
            LinearLayout speed=settingWithIcon("Velocidad",host.store.speed()+"×","speed");speed.setOnClickListener(v->{float[] speeds={.25f,.5f,.75f,1,1.25f,1.5f,1.75f,2};String[] labels=new String[speeds.length];for(int n=0;n<speeds.length;n++)labels[n]=speeds[n]+"×";new AlertDialog.Builder(host).setTitle("Velocidad de reproducción").setItems(labels,(d,n)->{host.store.speed(speeds[n]);((TextView)speed.getChildAt(1)).setText(host.store.speed()+"×");}).show();});body.addView(speed);
            LinearLayout autoNext=settingWithIcon("Siguiente episodio automático",autoNextLabel(host.store.autoNext()),"next");autoNext.setTag("auto-next-setting");autoNext.setOnClickListener(v->autoNextPicker(autoNext));body.addView(autoNext);
            body.addView(host.text("Antes de pasar al siguiente episodio se muestra una cuenta atrás; pulsa Atrás para cancelarla. En Desactivado se pregunta al terminar.",13));
            LinearLayout clear=settingWithIcon("Limpiar Seguir viendo",host.store.history().length()==0?"Sin episodios":"Eliminar todos","close");clear.setTag("continue-clear-setting");clear.setOnClickListener(v->host.clearContinueMenu(clear));body.addView(clear);body.addView(host.text("En episodios con varios idiomas, primero podrás elegir el audio.",13));
        }
        if(host.settingsTabs!=null){View tab=host.settingsTabs.findViewWithTag("settings-category:"+category);if(tab!=null){List<View> items=body instanceof TvRowsView.RowModel?((TvRowsView.RowModel)body).items:new ArrayList<>();for(View item:items)if(item.isFocusable())item.setNextFocusLeftId(tab.getId());}}
    }
    private static String autoNextLabel(int value){return value<=0?"Desactivado":value+" seg";}
    private void autoNextPicker(LinearLayout field){
        int current=host.store.autoNext(),selected=0;for(int n=0;n<AUTO_NEXT_VALUES.length;n++)if(AUTO_NEXT_VALUES[n]==current){selected=n;break;}
        new AlertDialog.Builder(host).setTitle("Siguiente episodio automático").setSingleChoiceItems(AUTO_NEXT_LABELS,selected,(dialog,which)->{int value=AUTO_NEXT_VALUES[which];host.store.autoNext(value);((TextView)field.getChildAt(1)).setText(autoNextLabel(value));dialog.dismiss();}).show();
    }
    private String serverPreferenceLabel(String selected){return selected.equals("auto")?"Automático":selected.equals("ask")?"Elegir al reproducir":selected;}
    void serverPreferencePicker(String id,LinearLayout field){
        LinearLayout options=host.column();Dialog picker=TvUi.dialog(host,"Servidor de "+Sources.create(id,host.adultMode).name(),options,true);
        List<String> values=new ArrayList<>(List.of("auto","ask"));values.addAll(Sources.servers(id,host.adultMode));
        for(String value:values){String caption=value.equals("auto")||value.equals("ask")?serverPreferenceLabel(value):PlayerActivity.serverCaption(new Server(value,"","SUB"),id);View option=host.button(caption,null,()->{host.store.serverDefault(id,value);((TextView)field.getChildAt(1)).setText(serverPreferenceLabel(value));picker.dismiss();});LinearLayout.LayoutParams spacing=new LinearLayout.LayoutParams(-1,-2);spacing.topMargin=host.dp(4);spacing.bottomMargin=host.dp(4);options.addView(option,spacing);}
        View close=host.button("Cerrar","close",picker::dismiss);LinearLayout.LayoutParams closeSpacing=new LinearLayout.LayoutParams(-1,-2);closeSpacing.topMargin=host.dp(8);options.addView(close,closeSpacing);
    }
    private void secondsPicker(String key,String label,LinearLayout field){
        LinearLayout body=host.column();Dialog picker=host.dialog(label,body);final int[] value={host.store.seconds(key)};TextView display=host.text(value[0]+" seg",25);display.setGravity(Gravity.CENTER);body.addView(display);LinearLayout actions=host.row();body.addView(actions);host.addAction(actions,host.button("− 5",null,()->{value[0]=Math.max(1,value[0]-5);display.setText(value[0]+" seg");}));host.addAction(actions,host.button("+ 5",null,()->{value[0]=Math.min(600,value[0]+5);display.setText(value[0]+" seg");}));
        LinearLayout precise=host.row();body.addView(precise);host.addAction(precise,host.button("− 1",null,()->{value[0]=Math.max(1,value[0]-1);display.setText(value[0]+" seg");}));host.addAction(precise,host.button("+ 1",null,()->{value[0]=Math.min(600,value[0]+1);display.setText(value[0]+" seg");}));host.addAction(actions,host.button("Guardar",null,()->{host.store.seconds(key,value[0]);((TextView)field.getChildAt(1)).setText(value[0]+" seg");picker.dismiss();}));body.addView(host.button("Cancelar","close",picker::dismiss));
    }
}
