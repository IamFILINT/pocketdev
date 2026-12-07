package dev.pocketdev

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test

class NavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchesOnChat() {
        composeRule.onNodeWithText("OpenCode").assertIsDisplayed()
        composeRule.onNodeWithText("Message OpenCode…").fetchSemanticsNode()
    }

    @Test
    fun dashboardToProjects() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasText("Projects") and isSelectable()).performClick()

        composeRule.onNodeWithText("No projects yet").assertIsDisplayed()
        composeRule.onNodeWithText("New project").assertIsDisplayed()
    }

    @Test
    fun dashboardToAgentWorkspace() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasText("Chat") and isSelectable()).performClick()

        composeRule.onNodeWithText("OpenCode").assertIsDisplayed()
        composeRule.onNodeWithText("Server stopped").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open sessions").fetchSemanticsNode()
        composeRule.onNodeWithText("Message OpenCode…").fetchSemanticsNode()
    }

    @Test
    fun dashboardToFiles() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasText("Files") and isSelectable()).performClick()

        composeRule.onNodeWithText("Project files").assertIsDisplayed()
        composeRule.onNodeWithText("New folder").fetchSemanticsNode()
        composeRule.onNodeWithText("Search files").fetchSemanticsNode()
    }

    @Test
    fun dashboardToEditor() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasText("Editor") and isSelectable()).performClick()

        composeRule.onNodeWithText("Open a text file from Files").assertIsDisplayed()
        composeRule.onNodeWithText("Save").fetchSemanticsNode()
    }

    @Test
    fun dashboardToPackages() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasTestTag("dashboard_packages")).performScrollTo().performClick()

        composeRule.onNode(hasTestTag("packages_screen")).assertIsDisplayed()
        composeRule.onNodeWithText("Search packages").fetchSemanticsNode()
    }

    @Test
    fun dashboardToGit() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasTestTag("dashboard_git")).performScrollTo().performClick()

        composeRule.onNode(hasTestTag("git_screen")).assertIsDisplayed()
        composeRule.onNodeWithText("Init repository").fetchSemanticsNode()
    }

    @Test
    fun dashboardToServers() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasTestTag("dashboard_servers")).performScrollTo().performClick()

        composeRule.onNodeWithText("Development servers").assertIsDisplayed()
        composeRule.onNodeWithText("Start server").fetchSemanticsNode()
    }

    @Test
    fun dashboardToTerminal() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasText("Terminal") and isSelectable()).performClick()

        composeRule.onNode(hasText("Working directory:", substring = true)).fetchSemanticsNode()
        composeRule.onNodeWithText("New session").fetchSemanticsNode()
        composeRule.onNodeWithText("Close session").fetchSemanticsNode()
        composeRule.onNodeWithText("Copy").fetchSemanticsNode()
    }

    @Test
    fun projectsToSettingsAndBackToDashboard() {
        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNode(hasText("Projects") and isSelectable()).performClick()
        composeRule.onNodeWithText("No projects yet").assertIsDisplayed()

        composeRule.onNode(hasText("Settings") and isSelectable()).performClick()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithText("AI provider").assertIsDisplayed()
        composeRule.onNodeWithText("Provider").fetchSemanticsNode()
        composeRule.onNodeWithText("Model").fetchSemanticsNode()

        composeRule.onNode(hasText("Dashboard") and isSelectable()).performClick()
        composeRule.onNodeWithText("AI-powered development workstation").assertIsDisplayed()
    }
}