package com.velocity.launcher

import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.ui.widget.buildWidgetErrorView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** W8: a widget that fails to load says so and what to do, instead of a blank box. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class WidgetErrorViewTest {

    private fun texts(label: CharSequence?): List<String> {
        val view = buildWidgetErrorView(ApplicationProvider.getApplicationContext(), label) as ViewGroup
        return (0 until view.childCount).map { (view.getChildAt(it) as TextView).text.toString() }
    }

    @Test
    fun namesTheWidgetAndTheWayOut() {
        assertEquals(
            listOf("Widget Tugas tidak bisa dimuat.", "Tahan untuk mengatur ulang atau menghapusnya."),
            texts("Tugas")
        )
    }

    @Test
    fun fallsBackWhenTheProviderHasNoLabel() {
        assertEquals("Widget ini tidak bisa dimuat.", texts(null).first())
    }
}
