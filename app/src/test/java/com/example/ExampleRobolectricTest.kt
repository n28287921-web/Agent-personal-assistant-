package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.device.AgentPermissionType
import com.example.device.PermissionInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AI Mobile Agent 2.0", appName)
    }

    @Test
    fun `application package name matches com_nasim_aimobileagent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("com.nasim.aimobileagent", context.packageName)
    }

    @Test
    fun `permission inspector returns all nine companion modules`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val items = PermissionInspector.inspectAll(context)
        assertEquals(9, items.size)
        val photoPicker = items.first { it.type == AgentPermissionType.PHOTO_PICKER }
        assertTrue(photoPicker.isGranted)
    }
}
