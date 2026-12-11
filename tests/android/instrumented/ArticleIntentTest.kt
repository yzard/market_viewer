package info.zhuoyin.marketviewer

import android.content.*
import android.app.Instrumentation
import android.app.Activity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import org.junit.Rule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class ArticleIntentTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun headlineClickDispatchesBrowsableIntent() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val url = "https://example.com/markets"
        val article = Article("Market headline",url,"Fixture",0,null)
        val state = MarketState(snapshot = Snapshot(news = listOf(article)))
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            activity.onActivity { it.setContent { NewsScreen(it.application as MarketApplication, state, false, {}, {}) } }
            var dispatched: Intent? = null
            val monitor = object : Instrumentation.ActivityMonitor() {
                override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                    if (intent.action != Intent.ACTION_VIEW) return null
                    dispatched = intent
                    return Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null)
                }
            }
            inst.addMonitor(monitor)
            try {
                ui.onNodeWithText(article.title).performClick()
                assertEquals(url,dispatched?.dataString)
                assertTrue(dispatched?.hasCategory(Intent.CATEGORY_BROWSABLE) == true)
            } finally { inst.removeMonitor(monitor) }
        }
    }

    @Test fun articleTapLaunchesOnlyWebUrlsAndSurvivesBrowserFailure() {
        var intent: Intent? = null
        var reject = false
        val ctx = object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext.applicationContext) {
            override fun startActivity(value: Intent) {
                if (reject) throw SecurityException("Browser refused")
                intent = value
            }
        }
        assertFalse(ctx.openNews("intent://example"))
        assertFalse(ctx.openNews("javascript:example"))
        assertNull(intent)
        val url = "https://example.com/article?id=8"
        assertTrue(ctx.openNews(url))
        assertEquals(Intent.ACTION_VIEW,intent!!.action)
        assertEquals(url,intent!!.dataString)
        assertTrue(intent!!.hasCategory(Intent.CATEGORY_BROWSABLE))
        assertTrue(intent!!.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        reject = true
        assertFalse(ctx.openNews(url))
    }
}
