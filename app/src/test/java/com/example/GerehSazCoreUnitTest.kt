package com.example

import com.example.engine.AndroidCodeGenerator
import com.example.engine.LogicSyncEngine
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class GerehSazCoreUnitTest {

    @Test
    fun `block catalog covers all 10 categories`() {
        val categories = BlockCatalog.allBlocks.map { it.category }.toSet()
        assertEquals(BlockCategory.entries.toSet(), categories)
        assertTrue(BlockCatalog.allBlocks.size >= 40)
    }

    @Test
    fun `logic sync engine converts blocks to flowchart and back without losing nodes`() {
        val project = ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.COUNTER)
        val mainLogic = project.screens.first().logicProgram

        val syncedFlow = LogicSyncEngine.syncBlocksToFlowchart(mainLogic)
        assertTrue(syncedFlow.flowNodes.isNotEmpty())
        assertTrue(syncedFlow.flowEdges.isNotEmpty())

        val roundTripped = LogicSyncEngine.syncFlowchartToBlocks(syncedFlow)
        assertEquals(mainLogic.blocks.size, roundTripped.blocks.size)

        val issues = LogicSyncEngine.validateFlowchart(syncedFlow)
        assertTrue(issues.none { it.severityError })
    }

    @Test
    fun `flowchart auto layout produces valid non-negative coordinates`() {
        val project = ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.API_CLIENT)
        val synced = LogicSyncEngine.syncBlocksToFlowchart(project.screens.first().logicProgram)
        val laidOut = LogicSyncEngine.autoLayoutFlowchart(synced)
        assertTrue(laidOut.flowNodes.all { it.x >= 0f && it.y >= 0f })
    }

    @Test
    fun `android code generator emits valid gradle manifest xml and kotlin activity files`() {
        val project = ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.NOTES_DB)
        val files = AndroidCodeGenerator.generateProjectFiles(project)

        val paths = files.map { it.path }.toSet()
        assertTrue("app/build.gradle.kts" in paths)
        assertTrue("settings.gradle.kts" in paths)
        assertTrue("app/src/main/AndroidManifest.xml" in paths)
        assertFalse(".github/workflows/build-apk.yml" in paths)

        val activityFile = files.first { it.path.endsWith("NotesScreenActivity.kt") }
        assertTrue(activityFile.content.contains("setOnClickListener"))
        assertTrue(activityFile.content.contains("db.save"))

        val layoutFile = files.first { it.path.endsWith("activity_notesscreen.xml") }
        assertTrue(layoutFile.content.contains("btn_save_note"))
        assertTrue(layoutFile.content.contains("edt_note"))
    }

    @Test
    fun `android code generator auto detects internet permission for api client`() {
        val project = ProjectTemplates.createFromTemplate(ProjectTemplates.TemplateKind.API_CLIENT)
        val perms = AndroidCodeGenerator.collectUsedPermissions(project)
        assertTrue("android.permission.INTERNET" in perms)
    }

    @Test
    fun `all 20 ui components and 12 flow node types exist`() {
        assertEquals(20, ComponentType.entries.size)
        assertEquals(12, FlowNodeType.entries.size)
        assertTrue(PluginCatalog.allPlugins.isNotEmpty())
    }
}
