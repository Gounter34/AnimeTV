package pe.animetv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Exports and imports favorites and progress through the system document picker. */
final class BackupController {
    static final int REQUEST_EXPORT=42,REQUEST_IMPORT=43;
    private final MainActivity host;
    BackupController(MainActivity host){this.host=host;}
    void exportBackup(){
        host.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"AnimeTV-copia.json"),REQUEST_EXPORT);
    }
    void importBackup(){
        host.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain"}),REQUEST_IMPORT);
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
            out.write(host.store.exportBackup().getBytes(StandardCharsets.UTF_8));
            host.message("Copia exportada.");
        }catch(Exception error){host.message("No se pudo exportar la copia.");}
    }
    private void read(Uri uri){
        try(InputStream in=host.getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Entrada no disponible");
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();byte[] chunk=new byte[4096];int read;while((read=in.read(chunk))>=0)buffer.write(chunk,0,read);
            String json=new String(buffer.toByteArray(),StandardCharsets.UTF_8);Store.BackupSummary summary=Store.inspectBackup(json);
            new AlertDialog.Builder(host).setTitle("Importar copia").setMessage("Se reemplazarán tus favoritos y el progreso actuales por la copia: "+summary.favorites()+" favoritos, "+summary.history()+" en Seguir viendo y "+summary.episodes()+" episodios con progreso. ¿Continuar?").setNegativeButton("Cancelar",null).setPositiveButton("Importar",(dialog,which)->{try{Store.BackupSummary applied=host.store.importBackup(json);host.afterBackupImport(applied);}catch(Exception error){host.message("No se pudo importar la copia.");}}).show();
        }catch(Exception error){host.message("El archivo no es una copia válida de AnimeTV.");}
    }
}
