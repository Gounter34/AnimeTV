package pe.animetv;
import java.io.IOException;import java.util.*;
import okhttp3.*;import org.json.*;
import static pe.animetv.Models.*;
/** Generic Plyr/HLS embed used by 123AV and its rotating mirror domains. */
final class T4EmbedStreams {
    private T4EmbedStreams(){}
    static String streamUrl(String embed)throws IOException{
        HttpUrl page=HttpUrl.parse(embed);if(page==null||!page.isHttps()||page.pathSegments().size()!=2||!page.pathSegments().get(0).equals("e"))throw new IOException("123AV: enlace de reproductor inválido");
        String id=page.pathSegments().get(1);if(!id.matches("[A-Za-z0-9_]+"))throw new IOException("123AV: identificador inválido");
        HttpUrl.Builder url=page.newBuilder().encodedPath("/stream").query(null).fragment(null);
        for(String name:page.queryParameterNames())if(!name.equals("id"))for(String value:page.queryParameterValues(name))url.addQueryParameter(name,value);
        url.addQueryParameter("id",id);return url.build().toString();
    }
    static Stream parse(String body,String embed)throws IOException{
        try{JSONObject root=new JSONObject(body),media=root.optJSONObject("media");String value=media==null?"":media.optString("stream","").trim();if(value.startsWith("//"))value="https:"+value;
            HttpUrl stream=HttpUrl.parse(value);if(stream==null||!stream.isHttps())throw new IOException("123AV: stream inválido");
            return new Stream(stream.toString(),embed,stream.encodedPath().endsWith(".m3u8")||value.contains(".m3u8")?"application/x-mpegURL":"video/mp4");
        }catch(JSONException malformed){throw new IOException("123AV: respuesta de reproducción inválida",malformed);}
    }
    static Stream resolve(String embed)throws Exception{
        Request request=new Request.Builder().url(streamUrl(embed)).header("User-Agent",SourceNetwork.USER_AGENT).header("Referer",embed).header("Accept","application/json").build();
        return parse(SourceHttp.get(SourceNetwork.HTTP,request,"123AV: "),embed);
    }
}
