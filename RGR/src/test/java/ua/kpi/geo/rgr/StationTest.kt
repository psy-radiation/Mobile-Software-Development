package ua.kpi.geo.rgr

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import java.io.IOException

private class MemoryDao : StationDao {
    val data = MutableStateFlow(emptyList<Reading>())
    val marks = MutableStateFlow(emptyList<Review>())
    val limit = MutableStateFlow<Settings?>(null)
    override fun readings() = data
    override fun reviews() = marks
    override fun settings() = limit
    override suspend fun insert(rows: List<Reading>) = rows.map { row ->
        if (data.value.any { it.id == row.id }) -1L else {
            data.value = listOf(row) + data.value
            data.value.size.toLong()
        }
    }
    override suspend fun setLimit(settings: Settings) { limit.value = settings }
    override suspend fun mark(review: Review) { marks.value = listOf(review) }
    override suspend fun remove(row: Reading) { data.value -= row }
}

@OptIn(ExperimentalCoroutinesApi::class)
class StationTest {
    private val dao = MemoryDao()
    private val dto = HourDto("S07", 158.0, 72.0, 43.0, 98.0)
    private var answer: () -> List<HourDto> = { listOf(dto) }
    private val repo = Repository(dao, object : Telemetry {
        override suspend fun hours() = answer()
    })
    @Before fun setup() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun stop() = Dispatchers.resetMain()

    @Test fun balance() {
        val r = example().last()
        assertEquals(15800.4, r.heat, 0.0001)
        assertEquals(1896.048, r.gross, 0.0001)
        assertEquals(1800.048, r.net, 0.0001)
    }
    @Test fun boundaries() {
        val r = example().first()
        assertFalse(r.copy(cold = r.hot).valid())
        assertFalse(r.copy(flow = 0.0).valid())
        assertFalse(r.copy(pump = Double.NaN).valid())
        assertTrue(r.copy(flow = 0.1, pump = 500.0).valid())
        assertEquals(0.1, parse(" 0,1 "), 0.0)
    }
    @Test fun equalityIsNormal() {
        val r = example().last()
        assertTrue(Dashboard(listOf(r), limit = r.net).alerts.isEmpty())
    }
    @Test fun sixHours() {
        val state = Dashboard(example())
        assertEquals(9223.2416, state.total, 0.00001)
        assertEquals(2, state.pending)
    }
    @Test fun repeatedImport() = runTest {
        assertEquals(1, repo.sync())
        assertEquals(0, repo.sync())
        assertEquals("REST", repo.dashboard.first().rows.single().origin)
    }
    @Test fun rejectWholeBatch() = runTest {
        answer = { listOf(dto, dto.copy(id="S02", flow=-1.0)) }
        assertTrue(runCatching { repo.sync() }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(dao.data.value.isEmpty())
    }
    @Test fun missingPump() = runTest {
        answer = { listOf(dto.copy(pump = null)) }
        assertTrue(runCatching { repo.sync() }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(dao.data.value.isEmpty())
    }
    @Test fun noDuplicateSeed() = runTest {
        repo.add(example())
        assertEquals(0, repo.add(example()))
    }
    @Test fun reviewIsSeparateFromPower() = runTest {
        repo.add(example())
        repo.acknowledge(example().first())
        val s = repo.dashboard.first()
        assertEquals(2, s.alerts.size)
        assertEquals(1, s.pending)
    }
    @Test fun vmFlow() = runTest {
        val vm = StationViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect() }
        vm.seed()
        runCurrent()
        assertEquals(6, vm.state.value.rows.size)
        vm.limit(1200.0)
        runCurrent()
        assertEquals(1, vm.state.value.pending)
        vm.delete(example()[3])
        runCurrent()
        assertEquals(0, vm.state.value.pending)
    }
    @Test fun vmOffline() = runTest {
        repo.add(example())
        answer = { throw IOException() }
        val vm = StationViewModel(repo)
        vm.sync()
        runCurrent()
        assertTrue(vm.message.value.contains("недоступний"))
        assertFalse(vm.busy.value)
        assertEquals(6, dao.data.value.size)
    }
    @Test fun invalidLimit() = runTest {
        val vm = StationViewModel(repo)
        vm.limit(-1.0)
        runCurrent()
        assertNull(dao.limit.value)
        assertTrue(vm.message.value.contains("Перевірте"))
    }
}
