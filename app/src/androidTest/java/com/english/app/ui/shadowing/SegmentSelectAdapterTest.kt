package com.english.app.ui.shadowing

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SegmentSelectAdapterTest {

    @Test
    fun submit_fiftyItems_keepsAllRowsAndSelection() {
        val adapter = SegmentSelectAdapter {}
        val items = (0 until 50).map {
            SegmentUi(
                index = it,
                text = "segment-$it",
                status = if (it % 2 == 0) SegmentStatus.COMPLETED else SegmentStatus.INCOMPLETE,
            )
        }

        adapter.submit(items, selectedIndex = 12)

        assertEquals(50, adapter.itemCount)
        assertEquals(0, items.first().index)
        assertEquals(49, items.last().index)
        assertEquals(12, adapter.selectedIndex)
    }
}
