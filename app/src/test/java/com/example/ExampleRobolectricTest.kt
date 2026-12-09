package com.example

import android.Manifest
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.browser.GameUrlPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name and permissions match requirements`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Dreadwater", context.getString(R.string.app_name))

        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES,
        )
        val permissions = packageInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(permissions.contains(Manifest.permission.INTERNET))
        assertTrue(permissions.contains(Manifest.permission.VIBRATE))

        val mainActivity = packageInfo.activities?.firstOrNull {
            it.name == MainActivity::class.java.name
        }
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, mainActivity?.screenOrientation)
    }

    @Test
    fun `url policy exclusively allows Dreadwater target`() {
        assertTrue(GameUrlPolicy.isAllowedNavigation(Uri.parse("https://dxgames.github.io/DREADWATER/")))
        assertTrue(GameUrlPolicy.isAllowedNavigation(Uri.parse("https://dxgames.github.io/DREADWATER")))
        assertTrue(GameUrlPolicy.isAllowedNavigation(Uri.parse("https://dxgames.github.io/DREADWATER/index.html")))
        assertFalse(GameUrlPolicy.isAllowedNavigation(Uri.parse("http://dxgames.github.io/DREADWATER/")))
        assertFalse(GameUrlPolicy.isAllowedNavigation(Uri.parse("https://dxgames.github.io/othergame")))
        assertFalse(GameUrlPolicy.isAllowedNavigation(Uri.parse("https://github.com/dxgames/DREADWATER")))
        assertFalse(GameUrlPolicy.isAllowedNavigation(Uri.parse("https://example.com/")))
    }
}
