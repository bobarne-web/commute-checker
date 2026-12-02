package com.commutecheck.app.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.commutecheck.app.CommuteApplication
import com.commutecheck.app.data.Place
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.data.Watch
import com.commutecheck.app.domain.CarEpisode
import com.commutecheck.app.domain.CommuteTrigger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = CommuteApplication::class)
class CarConnectionWorkerTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun applicationOnCreate_doesNotCrash() {
        val app = ApplicationProvider.getApplicationContext<CommuteApplication>()
        assertNotNull(app)
    }

    @Test
    fun schedule_doesNotThrowWhenWorkManagerIsNotInitialized() {
        WorkScheduling.tryRun("test") {
            throw IllegalStateException("WorkManager is not initialized properly")
        }
        CarConnectionPeriodicWorker.schedule(context)
    }

    @Test
    fun watchWorker_skipsWhenDisabled() = runBlocking {
        configure()
        PreferencesManager(context).setAppEnabled(false)
        val worker = TestListenableWorkerBuilder<CarConnectionWatchWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertEquals(0L, PreferencesManager(context).getLastTriggerTime())
    }

    @Test
    fun watchWorker_skipsWhenNotConfigured() = runBlocking {
        PreferencesManager(context).setAppEnabled(true)
        val worker = TestListenableWorkerBuilder<CarConnectionWatchWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertEquals(0L, PreferencesManager(context).getLastTriggerTime())
    }

    @Test
    fun wiredCarCheck_marksEpisodeSeen_soPeriodicDoesNotFireAgain() {
        configure()
        val prefs = PreferencesManager(context)
        CommuteTrigger.requestCheck(context, CommuteTrigger.REASON_CAR_CONNECTION)
        assertTrue(prefs.wasCarConnected())
        val firedAt = prefs.getLastTriggerTime()
        assertTrue(firedAt > 0L)

        CommuteTrigger.requestCheck(context, CommuteTrigger.REASON_CAR_CONNECTION)
        assertEquals(firedAt, prefs.getLastTriggerTime())
        assertFalse(
            CarEpisode.shouldFirePeriodic(
                connected = true,
                previouslySeen = prefs.wasCarConnected(),
                enabled = true,
                configured = true
            )
        )
    }

    @Test
    fun periodicWorker_doesNotCheckWhenAlreadySeen() = runBlocking {
        configure()
        val prefs = PreferencesManager(context)
        prefs.setCarSeenConnected(true)
        val worker = TestListenableWorkerBuilder<CarConnectionPeriodicWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertEquals(0L, prefs.getLastTriggerTime())
    }

    private fun configure() {
        val prefs = PreferencesManager(context)
        prefs.setAppEnabled(true)
        prefs.upsertPlace(
            Place(
                id = "home",
                name = "Home",
                latitude = 37.4,
                longitude = -122.1,
                address = "1 Main St"
            )
        )
        prefs.upsertWatch(
            Watch(
                id = "to-work",
                name = "To Work",
                destinationPlaceId = "home"
            )
        )
    }
}
