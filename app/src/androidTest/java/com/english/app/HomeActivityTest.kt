package com.english.app

import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.english.app.data.pronunciation.ModelVersionChecker
import com.english.app.ui.home.HomeActivity
import org.hamcrest.Matchers.anything
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeActivityTest {

    @get:Rule
    val rule = ActivityScenarioRule(HomeActivity::class.java)

    @Test
    fun home_showsTabContainer() {
        onView(withId(R.id.homeBottomNav)).check(matches(isDisplayed()))
        onView(withId(R.id.homeFragmentContainer)).check(matches(anything()))
    }

    companion object {
        /** 周检查已标记，避免网络回包弹窗遮挡底部导航；弹窗条件由 ModelVersionChecker 单测覆盖。 */
        @JvmStatic
        @BeforeClass
        fun markWeeklyModelCheckDone() {
            ModelVersionChecker.create(
                InstrumentationRegistry.getInstrumentation().targetContext,
            ).markChecked()
        }
    }
}