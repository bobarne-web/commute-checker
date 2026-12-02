package com.commutecheck.app.auto

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.SessionController
import androidx.car.app.testing.TestCarContext
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.commutecheck.app.CommuteApplication
import com.commutecheck.app.data.Place
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.data.RouteCheckResult
import com.commutecheck.app.data.Watch
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import android.os.Looper

/**
 * Builds the car templates the host asks for. A throw here is what the head
 * unit shows as "unexpected error" without a process crash.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = CommuteApplication::class)
class CommuteCarScreenTest {

    private lateinit var context: Context
    private lateinit var carContext: TestCarContext

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        carContext = TestCarContext.createCarContext(context)
    }

    @Test
    fun loadingTemplate_withNoSavedResults() {
        val screen = CommuteScreen(carContext)
        ScreenController(screen).moveToState(Lifecycle.State.CREATED)
        val template = screen.onGetTemplate()
        assertTrue(describe(template), template is ListTemplate)
        assertTrue((template as ListTemplate).isLoading)
    }

    @Test
    fun savedResults_renderAsRows() {
        val prefs = PreferencesManager(context)
        prefs.saveLastResults(
            "Home",
            listOf(
                RouteCheckResult(
                    watchId = "w",
                    destinationName = "To Work",
                    durationInTrafficText = "29 min",
                    distanceText = "18 mi",
                    summary = "I-80",
                    delayMinutes = 0,
                    isDelayed = false,
                    destinationPlaceId = "work",
                    durationInTrafficSeconds = 29 * 60L,
                    glanceLine = "there by 7:19 PM · Typical time after 3 trips from Home (1 of 3)"
                )
            )
        )
        val screen = CommuteScreen(carContext)
        ScreenController(screen).moveToState(Lifecycle.State.CREATED)
        val template = screen.onGetTemplate()
        assertTrue(describe(template), template is ListTemplate)
        assertTrue((template as ListTemplate).singleList?.items?.isNotEmpty() == true)
    }

    @Test
    fun errorResult_doesNotThrow() {
        PreferencesManager(context).saveLastResults(
            "Home",
            listOf(
                RouteCheckResult(
                    watchId = "w",
                    destinationName = "To Work",
                    durationInTrafficText = "",
                    distanceText = "",
                    summary = "",
                    delayMinutes = 0,
                    isDelayed = false,
                    error = "Directions failed"
                )
            )
        )
        val screen = CommuteScreen(carContext)
        val template = screen.onGetTemplate()
        assertTrue(describe(template), template is ListTemplate || template is MessageTemplate)
    }

    @Test
    fun noPlaces_afterCheck_showsATemplate() {
        val screen = CommuteScreen(carContext)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val template = screen.onGetTemplate()
        assertTrue(describe(template), template is ListTemplate)
        assertTrue((template as ListTemplate).singleList?.items?.isNotEmpty() == true)
    }

    @Test
    fun configuredButNoLocationPermission_doesNotThrow() {
        val prefs = PreferencesManager(context)
        prefs.upsertPlace(
            Place(id = "home", name = "Home", latitude = 37.4, longitude = -122.1, address = "1 Main")
        )
        prefs.upsertWatch(Watch(id = "w", name = "To Work", destinationPlaceId = "home"))
        val screen = CommuteScreen(carContext)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val template = screen.onGetTemplate()
        assertTrue(describe(template), template is ListTemplate || template is MessageTemplate)
    }

    @Test
    fun session_createsAScreen() {
        val session = CommuteSession()
        val controller = SessionController(session, carContext, Intent("androidx.car.app.CarAppService"))
        controller.moveToState(Lifecycle.State.CREATED)
        val template = controller.session.carContext.let {
            // The screen created by the session is the current one on the screen manager.
            carContext.getCarService(androidx.car.app.ScreenManager::class.java).top
        }
        assertNotNull(template)
        val built = template.onGetTemplate()
        assertTrue(describe(built), built is ListTemplate || built is MessageTemplate)
    }

    @Test
    fun service_resolvesHostBindIntent_andValidatorBuilds() {
        val intent = Intent("androidx.car.app.CarAppService").setPackage(context.packageName)
        val resolved = context.packageManager.resolveService(intent, PackageManager.GET_META_DATA)
        assertEquals(
            CommuteCarAppService::class.java.name,
            resolved?.serviceInfo?.name
        )
        val service = Robolectric.buildService(CommuteCarAppService::class.java).create().get()
        assertNotNull(service.createHostValidator())
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(
            manifest.contains("android:intentMatchingFlags=\"enforceIntentFilter|allowNullAction\"")
        )
        assertTrue(manifest.contains("android.intent.action.VIEW"))
    }

    private fun describe(template: androidx.car.app.model.Template): String = template.toString()
}
