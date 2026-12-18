package com.leapflow.app.core.engine

import com.leapflow.app.core.data.WorkflowLegacyMigration
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.Workflow
import com.leapflow.app.feature.editor.extractFriendlyUriParam
import com.leapflow.app.feature.editor.replaceFriendlyUriParam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateAndUriTest {

    @Test
    fun `renders variables and urlencode pipe filter safely`() {
        val vars = mapOf("dest" to "H&M#太古汇", "count" to "3")
        val rendered = TemplateRenderer.render(
            "baidumap://map/direction?destination={{dest|urlencode}}&n={{var.count}}",
            context = null,
            variables = vars
        )
        assertTrue(rendered.contains("destination=H%26M%23"))
        assertTrue(rendered.endsWith("&n=3"))
    }

    @Test
    fun `extracts nested fields and arrays with JsonPathExtractor`() {
        val raw = """{"data":{"items":[{"title":"A"},{"title":"B"}],"code":200}}"""
        assertEquals("B", JsonPathExtractor.extract(raw, "data.items[1].title"))
        assertEquals("200", JsonPathExtractor.extract(raw, "data.code"))
    }

    @Test
    fun `normalizeUri encodes Chinese without double-encoding existing percent sequences`() {
        val uri = "baidumap://map/direction?origin=我的位置&destination=%E6%95%85%E5%AE%AB"
        val normalized = ExternalIntentLauncher.normalizeUri(uri)
        assertFalse(normalized.contains("我的位置"))
        assertTrue(normalized.endsWith("destination=%E6%95%85%E5%AE%AB"))
    }

    @Test
    fun `replaceFriendlyUriParam escapes reserved query delimiters and preserves templates`() {
        val base = WorkflowLegacyMigration.BAIDU_DIRECTION_SAMPLE
        val withSpecial = replaceFriendlyUriParam(base, "destination", "H&M#1+2")
        assertEquals("H&M#1+2", extractFriendlyUriParam(withSpecial, "destination"))
        // 确保后续必要参数未被 # 或 & 破坏
        assertEquals("bd09ll", extractFriendlyUriParam(withSpecial, "coord_type"))

        val withVar = replaceFriendlyUriParam(base, "destination", "{{dest}}")
        assertTrue(withVar.contains("destination={{dest|urlencode}}&mode=driving"))
    }

    @Test
    fun `migrates legacy sample workflows without touching custom destinations`() {
        val legacy = Workflow(
            id = "w1",
            name = "一键回家导航",
            actions = listOf(
                ActionStep.OpenUri(
                    id = "s1",
                    label = "百度地图回家导航",
                    uri = "baidumap://map/direction?destination=name:家&mode=driving&src=com.leapflow.app"
                )
            )
        )
        val custom = Workflow(
            id = "w2",
            name = "去广州南站",
            actions = listOf(
                ActionStep.OpenUri(
                    id = "s2",
                    label = "去南站",
                    uri = "baidumap://map/direction?origin=我的位置&destination=广州南站&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
                )
            )
        )
        val migrated = WorkflowLegacyMigration.migrate(listOf(legacy, custom))
        assertEquals("百度地图导航示例", migrated[0].name)
        assertEquals(WorkflowLegacyMigration.BAIDU_DIRECTION_SAMPLE, (migrated[0].actions[0] as ActionStep.OpenUri).uri)
        assertEquals(custom, migrated[1])
    }
}
