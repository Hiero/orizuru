package hiero.orizuru

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseTest {
    @Test fun cpuPercentFromTwoSamples() {
        val a = Parse.cpu("cpu  100 0 100 800 0 0 0 0 0 0")
        val b = Parse.cpu("cpu  130 0 120 850 0 0 0 0 0 0")
        assertEquals(50, Parse.cpuPercent(a, b))
    }

    @Test fun waitingForStorageIsNotBusy() {
        assertEquals(Parse.CpuTimes(20, 100), Parse.cpu("cpu 10 0 10 50 30 0 0 0 0 0"))
    }

    @Test fun cpuIsUnknownWithoutTwoGoodSamples() {
        val a = Parse.cpu("cpu 100 0 100 800 0 0 0 0 0 0")
        assertNull(Parse.cpuPercent(null, a))
        assertNull(Parse.cpuPercent(a, a))
        assertNull(Parse.cpu(null))
        assertNull(Parse.cpu("cpu0 1 2 3 4 5 6 7 8"))
        assertNull(Parse.cpu("cpu 1 2"))
    }

    @Test fun gpu() {
        assertEquals(37, Parse.gpuPercent("37 %"))
        assertEquals(0, Parse.gpuPercent("0 %\n"))
        assertNull(Parse.gpuPercent(null))
        assertNull(Parse.gpuPercent("Permission denied"))
    }

    @Test fun temperature() {
        assertEquals(36, Parse.degrees("36500"))
        assertNull(Parse.degrees("0"))
        assertNull(Parse.degrees(null))
    }
}
