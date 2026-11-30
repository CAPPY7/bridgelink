package app.bridgelink.android.protocol;

import org.junit.Assert;
import org.junit.Test;

public class TransferMathTest {
    @Test
    public void speedAndTimeLeftFromByteCounts() {
        Assert.assertEquals("2.3 MB/s", TransferMath.speed(2_300_000L, 1000L));
        Assert.assertEquals("3 s left", TransferMath.left(2_300_000L, 10_000_000L, 1000L));
        Assert.assertEquals("23% · 2.3 MB/s · 3 s left", TransferMath.detail(23, "2.3 MB/s", "3 s left"));
        Assert.assertEquals("2.3 MB of 10.0 MB", TransferMath.size(2_300_000L, 10_000_000L));
        Assert.assertEquals(PageCopy.LOADING, PageCopy.sentence(true, false));
        Assert.assertEquals(PageCopy.FAILED, PageCopy.sentence(false, true));
        Assert.assertEquals("", PageCopy.sentence(false, false));
    }
}
