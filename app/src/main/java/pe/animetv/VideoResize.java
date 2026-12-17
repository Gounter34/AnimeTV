package pe.animetv;
import androidx.media3.ui.AspectRatioFrameLayout;

/** Image fit for the video surface; labels and order are shared by player options and tests. */
@androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
final class VideoResize {
    static final int[] MODES={AspectRatioFrameLayout.RESIZE_MODE_FIT,AspectRatioFrameLayout.RESIZE_MODE_ZOOM,AspectRatioFrameLayout.RESIZE_MODE_FILL};
    static final String[] LABELS={"Ajustar","Recortar","Rellenar"};
    private VideoResize(){}
    static int indexOf(int mode){for(int n=0;n<MODES.length;n++)if(MODES[n]==mode)return n;return 0;}
    static int normalize(int mode){return MODES[indexOf(mode)];}
    static String label(int mode){return LABELS[indexOf(mode)];}
}
