package com.chayakorn.workoutlog.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.notification.StatusBarNotification
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RestTimerNotificationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = instrumentation.targetContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        RestTimerController.init(context)
        RestTimerController.skip()
    }

    @After
    fun tearDown() {
        RestTimerController.skip()
    }

    @Test
    fun receiverPlus_adds15SecondsToEndAtMillis() {
        RestTimerController.start(60, "Bench Press")
        val before = RestTimerController.state.value!!

        instrumentation.runOnMainSync {
            RestTimerReceiver().onReceive(
                context,
                Intent(context, RestTimerReceiver::class.java).setAction(RestTimerController.ACTION_PLUS),
            )
        }

        val after = RestTimerController.state.value
        assertNotNull(after)
        assertEquals(before.endAtMillis + 15_000L, after!!.endAtMillis)
    }

    @Test
    fun receiverMinus_subtracts15SecondsFromEndAtMillis() {
        RestTimerController.start(60, "Bench Press")
        val before = RestTimerController.state.value!!

        instrumentation.runOnMainSync {
            RestTimerReceiver().onReceive(
                context,
                Intent(context, RestTimerReceiver::class.java).setAction(RestTimerController.ACTION_MINUS),
            )
        }

        val after = RestTimerController.state.value
        assertNotNull(after)
        assertEquals(before.endAtMillis - 15_000L, after!!.endAtMillis)
    }

    @Test
    fun receiverMinus_when10SecondsRemaining_clearsState() {
        RestTimerController.start(10, "Bench Press")
        assertNotNull(RestTimerController.state.value)

        instrumentation.runOnMainSync {
            RestTimerReceiver().onReceive(
                context,
                Intent(context, RestTimerReceiver::class.java).setAction(RestTimerController.ACTION_MINUS),
            )
        }

        assertNull(RestTimerController.state.value)
    }

    @Test
    fun receiverSkip_clearsState() {
        RestTimerController.start(60, "Bench Press")
        assertNotNull(RestTimerController.state.value)

        instrumentation.runOnMainSync {
            RestTimerReceiver().onReceive(
                context,
                Intent(context, RestTimerReceiver::class.java).setAction(RestTimerController.ACTION_SKIP),
            )
        }

        assertNull(RestTimerController.state.value)
    }

    /** ระดับต่ำกว่า DEFAULT จะถูก Android ซ่อนจากหน้าล็อก */
    @Test
    fun runningChannel_showsOnLockScreenButStaysSilent() {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(RestTimerController.CHANNEL_RUNNING)

        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
        assertNull(channel.sound)
        assertEquals(false, channel.shouldVibrate())
        assertNull(manager.getNotificationChannel("rest_timer_running"))
    }

    @Test
    fun runningNotification_hasThreeActionsAndPublicVisibility() {
        RestTimerController.start(90, "Squat")

        val manager = context.getSystemService(NotificationManager::class.java)
        var active: StatusBarNotification? = null
        val deadline = System.currentTimeMillis() + 2_000L
        while (System.currentTimeMillis() < deadline) {
            active = manager.activeNotifications.firstOrNull {
                it.notification.channelId == RestTimerController.CHANNEL_RUNNING
            }
            if (active != null) break
            Thread.sleep(50)
        }

        assertNotNull(active)
        val notification = active!!.notification
        assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
        assertNotNull(notification.actions)
        assertEquals(3, notification.actions.size)
        assertEquals("−15 วิ", notification.actions[0].title.toString())
        assertEquals("+15 วิ", notification.actions[1].title.toString())
        assertEquals("ข้าม", notification.actions[2].title.toString())
    }
}
