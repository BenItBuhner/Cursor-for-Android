package com.cursorforandroid.ui.projects

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cursorforandroid.data.api.ConnectRpcException
import com.cursorforandroid.domain.AccountModel
import com.cursorforandroid.domain.ModelChoice
import com.cursorforandroid.domain.ModelOption
import com.cursorforandroid.domain.ModelParam
import com.cursorforandroid.domain.ModelVariant
import com.cursorforandroid.domain.ProjectAppearance
import com.cursorforandroid.domain.Repository
import com.cursorforandroid.ui.home.MODEL_PICKER_TAG
import com.cursorforandroid.ui.theme.CursorTheme
import com.cursorforandroid.ui.theme.ThemeMode
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Project editor sheet: the desktop's Create Project dialog on a phone as four steps — the name, the
 * repositories (at least one, confirmed in their own picker), the icon and colour with a preview of the sidebar row,
 * the model — and Create held back, with the reason beside it, until the first two are set. The same sheet edits an
 * existing Project, whose repositories are listed but cannot be changed.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-notnight-840dpi")
class ProjectEditorSheetTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val results = mutableListOf<ProjectEditorResult>()
    private var refreshes = 0
    private var dismissals = 0

    private val repos = listOf(Repository("https://github.com/acme/billing"), Repository("https://github.com/acme/web"), Repository("https://github.com/acme/infra"))

    private val auto = ModelOption("default", "Auto")
    private val sonnet = ModelOption("claude-4.5-sonnet", "Claude 4.5 Sonnet", variants = listOf(ModelVariant("Default", emptyList(), isDefault = true), ModelVariant("High effort", listOf(ModelParam("effort", "high")), isDefault = false)))
    private val gpt = ModelOption("gpt-5.6", "GPT-5.6")
    private val catalog = listOf(auto, sonnet, gpt)
    private val suggested = ProjectAppearance("code", "blue")

    private fun show(
        target: ProjectEditorTarget,
        name: String = "",
        appearance: ProjectAppearance? = if (target is ProjectEditorTarget.Create) suggested else null,
        owned: List<String> = emptyList(),
        busy: Boolean = false,
        error: String? = null,
        loading: Boolean = false,
        models: List<ModelOption> = emptyList(),
        defaultModel: ModelChoice? = null,
        modelsUnavailable: Boolean = false,
    ) {
        compose.setContent {
            CursorTheme(mode = ThemeMode.Dark) {
                ProjectEditorSheet(
                    target = target,
                    initialName = name,
                    initialAppearance = appearance,
                    repositories = repos,
                    ownedRepoUrls = owned,
                    repositoriesLoading = loading,
                    busy = busy,
                    error = error,
                    onRefreshRepositories = { refreshes++ },
                    onConfirm = { results += it },
                    onDismiss = { dismissals++ },
                    models = models,
                    defaultModel = defaultModel,
                    modelsUnavailable = modelsUnavailable,
                )
            }
        }
        waitFor(if (target is ProjectEditorTarget.Create) "Create Project" else "Edit Project")
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForTag(tag: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun waitForTagGone(tag: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }

    private fun waitGone(text: String) = compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }

    private fun create() = compose.onNode(hasText("Create Project") and hasClickAction())

    /** A repository's row in the picker, not the step's list of confirmed ones behind it. */
    private fun waitForModelPicker() = compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag(MODEL_PICKER_TAG)).fetchSemanticsNodes().isNotEmpty() }

    private fun modelRow(name: String) = compose.onNode(hasText(name) and hasAnyAncestor(hasTestTag(MODEL_PICKER_TAG)))

    private fun choice(name: String) = compose.onNode(hasText(name) and hasAnyAncestor(hasTestTag("repo-picker-list")))

    private fun choices(name: String) = compose.onAllNodes(hasText(name) and hasAnyAncestor(hasTestTag("repo-picker-list"))).fetchSemanticsNodes()

    /** Opens the repository picker, taps [names] in order and confirms them with Done. */
    private fun confirmRepositories(vararg names: String) {
        compose.onNode(hasText("Choose repositories") and hasClickAction()).performClick()
        waitFor("Search repositories")
        names.forEach { choice(it).performClick() }
        compose.onNodeWithTag("repo-picker-done").performClick()
        waitGone("Search repositories")
    }

    @Test
    fun `Create waits for a name and a repository`() {
        show(ProjectEditorTarget.Create)
        create().assertIsNotEnabled()

        compose.onNodeWithContentDescription("Project name").performTextInput("Billing launch")
        create().assertIsNotEnabled()

        compose.onNodeWithContentDescription("Project name").performTextClearance()
        confirmRepositories("web")
        create().assertIsNotEnabled()

        // Blank is not a name.
        compose.onNodeWithContentDescription("Project name").performTextInput("   ")
        create().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Project name").performTextClearance()

        compose.onNodeWithContentDescription("Project name").performTextInput("Billing launch")
        create().assertIsEnabled()
        create().performClick()
        assertThat(results).containsExactly(ProjectEditorResult("Billing launch", suggested, listOf("https://github.com/acme/web")))
    }

    @Test
    fun `repositories are picked in their own sheet, and only Done confirms them`() {
        show(ProjectEditorTarget.Create, name = "Billing launch")

        // Picked, then cancelled: nothing is kept, and Create stays off.
        compose.onNode(hasText("Choose repositories") and hasClickAction()).performClick()
        waitFor("Search repositories")
        compose.onNodeWithText("Pick at least one").assertIsDisplayed()
        compose.onNodeWithTag("repo-picker-done").assertIsNotEnabled()
        choice("infra").performClick()
        choice("infra").assertIsSelected()
        compose.onNodeWithText("1 selected").assertIsDisplayed()
        compose.onNodeWithTag("repo-picker-done").assertIsEnabled()
        compose.onNodeWithTag("repo-picker-cancel").performClick()
        waitGone("Search repositories")
        create().assertIsNotEnabled()
        assertThat(compose.onAllNodesWithText("infra").fetchSemanticsNodes()).isEmpty()

        // Picked in order and confirmed: named on the Workspace row, and sent in that order.
        confirmRepositories("web", "billing")
        compose.onNodeWithText("web, billing").assertIsDisplayed()
        create().performClick()
        assertThat(results.single().repoUrls).containsExactly("https://github.com/acme/web", "https://github.com/acme/billing").inOrder()

        // Reopened from the Workspace row, the picker starts on what was confirmed.
        compose.onNodeWithTag("project-repos").performClick()
        waitFor("Search repositories")
        choice("web").assertIsSelected()
        choice("infra").assertIsNotSelected()
        compose.onNodeWithContentDescription("Refresh repositories").performClick()
        assertThat(refreshes).isEqualTo(1)
        compose.onNode(hasSetTextAction() and hasText("Search repositories")).performTextInput("bill")
        choice("billing").performClick()
        assertThat(choices("web")).isEmpty()
        compose.onNode(hasSetTextAction() and hasText("bill")).performTextInput("ions")
        compose.onNodeWithText("No repositories match \u201Cbillions\u201D").assertIsDisplayed()
        compose.onNodeWithTag("repo-picker-done").performClick()
        waitGone("Search repositories")
        create().performClick()
        assertThat(results.last().repoUrls).containsExactly("https://github.com/acme/web")
    }

    @Test
    fun `the look drops down from the icon, a colour keeps it open, an icon closes it, and the search finds any icon`() {
        show(ProjectEditorTarget.Create, name = "Billing launch")
        confirmRepositories("web")
        // The look is a dropdown off the icon beside the name, as on the desktop's form.
        compose.onNodeWithContentDescription("Edit project icon: Code icon in Blue").performClick()
        waitForTag(IconColorTags.PANEL)
        compose.onNodeWithContentDescription("Colour Blue").assertIsSelected()
        compose.onNodeWithContentDescription("Icon Code").assertIsSelected()

        compose.onNodeWithContentDescription("Colour Purple").performClick()
        compose.onNodeWithContentDescription("Colour Purple").assertIsSelected()
        compose.onNodeWithTag(IconColorTags.GRID).performScrollToNode(hasContentDescription("Icon Terminal"))
        compose.onNodeWithContentDescription("Icon Terminal").performClick()
        waitForTagGone(IconColorTags.PANEL)
        compose.onNodeWithContentDescription("Edit project icon: Terminal icon in Purple").assertExists()

        // Any icon, by searching.
        compose.onNodeWithContentDescription("Edit project icon: Terminal icon in Purple").performClick()
        waitForTag(IconColorTags.PANEL)
        compose.onNodeWithTag(IconColorTags.SEARCH).performTextInput("rocket")
        compose.onNodeWithContentDescription("Icon Rocket").performClick()
        waitForTagGone(IconColorTags.PANEL)
        compose.onNodeWithContentDescription("Edit project icon: Rocket icon in Purple").assertExists()

        create().performClick()
        assertThat(results.single().appearance).isEqualTo(ProjectAppearance("rocket", "purple"))
    }

    @Test
    fun `an existing Project edits its name and look, and lists its repositories as fixed`() {
        show(ProjectEditorTarget.Edit("bc-p"), name = "Meridian billing", appearance = ProjectAppearance("flag", "green"), owned = listOf("https://github.com/acme/billing"))
        compose.onNodeWithContentDescription("Preview: Flag icon in Green").assertExists()
        compose.onNodeWithContentDescription("Colour Green").assertIsSelected()
        compose.onNodeWithText("Can't be changed after a Project is created.").assertIsDisplayed()
        compose.onNodeWithText("billing").assertIsDisplayed()
        // No picker and no model on an existing Project: the name is the one text field.
        assertThat(compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes()).hasSize(1)
        assertThat(compose.onAllNodes(hasText("Change repositories")).fetchSemanticsNodes()).isEmpty()
        assertThat(compose.onAllNodes(hasText("Model")).fetchSemanticsNodes()).isEmpty()

        val save = compose.onNode(hasText("Save") and hasClickAction())
        save.assertIsNotEnabled()
        compose.onNodeWithContentDescription("Project name").performTextClearance()
        compose.onNodeWithContentDescription("Project name").performTextInput("Meridian billing v2")
        compose.onNodeWithContentDescription("Colour Brand").performScrollTo().performClick()
        save.assertIsEnabled()
        save.performClick()

        assertThat(results).containsExactly(ProjectEditorResult("Meridian billing v2", ProjectAppearance("flag", "brand"), listOf("https://github.com/acme/billing")))
    }

    @Test
    fun `a rename alone leaves the look as it is`() {
        show(ProjectEditorTarget.Edit("bc-p"), name = "Meridian billing", appearance = ProjectAppearance("flag", "green"), owned = listOf("https://github.com/acme/billing"))
        compose.onNodeWithContentDescription("Project name").performTextClearance()
        compose.onNodeWithContentDescription("Project name").performTextInput("Meridian billing v2")
        compose.onNode(hasText("Save") and hasClickAction()).performClick()
        assertThat(results.single().appearance).isNull()
    }

    /**
     * The desktop dialog's Model picker, on a phone: the row opens on the composer's default (the model this device
     * last used, else the account's newest, else Auto), the composer's own picker changes it — without Plan mode or
     * auto-PR, which a coordinator has not — and the choice goes out with the Project, Auto as the account's `default`.
     */
    @Test
    fun `the Model row opens on the composer's default and the picker changes it, Auto included`() {
        show(ProjectEditorTarget.Create, name = "Billing launch", models = catalog, defaultModel = ModelChoice(sonnet, sonnet.variants.first()))
        confirmRepositories("web")
        compose.onNodeWithTag("project-model").assertIsDisplayed()
        compose.onNodeWithText("Claude 4.5 Sonnet").assertIsDisplayed()

        compose.onNodeWithTag("project-model").performClick()
        waitForModelPicker()
        assertThat(compose.onAllNodes(hasText("Plan mode")).fetchSemanticsNodes()).isEmpty()
        assertThat(compose.onAllNodes(hasText("Auto-create PR")).fetchSemanticsNodes()).isEmpty()
        modelRow("GPT-5.6").performClick()
        create().performClick()
        assertThat(results.last().model).isEqualTo(ModelChoice(gpt, null))
        assertThat(results.last().accountModel).isEqualTo(AccountModel("gpt-5.6"))

        // Auto is a row like any other, and goes out as the desktop's `default`.
        compose.onNodeWithTag("project-model").performClick()
        waitForModelPicker()
        modelRow("Auto").performClick()
        create().performClick()
        assertThat(results.last().model?.model).isEqualTo(auto)
        assertThat(results.last().accountModel).isEqualTo(AccountModel("default"))
        assertThat(results.last().accountModel?.isAuto).isTrue()
    }

    @Test
    fun `with no model list the row says Auto and the Project is created with none named, which the account reads as Auto`() {
        show(ProjectEditorTarget.Create, name = "Billing launch")
        confirmRepositories("web")
        compose.onNodeWithText("Auto").assertIsDisplayed()
        create().performClick()
        assertThat(results.single().model).isNull()
        assertThat(results.single().accountModel).isNull()
    }

    @Test
    fun `a refusal is shown and the fields kept, in the account's words`() {
        show(ProjectEditorTarget.Edit("bc-p"), name = "Meridian billing", appearance = ProjectAppearance("flag", "green"), error = "Project creation is not available for this workspace.")
        compose.onNodeWithTag("project-editor-error").assertIsDisplayed()
        compose.onNodeWithText("Grok Build didn't save the Project").assertIsDisplayed()
        compose.onNodeWithText("Project creation is not available for this workspace.").assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsDisplayed()

        // The account's refusal, whole, with what it sent besides the words.
        assertThat(refusalText(ConnectRpcException(400, "invalid_argument", "At least one model details is required"))).isEqualTo("At least one model details is required (Grok Build: invalid_argument, HTTP 400)")
        assertThat(refusalText(ConnectRpcException(200, null, "Grok Build started no Project."))).isEqualTo("Grok Build started no Project.")
        assertThat(refusalText(IllegalStateException("This Project isn't loaded."))).isEqualTo("This Project isn't loaded.")
        assertThat(refusalText(RuntimeException())).isEqualTo("Grok Build didn't answer.")
    }

    @Test
    fun `while busy the action gives way to the spinner`() {
        show(ProjectEditorTarget.Create, busy = true)
        assertThat(compose.onAllNodes(hasText("Create")).fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun `the close button dismisses the New Project dialog`() {
        show(ProjectEditorTarget.Create, name = "Billing launch")
        compose.onNodeWithContentDescription("Close").assertIsEnabled().performClick()
        compose.runOnIdle { assertThat(dismissals).isEqualTo(1) }
    }

    @Test
    fun `while creating, the New Project dialog cannot be closed`() {
        show(ProjectEditorTarget.Create, name = "Billing launch", busy = true)
        compose.onNodeWithContentDescription("Close").assertIsNotEnabled()
        compose.onNodeWithText("Creating…").assertIsDisplayed()
        compose.runOnIdle { assertThat(dismissals).isEqualTo(0) }
    }

    @Test
    fun `a refused create keeps the dialog filled in and says why`() {
        val refusal = "Project creation is not available for this workspace."
        show(ProjectEditorTarget.Create, name = "Billing launch", error = refusal)
        compose.onNodeWithTag("project-editor-error").assertIsDisplayed()
        compose.onNodeWithText("Grok Build didn't create the Project: $refusal").assertIsDisplayed()
        compose.onNodeWithContentDescription("Project name").assertTextEquals("Billing launch")
        confirmRepositories("web")
        create().assertIsEnabled().performClick()
        assertThat(results.single().name).isEqualTo("Billing launch")
        assertThat(results.single().repoUrls).containsExactly("https://github.com/acme/web")
    }

    @Test
    fun `models that could not load say so, and the Project can still be created on Auto`() {
        show(ProjectEditorTarget.Create, name = "Billing launch", modelsUnavailable = true)
        compose.onNodeWithText(NewProjectCopy.MODELS_FAILED).assertIsDisplayed()
        compose.onNodeWithTag(NewProjectTags.RETRY_MODELS).assertIsDisplayed()
        confirmRepositories("web")
        create().performClick()
        assertThat(results.single().model).isNull()
    }

    @Test
    fun `a blank name does not count, and a long one is cut to the cap`() {
        show(ProjectEditorTarget.Create, name = "   ")
        confirmRepositories("web")
        create().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Project name").performTextClearance()
        compose.onNodeWithContentDescription("Project name").performTextInput("x".repeat(300))
        create().assertIsEnabled().performClick()
        assertThat(results.single().name.length).isLessThan(300)
    }
}
