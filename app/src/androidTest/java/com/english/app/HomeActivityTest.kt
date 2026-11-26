package com.english.app

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.NoMatchingViewException
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.english.app.ui.home.HomeActivity
import org.hamcrest.Matchers.anything
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeActivityTest {

    @get:Rule
    val rule = ActivityScenarioRule(HomeActivity::class.java)

    @Test
    fun home_showsTabContainer() {
        dismissWeeklyModelDialogIfShown()
        onView(withId(R.id.homeBottomNav)).check(matches(isDisplayed()))
        onView(withId(R.id.homeFragmentContainer)).check(matches(anything()))
    }

    /** 2.6.0 起首页每周检查模型版本，有网络时会异步弹出询问框，挡住底部导航。 */
    private fun dismissWeeklyModelDialogIfShown() {
        repeat(DIALOG_WAIT_ATTEMPTS) {
            try {
                onView(withText(R.string.model_version_dialog_cancel))
                    .inRoot(isDialog())
                    .perform(click())
                return
            } catch (e: NoMatchingViewException) {
                // 弹窗由网络回包触发，最多等 DIALOG_WAIT_ATTEMPTS × DIALOG_WAIT_MS。
                Thread.sleep(DIALOG_WAIT_MS)
            }
        }
    }

    private companion object {
        const val DIALOG_WAIT_ATTEMPTS = 25
        const val DIALOG_WAIT_MS = 200L
    }
}
