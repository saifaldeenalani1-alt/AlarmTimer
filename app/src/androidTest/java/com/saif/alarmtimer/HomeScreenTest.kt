package com.saif.alarmtimer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.saif.alarmtimer.data.Alarm
import com.saif.alarmtimer.data.AppData
import com.saif.alarmtimer.data.AutoTimerRule
import com.saif.alarmtimer.ui.components.AutoTimerRuleDialog
import com.saif.alarmtimer.ui.screens.HomeScreen
import com.saif.alarmtimer.ui.theme.AlarmTimerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

/**
 * Instrumented tests for the two screens that are cheap to render in isolation.
 * They run on a device/emulator through `connectedDebugAndroidTest`.
 */
class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun emptyDataShowsTheNoAlarmPlaceholder() {
        composeRule.setContent {
            AlarmTimerTheme { HomeScreen(AppData()) }
        }

        composeRule.onNodeWithText(context.getString(R.string.next_alarm))
            .assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.no_next_alarm))
            .assertIsDisplayed()
    }

    @Test
    fun enabledAlarmIsSurfacedOnTheHomeScreen() {
        val inTwoHours = LocalDateTime.now().plusHours(2)
        val alarm = Alarm(
            hour = inTwoHours.hour,
            minute = inTwoHours.minute,
            label = "استيقاظ",
            enabled = true,
            repeatDays = emptyList()
        )

        composeRule.setContent {
            AlarmTimerTheme { HomeScreen(AppData(alarms = listOf(alarm))) }
        }

        composeRule.onNodeWithText("استيقاظ").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.no_next_alarm))
            .assertDoesNotExist()
    }

    @Test
    fun autoTimerDialogKeepsSaveDisabledUntilTheRuleIsUsable() {
        composeRule.setContent {
            AlarmTimerTheme {
                AutoTimerRuleDialog(
                    initial = null,
                    defaultMinutes = 5,
                    defaultSeconds = 0,
                    onDismiss = {},
                    onSave = { assertNotNull(it) }
                )
            }
        }

        val saveLabel = context.getString(R.string.action_save)
        composeRule.onNodeWithText(saveLabel).assertIsNotEnabled()
        composeRule.onNodeWithText(context.getString(R.string.auto_timer_rule_validation))
            .assertIsDisplayed()

        composeRule.onNodeWithText(context.getString(R.string.auto_timer_keywords))
            .performTextInput("arrived")

        composeRule.onNodeWithText(saveLabel).assertIsEnabled()
    }

    @Test
    fun autoTimerDialogSavesTrimmedValues() {
        var saved: AutoTimerRule? = null
        composeRule.setContent {
            AlarmTimerTheme {
                AutoTimerRuleDialog(
                    initial = null,
                    defaultMinutes = 5,
                    defaultSeconds = 0,
                    onDismiss = {},
                    onSave = { saved = it }
                )
            }
        }

        composeRule.onNodeWithText(context.getString(R.string.auto_timer_keywords))
            .performTextInput("  arrived , ready  ")
        composeRule.onNodeWithText(context.getString(R.string.action_save)).performClick()

        val rule = saved
        assertNotNull(rule)
        assertEquals(listOf("arrived", "ready"), rule!!.keywords)
        assertEquals(5, rule.durationMinutes)
    }
}
