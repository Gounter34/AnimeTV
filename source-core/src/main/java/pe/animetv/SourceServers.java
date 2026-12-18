package pe.animetv;
/** Stable default ordering shared by adapters; playback decisions remain in the app. */
public final class SourceServers {
    private SourceServers(){}
    public static int rank(String name){return switch(name.toLowerCase(java.util.Locale.ROOT)){case "voe","vip"->0;case "byse","yourupload"->1;case "mp4upload"->2;case "mega"->4;default->3;};}
    /** Per-source automatic playback order from live reliability audits; unmatched servers keep the generic order. */
    public static int rank(String source,String name){
        String s=name==null?"":name.toLowerCase(java.util.Locale.ROOT),id=source==null?"":source;
        int preferred=switch(id){
            case "animeav1"->switch(s){case "voe"->0;case "byse"->1;case "mp4upload"->2;case "hls"->3;default->-1;};
            case "tioanime"->switch(s){case "mega"->0;case "yourupload"->1;case "voe"->2;default->-1;};
            case "latanime"->switch(s){case "mp4upload"->0;case "filemoon"->1;case "mega"->2;case "dsvplay"->3;case "mixdrop"->4;case "voe"->5;case "byse"->6;default->-1;};
            case "jkanime"->switch(s){case "voe"->0;case "filemoon"->1;case "desu"->2;case "magi"->3;case "mega"->4;case "mp4upload"->5;case "mixdrop"->6;case "streamwish"->7;case "doodstream"->8;default->-1;};
            case "animelatinohd"->switch(s){case "delta"->0;case "epsilon"->1;default->-1;};
            case "hentaila"->switch(s){case "vip"->0;case "voe"->1;case "mp4upload"->2;case "mega"->3;case "streamwish"->4;case "yourupload"->5;default->-1;};
            case "hentaijk"->switch(s){case "voe"->0;case "filemoon"->1;case "mp4upload"->2;case "mixdrop"->3;case "streamwish"->4;case "mega"->5;default->-1;};
            case "hentaitk"->switch(s){case "byse"->0;case "doodstream"->1;default->-1;};
            case "123av"->s.equals("123av")?0:-1;
            default->-1;
        };
        return preferred>=0?preferred:100+rank(name);
    }
}
