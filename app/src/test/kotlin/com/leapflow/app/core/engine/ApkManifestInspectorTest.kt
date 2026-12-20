package com.leapflow.app.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ApkManifestInspectorTest {

    @Test
    fun buildExplicitActionIntentUri_formatsXiaomiNotesTodo() {
        val uri = ApkManifestInspector.buildExplicitActionIntentUri(
            packageName = "com.miui.notes",
            activityName = "com.miui.notes.notesui.feature.note.presentation.list.AINoteListActivity",
            action = "com.miui.todo.shortcut.action.INSERT_OR_EDIT"
        )
        assertEquals(
            "intent:#Intent;action=com.miui.todo.shortcut.action.INSERT_OR_EDIT;component=com.miui.notes/.notesui.feature.note.presentation.list.AINoteListActivity;end",
            uri
        )
    }

    @Test
    fun isUsefulCustomAction_filtersNoiseAndKeepsFeatureActions() {
        assertTrue(ApkManifestInspector.isUsefulCustomAction("com.miui.todo.shortcut.action.INSERT_OR_EDIT"))
        assertTrue(ApkManifestInspector.isUsefulCustomAction("com.miui.pad.notes.action.INSERT_OR_EDIT"))
        assertFalse(ApkManifestInspector.isUsefulCustomAction("android.intent.action.MAIN"))
        assertFalse(ApkManifestInspector.isUsefulCustomAction("android.intent.action.VIEW"))
        assertFalse(ApkManifestInspector.isUsefulCustomAction("com.xiaomi.mipush.RECEIVE_MESSAGE"))
        assertFalse(ApkManifestInspector.isUsefulCustomAction("com.example.app.OAUTH_CALLBACK"))
        assertFalse(ApkManifestInspector.isUsefulCustomAction("short"))
    }

    @Test
    fun parseManifestActivityActions_extractsExportedCustomActionFromBinaryAxml() {
        val axml = buildSyntheticManifestAxml(
            pkg = "com.miui.notes",
            activity = ".notesui.feature.note.presentation.list.AINoteListActivity",
            action = "com.miui.todo.shortcut.action.INSERT_OR_EDIT"
        )
        val parsed = ApkManifestInspector.parseManifestActivityActions(axml, "com.miui.notes")
        assertEquals(1, parsed.size)
        assertEquals(
            "com.miui.notes.notesui.feature.note.presentation.list.AINoteListActivity",
            parsed[0].activityName
        )
        assertEquals("com.miui.todo.shortcut.action.INSERT_OR_EDIT", parsed[0].action)
        assertTrue(parsed[0].schemes.isEmpty())
        assertFalse(parsed[0].hasMimeType)
    }

    /** 构造最小合法的 Android 二进制 AXML，用于在纯 JVM 单元测试中校验解析器 */
    private fun buildSyntheticManifestAxml(pkg: String, activity: String, action: String): ByteArray {
        val strings = listOf(
            "manifest", "package", pkg,
            "activity", "name", activity,
            "intent-filter", "action", action
        )
        val poolChunk = buildUtf8StringPoolChunk(strings)
        val chunks = ByteArrayOutputStream()
        chunks.write(poolChunk)
        chunks.write(buildStartElementChunk(nameIdx = 0, attrs = listOf(1 to 2)))
        chunks.write(buildStartElementChunk(nameIdx = 3, attrs = listOf(4 to 5)))
        chunks.write(buildStartElementChunk(nameIdx = 6, attrs = emptyList()))
        chunks.write(buildStartElementChunk(nameIdx = 7, attrs = listOf(4 to 8)))
        chunks.write(buildEndElementChunk(nameIdx = 7))
        chunks.write(buildEndElementChunk(nameIdx = 6))
        chunks.write(buildEndElementChunk(nameIdx = 3))
        chunks.write(buildEndElementChunk(nameIdx = 0))

        val body = chunks.toByteArray()
        val totalSize = 8 + body.size
        val out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        out.putShort(0x0003) // RES_XML_TYPE
        out.putShort(8)
        out.putInt(totalSize)
        out.put(body)
        return out.array()
    }

    private fun buildUtf8StringPoolChunk(strings: List<String>): ByteArray {
        val strData = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        for ((idx, s) in strings.withIndex()) {
            offsets[idx] = strData.size()
            val utf8 = s.toByteArray(Charsets.UTF_8)
            strData.write(s.length)
            strData.write(utf8.size)
            strData.write(utf8)
            strData.write(0)
        }
        while (strData.size() % 4 != 0) strData.write(0)
        val rawStrBytes = strData.toByteArray()
        val headerSize = 28
        val stringsStart = headerSize + strings.size * 4
        val chunkSize = stringsStart + rawStrBytes.size
        val buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0x0001) // RES_STRING_POOL_TYPE
        buf.putShort(headerSize.toShort())
        buf.putInt(chunkSize)
        buf.putInt(strings.size)
        buf.putInt(0) // styleCount
        buf.putInt(1 shl 8) // UTF8_FLAG
        buf.putInt(stringsStart)
        buf.putInt(0) // stylesStart
        for (off in offsets) buf.putInt(off)
        buf.put(rawStrBytes)
        return buf.array()
    }

    private fun buildStartElementChunk(nameIdx: Int, attrs: List<Pair<Int, Int>>): ByteArray {
        val chunkSize = 36 + attrs.size * 20
        val buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0x0102) // RES_XML_START_ELEMENT_TYPE
        buf.putShort(16)     // headerSize
        buf.putInt(chunkSize)
        buf.putInt(1)        // lineNumber
        buf.putInt(-1)       // comment
        buf.putInt(-1)       // ns
        buf.putInt(nameIdx)  // name
        buf.putShort(20)     // attrStart (from offset+16 -> offset+36)
        buf.putShort(20)     // attrSize
        buf.putShort(attrs.size.toShort())
        buf.putShort(0)      // idIndex
        buf.putShort(0)      // classIndex
        buf.putShort(0)      // styleIndex
        for ((aName, aVal) in attrs) {
            buf.putInt(-1)      // attr ns
            buf.putInt(aName)   // attr name
            buf.putInt(aVal)    // rawValue
            buf.putShort(8)     // typedValue size
            buf.put(0)          // res0
            buf.put(0x03)       // TYPE_STRING
            buf.putInt(aVal)    // data
        }
        return buf.array()
    }

    private fun buildEndElementChunk(nameIdx: Int): ByteArray {
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0x0103) // RES_XML_END_ELEMENT_TYPE
        buf.putShort(16)
        buf.putInt(24)
        buf.putInt(1)
        buf.putInt(-1)
        buf.putInt(-1)
        buf.putInt(nameIdx)
        return buf.array()
    }
}
