package pe.animetv;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class StreamwishRoutingTest {
    @Test public void rotatorHostsFanOutToPublishedMirrorsKeepingPathAndQuery(){
        List<String> targets=JkStreams.targets("https://hgcloud.to/e/0piw00nachx1?foo=1");
        assertEquals("https://hgcloud.to/e/0piw00nachx1?foo=1",targets.get(0));
        assertEquals(1+JkStreams.MIRRORS.size(),targets.size());
        assertTrue(targets.contains("https://vibuxer.com/e/0piw00nachx1?foo=1"));
        assertTrue(targets.contains("https://hanerix.com/e/0piw00nachx1?foo=1"));
        assertTrue(targets.contains("https://audinifer.com/e/0piw00nachx1?foo=1"));
        assertTrue(targets.stream().allMatch(t->t.startsWith("https://")&&t.endsWith("/e/0piw00nachx1?foo=1")));
    }
    @Test public void rotatorSiblingsAndWwwAreCovered(){
        assertEquals(1+JkStreams.MIRRORS.size(),JkStreams.targets("https://www.hglink.to/e/abc").size());
        assertEquals(1+JkStreams.MIRRORS.size(),JkStreams.targets("https://dhcplay.com/e/abc").size());
    }
    @Test public void directHostsAndInsecureLinksAreNotRewritten(){
        assertEquals(List.of("https://flaswish.com/e/test"),JkStreams.targets("https://flaswish.com/e/test"));
        assertEquals(List.of("http://hgcloud.to/e/x"),JkStreams.targets("http://hgcloud.to/e/x"));
    }
}
