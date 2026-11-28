package com.commutecheck.app.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.commutecheck.app.CommuteApplication
import com.commutecheck.app.data.Place
import com.commutecheck.app.data.PreferencesManager
import com.commutecheck.app.data.Watch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
/**
 * Launches the phone activities the way the system does: the Activity
 * constructor runs before the base context is attached. Touching
 * SharedPreferences in a field initializer crashes that constructor.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = CommuteApplication::class)
class ActivityLaunchTest {

    @Test
    fun mainActivity_withoutSetup_doesNotCrash_andOpensSetup() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create()
        val activity = controller.get()
        assertTrue(activity.isFinishing)
        val next = org.robolectric.Shadows.shadowOf(activity).nextStartedActivity
        assertEquals(SetupActivity::class.java.name, next?.component?.className)
    }

    @Test
    fun mainActivity_withSetup_doesNotCrash() {
        saveCompletedSetup()
        val activity = Robolectric.buildActivity(MainActivity::class.java)
            .create()
            .start()
            .resume()
            .get()
        assertFalse(activity.isFinishing)
        assertTrue(activity.window.decorView.width >= 0)
    }

    @Test
    fun setupActivity_withoutSetup_doesNotCrash() {
        val activity = Robolectric.buildActivity(SetupActivity::class.java)
            .create()
            .start()
            .resume()
            .get()
        assertFalse(activity.isFinishing)
    }

    @Test
    fun setupActivity_withSetup_finishesWithoutCrashing() {
        saveCompletedSetup()
        val activity = Robolectric.buildActivity(SetupActivity::class.java).create().get()
        assertTrue(activity.isFinishing)
    }

    private fun saveCompletedSetup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PreferencesManager(context)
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
