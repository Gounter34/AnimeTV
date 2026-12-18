package pe.animetv;
import java.io.IOException;
import okhttp3.HttpUrl;
import static pe.animetv.Models.*;
/** Dotanborito VIP player exports the clear HLS manifest at /m3u8/{id} next to the /play/{id} page. */
final class VipStreams {
    private VipStreams(){}
    static String direct(String embed)throws IOException{
        HttpUrl page=HttpUrl.parse(embed);
        if(page==null||!page.isHttps()||!page.host().equals("cdn.dotanborito.net")||page.pathSegments().size()!=2||!page.pathSegments().get(0).equals("play")||!page.pathSegments().get(1).matches("[A-Za-z0-9]+"))throw new IOException("VIP: enlace de reproductor inválido");
        return "https://cdn.dotanborito.net/m3u8/"+page.pathSegments().get(1);
    }
    static Stream resolve(String embed)throws IOException{return new Stream(direct(embed),embed,"application/x-mpegURL");}
}
