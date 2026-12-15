package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.engine.AndroidCodeGenerator
import com.example.engine.LogicSyncEngine
import com.example.engine.RuntimeEngine
import com.example.model.ProjectTemplates
import com.example.storage.ProjectJsonSerializer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("گره‌ساز", appName)
    }

    @Test
    fun `project json serialization round trip preserves screens and blocks`() {
        val project = ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.COUNTER, "تست ذخیره")
        val json = ProjectJsonSerializer.toJsonString(project)
        val restored = ProjectJsonSerializer.fromJsonString(json)

        assertEquals(project.id, restored.id)
        assertEquals("تست ذخیره", restored.name)
        assertEquals(2, restored.screens.size)
        assertEquals(project.screens[0].logicProgram.blocks.size, restored.screens[0].logicProgram.blocks.size)
    }

    @Test
    fun `logic sync engine converts blocks to flowchart and back`() {
        val project = ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.COUNTER)
        val mainLogic = project.screens.first().logicProgram

        val syncedFlow = LogicSyncEngine.syncBlocksToFlowchart(mainLogic)
        assertTrue(syncedFlow.flowNodes.isNotEmpty())
        assertTrue(syncedFlow.flowEdges.isNotEmpty())

        val roundTripped = LogicSyncEngine.syncFlowchartToBlocks(syncedFlow)
        assertEquals(mainLogic.blocks.size, roundTripped.blocks.size)
    }

    @Test
    fun `android code generator outputs gradle manifest xml and kotlin activities`() {
        val project = ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.NOTES_DB)
        val files = AndroidCodeGenerator.generateProjectFiles(project)

        assertTrue(files.any { it.path == "app/build.gradle.kts" })
        assertTrue(files.any { it.path == "app/src/main/AndroidManifest.xml" })
        assertTrue(files.any { it.path.endsWith("NotesScreenActivity.kt") })
        assertTrue(files.any { it.path.endsWith("activity_notesscreen.xml") })
        assertFalse(files.any { it.path == ".github/workflows/build-apk.yml" })
    }

    @Test
    fun `runtime engine executes counter click logic and updates variable and view`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = RuntimeEngine(context)
        val project = ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.COUNTER)

        engine.startProject(project, project.startScreenId, this)
        delay(100)
        engine.triggerEvent(project.startScreenId, "evt_click", "btn_inc")

        val state = engine.state.value
        assertEquals("1", state.variables["count"])
        assertEquals("شمارش فعلی: 1", state.viewOverrides["txt_counter"]?.text)
        engine.stop()
    }
}
