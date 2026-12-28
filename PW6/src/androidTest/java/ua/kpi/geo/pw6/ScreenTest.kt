package ua.kpi.geo.pw6

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class ScreenTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    // Порожнє поле не повинно створити запис з нульовим споживанням.
    @Test fun rejectEmpty() {
        rule.onNodeWithText("Додати").performClick()
        rule.onNodeWithText("Введіть число від 0 до 10 000").assertIsDisplayed()
    }

    @Test fun openResources() {
        rule.onNodeWithText("Ресурси").performClick()
        rule.onNodeWithText("Темна тема").assertIsDisplayed()
        rule.onNodeWithText("CPU застосунку", substring = true).performClick()
        rule.onNodeWithText("Частка часу процесу на всіх ядрах").assertIsDisplayed()
    }
}
