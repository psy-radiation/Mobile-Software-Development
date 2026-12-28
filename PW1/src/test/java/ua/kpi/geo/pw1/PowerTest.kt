package ua.kpi.geo.pw1

import org.junit.Assert.*
import org.junit.Test

class PowerTest {
    @Test fun powerBalance() {
        assertEquals(1896.048, power(160.0,70.0,42.0)!!, 0.001)
        assertNull(power(70.0,70.0,42.0))
        assertNull(power(160.0,70.0,0.0))
    }
}
