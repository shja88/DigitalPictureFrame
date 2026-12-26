package com.just4apps.picture

import android.net.Uri
import android.view.View.MeasureSpec
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.just4apps.picture.shared.ImageItem
import com.just4apps.picture.shared.SelectableImageRecyclerViewAdapter
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoGridTest {

    // cells without a height until their image is loaded would all be created at once, which froze the screen
    @Test
    fun bigGallery_createsOnlyTheVisibleCells() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val items = List(1_000) { ImageItem(Uri.parse("content://media/external/images/media/missing$it")) }
        var cellCount = 0
        instrumentation.runOnMainSync {
            val size = MeasureSpec.makeMeasureSpec(900, MeasureSpec.EXACTLY)
            val grid = RecyclerView(instrumentation.targetContext).apply {
                layoutManager = GridLayoutManager(context, 3)
                adapter = SelectableImageRecyclerViewAdapter(items) {}
                measure(size, size)
                layout(0, 0, 900, 900)
            }
            cellCount = grid.childCount
        }
        assertEquals("3 columns of square cells in a square grid", 9, cellCount)
    }
}
