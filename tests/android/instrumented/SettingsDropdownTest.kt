package info.zhuoyin.marketviewer

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SettingsDropdownTest {
    @get:Rule val ui = createEmptyComposeRule()

    @Test fun threeSingleRowsApplyAndPersistTheSelectedValues() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FixtureApplication
        fun stored() = runBlocking { app.store.state.first().settings }
        val original = stored()
        val dropdown = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
        fun row(title: String, value: String) = ui.onNode(dropdown and hasText(title) and hasText(value)
            and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value))
        fun select(title: String, current: String, next: String) {
            row(title, current).performClick()
            ui.onNode(hasAnyAncestor(isPopup()) and hasText(current)).assertIsSelected()
            ui.onNode(hasAnyAncestor(isPopup()) and hasText(next)).performClick()
            ui.onNode(isPopup()).assertDoesNotExist()
        }
        try {
            runBlocking { app.store.changeSettings { Settings(language = Language.English) } }
            ActivityScenario.launch(MainActivity::class.java).use {
                ui.onNodeWithContentDescription("More").performClick()
                ui.onNodeWithText("Settings").performClick()
                ui.onAllNodes(dropdown).assertCountEquals(3)
                ui.onNodeWithText("Dark").assertDoesNotExist()
                ui.onNodeWithText("简体中文").assertDoesNotExist()
                select("Widget refresh interval", "15 minutes", "Manual only")
                row("Widget refresh interval", "Manual only").assertIsDisplayed()
                select("Theme", "Follow System", "Dark")
                row("Theme", "Dark").assertIsDisplayed()
                select("Language", "English", "简体中文")
                row("语言", "简体中文").assertIsDisplayed()
                row("外观主题", "深色").assertIsDisplayed()
                assertEquals(Settings(Interval.Manual, false, Theme.Dark, Language.Chinese), stored())
                ui.onNodeWithText("浅色").assertDoesNotExist()
            }
        } finally {
            runBlocking { app.store.changeSettings { original } }
        }
    }
}
