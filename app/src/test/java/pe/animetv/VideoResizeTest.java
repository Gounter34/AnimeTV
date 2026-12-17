package pe.animetv;
import org.junit.Test;
import static org.junit.Assert.*;
import static androidx.media3.ui.AspectRatioFrameLayout.*;

public class VideoResizeTest {
    @Test public void knownModesMapToLabelsInPickerOrder(){
        assertEquals("Ajustar",VideoResize.label(RESIZE_MODE_FIT));
        assertEquals("Recortar",VideoResize.label(RESIZE_MODE_ZOOM));
        assertEquals("Rellenar",VideoResize.label(RESIZE_MODE_FILL));
        assertEquals(0,VideoResize.indexOf(RESIZE_MODE_FIT));
        assertEquals(1,VideoResize.indexOf(RESIZE_MODE_ZOOM));
        assertEquals(2,VideoResize.indexOf(RESIZE_MODE_FILL));
    }
    @Test public void unknownStoredModeFallsBackToFit(){
        assertEquals(RESIZE_MODE_FIT,VideoResize.normalize(RESIZE_MODE_FIXED_WIDTH));
        assertEquals(RESIZE_MODE_FIT,VideoResize.normalize(-99));
        assertEquals("Ajustar",VideoResize.label(-99));
        assertEquals(RESIZE_MODE_ZOOM,VideoResize.normalize(RESIZE_MODE_ZOOM));
    }
}
