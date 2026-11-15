package com.english.app

import android.app.Activity
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.english.app.ui.home.HomeActivity
import com.english.app.ui.lessonlist.LessonListActivity
import com.english.app.ui.shadowing.ShadowingLessonListActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeActivityTest {

    @get:Rule
    val rule = ActivityScenarioRule(HomeActivity::class.java)

    @Test
    fun home_showsAllEntryButtons() {
        onView(withText(R.string.home_title)).check(matches(isDisplayed()))
        onView(withId(R.id.startButton)).check(matches(isDisplayed()))
        onView(withId(R.id.shadowingButton)).check(matches(isDisplayed()))
        onView(withId(R.id.libraryButton)).check(matches(isDisplayed()))
    }

    @Test
    fun home_startButton_opensLessonList() {
        onView(withId(R.id.startButton)).perform(click())
        assertTrue(awaitResumed(LessonListActivity::class.java, 5_000))
        onView(withText(R.string.lesson_list_title)).check(matches(isDisplayed()))
    }

    @Test
    fun home_shadowingButton_opensShadowingList() {
        onView(withId(R.id.shadowingButton)).perform(click())
        assertTrue(awaitResumed(ShadowingLessonListActivity::class.java, 5_000))
        onView(withText(R.string.shadowing_lesson_list_title)).check(matches(isDisplayed()))
    }

    private fun awaitResumed(target: Class<out Activity>, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            var resumed = false
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                resumed = ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(Stage.RESUMED)
                    .any { target.isInstance(it) }
            }
            if (resumed) return true
            Thread.sleep(50)
        }
        return false
    }
}
