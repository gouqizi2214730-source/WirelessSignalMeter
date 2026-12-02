package com.craxiom.networksurvey.ui.rootdiag

import android.app.Application
import androidx.lifecycle.ViewModelStore
import com.craxiom.networksurvey.model.CellularProtocol
import com.craxiom.networksurvey.services.controller.CellularController
import com.craxiom.networksurvey.ui.cellular.baidumap.mapSubscriptionMatches
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class SharedSimSelectionTest {
    private val dispatcher = StandardTestDispatcher()
    private val models = ViewModelStore()
    private lateinit var app: Application
    private val topology = "0:11,1:22"

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        app = RuntimeEnvironment.getApplication()
        SimSelection.init(app)
        SimSelection.set(app, 1, 11, 2, topology)
        SimSelection.updateBindings(ModemSimBindings(2, 1))
    }

    @After
    fun tearDown() {
        models.clear()
        SimSelection.set(app, 0, null, 0, "")
        SimSelection.updateBindings(null)
        Dispatchers.resetMain()
    }

    @Test
    fun changingTheSharedCardRetainsTheMappingButReplacingASimInvalidatesIt() {
        assertEquals(2, SimSelection.diagnosticSim(true))
        SimSelection.set(app, 2, 22, 2, topology)
        assertEquals(1, SimSelection.diagnosticSim(true))
        assertEquals(-1, SimSelection.diagnosticSim(false))
        SimSelection.set(app, 2, 23, 2, "0:11,1:23")
        assertEquals(-1, SimSelection.diagnosticSim(true))
    }

    private fun record(vararg fields: Pair<String, Any>) =
        DiagRecord(1, 1, JSONObject().also { data -> fields.forEach { data.put(it.first, it.second) } })

    @Test
    fun signalingAndEventsRespectAndroidSubscriptionSlotAndMappedDiagTags() {
        val selected = SimSelection.target.value
        assertTrue(record("sim" to 2).matchesSelectedSim(selected, 2))
        assertFalse(record("sim" to 1).matchesSelectedSim(selected, 2))
        assertTrue(record("subscription_id" to 11).matchesSelectedSim(selected, -1))
        assertFalse(record("subscription_id" to 22).matchesSelectedSim(selected, 2))
        assertTrue(record("sim_slot" to 0).matchesSelectedSim(selected, -1))
        assertFalse(record("sim_slot" to 1).matchesSelectedSim(selected, 2))
        assertFalse(record("sim" to 2).matchesSelectedSim(selected, -1))
        assertTrue(record("type" to "ims_event").matchesSelectedSim(selected, -1))
    }

    @Test
    fun extendedModemEventsNeverInterpretTheirSubscriptionAsAnAndroidId() {
        val selected = SimSelection.target.value
        assertTrue(record("dci_extended" to true, "subscription_id" to 2, "sim" to 2)
            .matchesSelectedSim(selected, 2))
        assertFalse(record("dci_extended" to true, "subscription_id" to 1, "sim" to 1)
            .matchesSelectedSim(selected, 2))
        assertFalse(record("dci_extended" to true, "subscription_id" to 0)
            .matchesSelectedSim(selected, 2))
        assertFalse(record("dci_extended" to true, "subscription_id" to 2, "sim" to 2)
            .matchesSelectedSim(selected, -1))
    }

    @Test
    fun mapRejectsOtherCardsAndUnscopedBatchesOnDualSim() {
        val selected = SimSelection.target.value.subscriptionId
        assertTrue(mapSubscriptionMatches(selected, 11, allowDefault = false))
        assertFalse(mapSubscriptionMatches(selected, 22, allowDefault = false))
        assertFalse(mapSubscriptionMatches(selected, CellularController.DEFAULT_SUBSCRIPTION_ID, allowDefault = false))
        assertTrue(mapSubscriptionMatches(selected, CellularController.DEFAULT_SUBSCRIPTION_ID, allowDefault = true))
    }

    @Test
    fun signalHistoryStaysWithTheCardAcrossSelectionAndModemMappingChanges() {
        val model = RootDiagViewModel(app, dispatcher).also { models.put("dual-sim", it) }
        val card1 = model.chartFor("LTE", 2)
        val card2 = model.chartFor("LTE", 1)
        card1.recordSignal(CellularProtocol.LTE, -80)
        card2.recordSignal(CellularProtocol.LTE, -110)
        SimSelection.set(app, 2, 22, 2, topology)
        assertSame(card1, model.chartFor("LTE", 2))
        assertEquals(listOf(-110), card2.history.value.samples.map { it.dbm })
        SimSelection.updateBindings(ModemSimBindings(1, 2))
        assertSame(card1, model.chartFor("LTE", 1))
        assertSame(card2, model.chartFor("LTE", 2))
        SimSelection.set(app, 2, 23, 2, "0:11,1:23")
        assertNotSame(card2, model.chartFor("LTE", 2))
    }
}
