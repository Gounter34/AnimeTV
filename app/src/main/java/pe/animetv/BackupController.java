package pe.animetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Exports and imports favorites and progress for normal mode, +18 mode or both. */
final class BackupController {
    static final int REQUEST_EXPORT=42,REQUEST_IMPORT=43;
    private final MainActivity host;
    private boolean exportNormal,exportAdult;private String exportLabel="";
    BackupController(MainActivity host){this.host=host;}
    void exportBackup(){
        new AlertDialog.Builder(host).setTitle("Exportar copia").setMessage("Elige qué modo quieres incluir en el archivo:").setItems(new String[]{"Solo modo normal","Solo modo +18","Ambos modos"},(dialog,which)->{exportNormal=which==0||which==2;exportAdult=which==1||which==2;exportLabel=which==0?"modo normal":which==1?"modo +18":"ambos modos";host.startActivityForResult(createDocument(),REQUEST_EXPORT);}).setNegativeButton("Cancelar",null).show();
    }
    void importBackup(){
        host.startActivityForResult(openDocument(),REQUEST_IMPORT);
    }
    private static Intent createDocument(){
        return new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"AnimeTV-copia.json");
    }
    private static Intent openDocument(){
        return new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain"});
    }
    boolean handleResult(int request,int result,Intent data){
        if(request!=REQUEST_EXPORT&&request!=REQUEST_IMPORT)return false;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null)return true;
        Uri uri=data.getData();
        if(request==REQUEST_EXPORT)write(uri);else read(uri);
        return true;
    }
    private void write(Uri uri){
        try(OutputStream out=host.getContentResolver().openOutputStream(uri,"wt")){
            if(out==null)throw new IOException("Salida no disponible");
            out.write(Store.backupForModes(host,exportNormal,exportAdult).getBytes(StandardCharsets.UTF_8));
            host.message("Copia exportada ("+exportLabel+").");
        }catch(Exception error){host.message("No se pudo exportar la copia.");}
    }
    private void read(Uri uri){
        try(InputStream in=host.getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Entrada no disponible");
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();byte[] chunk=new byte[4096];int read;while((read=in.read(chunk))>=0)buffer.write(chunk,0,read);
            String json=new String(buffer.toByteArray(),StandardCharsets.UTF_8);List<String> modes=Store.backupModes(json);chooseImportModes(json,modes);
        }catch(Exception error){host.message("El archivo no es una copia válida de AnimeTV.");}
    }
    private void chooseImportModes(String json,List<String> modes){
        boolean hasNormal=modes.contains("normal"),hasAdult=modes.contains("adult");List<String> labels=new ArrayList<>();List<Integer> choices=new ArrayList<>();
        if(hasNormal){labels.add("Solo modo normal");choices.add(0);}if(hasAdult){labels.add("Solo modo +18");choices.add(1);}if(hasNormal&&hasAdult){labels.add("Ambos modos");choices.add(2);}
        new AlertDialog.Builder(host).setTitle("Importar copia").setMessage("Elige qué modo quieres restaurar:").setItems(labels.toArray(new String[0]),(dialog,which)->{int choice=choices.get(which);confirmImport(json,choice==0||choice==2,choice==1||choice==2);}).setNegativeButton("Cancelar",null).show();
    }
    private void confirmImport(String json,boolean normal,boolean adult){
        try{
            Store.BackupSummary normalSummary=normal?Store.inspectBackup(json,false):null,adultSummary=adult?Store.inspectBackup(json,true):null;
            List<String> parts=new ArrayList<>();
            if(normalSummary!=null)parts.add("modo normal ("+normalSummary.favorites()+" favoritos, "+normalSummary.history()+" en Seguir viendo)");
            if(adultSummary!=null)parts.add("modo +18 ("+adultSummary.favorites()+" favoritos, "+adultSummary.history()+" en Seguir viendo)");
            new AlertDialog.Builder(host).setTitle("Confirmar importación").setMessage("Se reemplazarán tus favoritos y el progreso actuales de "+String.join(" y ",parts)+" por los de la copia. ¿Continuar?").setNegativeButton("Cancelar",null).setPositiveButton("Importar",(dialog,which)->applyImport(json,normal,adult)).show();
        }catch(Exception error){host.message("El archivo no es una copia válida de AnimeTV.");}
    }
    private void applyImport(String json,boolean normal,boolean adult){
        try{
            Store.BackupSummary normalSummary=null,adultSummary=null;List<String> parts=new ArrayList<>();
            if(normal){normalSummary=new Store(host,false,Sources.defaultId(false)).importBackup(json);parts.add("modo normal: "+normalSummary.favorites()+" favoritos");}
            if(adult){adultSummary=new Store(host,true,Sources.defaultId(true)).importBackup(json);parts.add("modo +18: "+adultSummary.favorites()+" favoritos");}
            host.afterBackupImport("Copia importada ("+String.join(", ",parts)+").");
        }catch(Exception error){host.message("No se pudo importar la copia.");}
    }
}
