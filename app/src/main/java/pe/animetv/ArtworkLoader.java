package pe.animetv;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.ImageView;
import java.util.*;
import java.util.concurrent.Future;

/** Poster image loading, cache reuse and neighbor prefetching for TV rails. */
final class ArtworkLoader {
    private final MainActivity host;
    ArtworkLoader(MainActivity host){this.host=host;}
    ImageView poster(String url){
        ImageView view=new ImageView(host);view.setScaleType(ImageView.ScaleType.CENTER_CROP);view.setBackground(TvUi.background(host,0xFF293348,0));view.setClipToOutline(true);host.artworkUrls.put(view,url);
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){host.artworkUrls.put(view,url);image(view,url);}public void onViewDetachedFromWindow(View v){detachArtwork(view);}});
        return view;
    }
    void clear(){
        for(Future<?> task:host.artworkTasks.values())task.cancel(true);
        host.artworkTasks.clear();host.pendingImages.clear();host.artworkKeys.clear();host.artworkUrls.clear();host.artworkLoaded.clear();host.artworkErrors.clear();
    }
    void detachArtwork(ImageView view){
        host.artworkKeys.remove(view);host.artworkLoaded.remove(view);host.artworkErrors.remove(view);Iterator<Map.Entry<String,List<ImageView>>> iterator=host.pendingImages.entrySet().iterator();
        while(iterator.hasNext()){var entry=iterator.next();entry.getValue().remove(view);if(entry.getValue().isEmpty()){Future<?> task=host.artworkTasks.remove(entry.getKey());if(task!=null)task.cancel(true);iterator.remove();}}
    }
    private static ImageView cardPosterIn(View view){
        if(view instanceof ImageView&&"card-poster".equals(view.getTag()))return (ImageView)view;
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int n=0;n<group.getChildCount();n++){ImageView found=cardPosterIn(group.getChildAt(n));if(found!=null)return found;}}
        return null;
    }
    void prefetchNeighbors(View focused,int targetWidth){
        if(focused==null||host.isDestroyed())return;TvRowsView.RowModel row=null;
        for(View current=focused;current!=null;current=current.getParent() instanceof View?(View)current.getParent():null){
            if(current instanceof androidx.recyclerview.widget.RecyclerView){ViewParent parent=current.getParent();if(parent instanceof TvRowsView.Rail){row=((TvRowsView.Rail)parent).model;break;}}
        }
        if(row==null)return;int index=row.indexContaining(focused);if(index<0)return;
        for(int offset=-2;offset<=2;offset++){if(offset==0)continue;int at=index+offset;if(at<0||at>=row.items.size())continue;ImageView poster=cardPosterIn(row.items.get(at));if(poster==null)continue;String url=host.artworkUrls.get(poster);if(url!=null&&!url.isBlank())prefetchImage(url,targetWidth);}
    }
    void prefetchImage(String url,int targetWidth){
        if(url==null||url.isBlank()||host.isDestroyed())return;String key=url+"|"+targetWidth;if(host.images.get(key)!=null||host.pendingImages.containsKey(key)||host.artworkTasks.containsKey(key))return;
        List<ImageView> targets=new ArrayList<>();host.pendingImages.put(key,targets);startArtworkLoad(key,url,targetWidth,targets);
    }
    private void startArtworkLoad(String key,String url,int targetWidth,List<ImageView> targets){
        host.artworkTasks.put(key,host.art.submit(()->{Bitmap result=null;try{
            byte[] data=ArtworkBytes.get(ArtworkHttp.client(host),ArtworkHttp.request(url));BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);o.inSampleSize=1;while(o.outWidth/(o.inSampleSize*2)>=targetWidth)o.inSampleSize*=2;o.inJustDecodeBounds=false;o.inPreferredConfig=Bitmap.Config.RGB_565;result=BitmapFactory.decodeByteArray(data,0,data.length,o);if(result!=null&&result.getWidth()<16){result.recycle();result=null;}if(result!=null)host.images.put(key,result);
        }catch(Exception ignored){}Bitmap bitmap=result;host.main.post(()->{if(host.pendingImages.get(key)!=targets)return;host.pendingImages.remove(key);host.artworkTasks.remove(key);if(host.isDestroyed())return;List<ImageView> copy=new ArrayList<>(targets);if(bitmap!=null){for(ImageView target:copy)target.postOnAnimation(()->{if(!host.isDestroyed()&&target.isAttachedToWindow()&&key.equals(host.artworkKeys.get(target)))target.setImageBitmap(bitmap);Runnable loaded=host.artworkLoaded.remove(target);if(loaded!=null)loaded.run();});}else{for(ImageView target:copy){host.artworkLoaded.remove(target);Runnable error=host.artworkErrors.remove(target);if(error!=null)error.run();}}});}));
    }
    void image(ImageView view,String url){image(view,url,host.dp(180));}
    void image(ImageView view,String url,int targetWidth){image(view,url,targetWidth,null);}
    void image(ImageView view,String url,int targetWidth,Runnable onError){image(view,url,targetWidth,onError,null);}
    void image(ImageView view,String url,int targetWidth,Runnable onError,Runnable onLoaded){
        if(url==null||url.isBlank()){if(onError!=null)onError.run();return;}
        if(host.isDestroyed())return;String key=url+"|"+targetWidth;if(!key.equals(host.artworkKeys.get(view))){detachArtwork(view);host.artworkKeys.put(view,key);}host.artworkUrls.put(view,url);if(onError!=null)host.artworkErrors.put(view,onError);if(onLoaded!=null)host.artworkLoaded.put(view,onLoaded);
        Bitmap cached=host.images.get(key);if(cached!=null){view.setImageBitmap(cached);Runnable loaded=host.artworkLoaded.remove(view);if(loaded!=null)loaded.run();return;}
        List<ImageView> waiting=host.pendingImages.get(key);if(waiting==null){waiting=new ArrayList<>();host.pendingImages.put(key,waiting);startArtworkLoad(key,url,targetWidth,waiting);}
        if(!waiting.contains(view))waiting.add(view);
    }
}
