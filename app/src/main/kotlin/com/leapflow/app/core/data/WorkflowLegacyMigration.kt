package com.leapflow.app.core.data

import android.net.Uri
import com.leapflow.app.core.model.ActionStep
import com.leapflow.app.core.model.Workflow

/**
 * 历史版本内置模板/动作积木曾使用占位目的地（家/公司）、不完整地图参数与假接口域名。
 * 读取旧数据时统一迁移为当前可用的示例预设；仅处理旧版固定字面量，不覆盖用户自定义参数。
 */
object WorkflowLegacyMigration {

    const val BAIDU_DIRECTION_SAMPLE =
        "baidumap://map/direction?origin=我的位置&destination=故宫&mode=driving&coord_type=bd09ll&src=andr.leapflow.app"
    const val BAIDU_NAVI_SAMPLE =
        "baidumap://map/navi?query=故宫&coord_type=bd09ll&src=andr.leapflow.app"
    const val AMAP_NAVI_SAMPLE =
        "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=故宫&style=2"

    private const val MUSE_PACKAGE = "com.facebook.aura"

    private val legacyUriMap = mapOf(
        "baidumap://map/direction?destination=name:家&mode=driving&src=com.leapflow.app" to BAIDU_DIRECTION_SAMPLE,
        "baidumap://map/direction?destination=家&mode=driving&src=com.leapflow.app" to BAIDU_DIRECTION_SAMPLE,
        "baidumap://map/direction?origin=我的位置&destination=家&mode=driving&coord_type=bd09ll&src=andr.leapflow.app" to BAIDU_DIRECTION_SAMPLE,
        "baidumap://map/direction?origin=我的位置&destination=家&mode=driving&src=andr.leapflow.app" to BAIDU_DIRECTION_SAMPLE,
        "baidumap://map/direction?origin=我的位置&destination=家&mode=driving&coord_type=bd09ll&src=com.leapflow.app" to BAIDU_DIRECTION_SAMPLE,
        "baidumap://map/navi?query=家&src=andr.leapflow.app" to BAIDU_NAVI_SAMPLE,
        "baidumap://map/navi?query=家&src=com.leapflow.app" to BAIDU_NAVI_SAMPLE,
        "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=家&style=2" to AMAP_NAVI_SAMPLE,
        "androidamap://keywordNavi?sourceApplication=LeapFlow&keyword=公司&style=2" to AMAP_NAVI_SAMPLE,
        "androidamap://navi?sourceApplication=LeapFlow&poiname=公司&dev=0&style=2" to AMAP_NAVI_SAMPLE,
        "androidamap://navi?sourceApplication=LeapFlow&poiname=家&dev=0&style=2" to AMAP_NAVI_SAMPLE,
        "amapuri://route/plan/?sourceApplication=LeapFlow&dname=家&dev=0&t=1" to AMAP_NAVI_SAMPLE,
        "alipays://platformapi/startapp?saId=10000007" to
            "alipays://platformapi/startapp?appId=10000007",
        "alipays://platformapi/startapp?appId=200011235" to
            "alipays://platformapi/startapp?appId=20002047&chInfo=xiaomi_wallet_kjzm&scene=busMetro",
        "https://www.google.com" to "https://www.baidu.com",
        "https://www.google.com/" to "https://www.baidu.com"
    )

    private val legacyLabels = mapOf(
        "百度地图回家导航" to "百度地图驾车导航（示例）",
        "百度地图回家路线" to "百度地图驾车导航（示例）",
        "百度地图直接导航" to "百度地图关键词导航（示例）",
        "高德地图回家导航" to "高德地图关键词导航（示例）",
        "高德地图导航" to "高德地图关键词导航（示例）",
        "高德地图 · 直接驾车导航" to "高德地图关键词导航（示例）",
        "高德地图 · 公交/地铁路线" to "高德地图关键词导航（示例）"
    )

    private val legacyWorkflowNames = mapOf(
        "一键回家导航" to "百度地图导航示例",
        "百度地图回家导航" to "百度地图导航示例",
        "高德地图通勤导航" to "高德地图关键词导航示例",
        "通勤菜单 · 选目的地导航" to "出行菜单 · 选目的地导航",
        "剪贴板 AI 摘要" to "剪贴板 HTTP 回显示例",
        "剪贴板 AI 速读" to "剪贴板 HTTP 回显",
        "下班上车自动导航回家" to "上车自动导航示例"
    )

    private val legacySubtitles = mapOf(
        "弹窗单选「家/公司/地铁站」直达导航" to "弹窗单选「故宫 / 天安门 / 北京南站」直达导航",
        "0 延迟 URI 直达驾车路线" to "示例终点「故宫」，可修改 URI 中 destination",
        "一键拉起高德驾车路线" to "示例关键词「故宫」，可修改 URI 中 keyword",
        "调用 Webhook API 并弹窗展示" to "用示例接口验证请求与 JSONPath，可替换为自己的 AI Webhook",
        "百度地图驾车路线" to "驾车到示例终点（可修改目的地）",
        "Webhook 摘要长文" to "示例接口验证请求与提取，可改为 AI 接口",
        "连上车载蓝牙自动开启地图" to "连上示例车载蓝牙后打开百度地图路线"
    )

    private val legacyHttpLabels = mapOf(
        "调用 AI 总结接口" to "发送剪贴板到示例接口",
        "发送剪贴板到 AI" to "发送剪贴板到示例接口",
        "调用 Webhook / AI API" to "发送剪贴板到示例接口"
    )

    private val legacyMessageTitles = mapOf(
        "AI 摘要结果" to "接口返回结果",
        "AI 速读" to "接口返回结果"
    )

    private fun isLegacyHttpUrl(url: String): Boolean =
        url == "https://api.example.com/v1/summarize" ||
            url == "https://api.example.com/v1/hook" ||
            url == "https://api.example.com/status"

    fun migrate(workflows: List<Workflow>): List<Workflow> = workflows.map { workflow ->
        val httpMigrated = workflow.actions.any {
            it is ActionStep.HttpRequest && isLegacyHttpUrl(it.url.trim())
        }
        val migratedActions = workflow.actions.map { step -> migrateAction(step, httpMigrated) }
        val actionsChanged = migratedActions != workflow.actions
        val migratedName = if (actionsChanged) {
            legacyWorkflowNames[workflow.name.trim()] ?: workflow.name
        } else {
            workflow.name
        }
        val migratedSubtitle = if (actionsChanged) {
            legacySubtitles[workflow.subtitle.trim()] ?: workflow.subtitle
        } else {
            workflow.subtitle
        }
        if (!actionsChanged && migratedName == workflow.name && migratedSubtitle == workflow.subtitle) {
            workflow
        } else {
            workflow.copy(name = migratedName, subtitle = migratedSubtitle, actions = migratedActions)
        }
    }

    private fun migrateAction(step: ActionStep, renameLegacyHttpUi: Boolean): ActionStep = when (step) {
        is ActionStep.OpenUri -> migrateOpenUriAction(step)
        is ActionStep.OpenActivity -> if (step.packageName.trim() == MUSE_PACKAGE) {
            // Muse Space 没有第三方可用的外部入口，旧扫描绑定统一改为打开应用主界面
            ActionStep.OpenApp(
                id = step.id,
                appName = "Muse",
                packageName = MUSE_PACKAGE,
                continueOnError = step.continueOnError
            )
        } else {
            step
        }
        is ActionStep.HttpRequest -> migrateHttpRequest(step, renameLegacyHttpUi)
        is ActionStep.ShowMessage -> {
            val oldTitle = step.title.trim()
            if (renameLegacyHttpUi && oldTitle in legacyMessageTitles) {
                step.copy(title = legacyMessageTitles.getValue(oldTitle))
            } else {
                step
            }
        }
        is ActionStep.ChooseOption -> when (step.optionsCsv.trim()) {
            "家,公司,最近地铁站", "家,公司,地铁站" -> step.copy(optionsCsv = "故宫,天安门,北京南站")
            else -> step
        }
        else -> step
    }

    private fun migrateOpenUriAction(step: ActionStep.OpenUri): ActionStep {
        val raw = step.uri.trim()
        if (raw.startsWith("hatch:", ignoreCase = true)) {
            // Muse hatch:// 深链会被 TrustedCaller 校验丢弃，旧配置降级为直接打开 Muse 主界面
            return ActionStep.OpenApp(
                id = step.id,
                appName = "Muse",
                packageName = MUSE_PACKAGE,
                continueOnError = step.continueOnError
            )
        }
        val mappedExact = legacyUriMap[raw]
        val migratedUri = mappedExact ?: migrateUriString(raw)
        val uriChanged = migratedUri != raw
        val migratedLabel = if (uriChanged || mappedExact != null) {
            legacyLabels[step.label] ?: step.label
        } else {
            step.label
        }
        return if (migratedUri != step.uri || migratedLabel != step.label) {
            step.copy(label = migratedLabel, uri = migratedUri)
        } else {
            step
        }
    }

    private fun migrateUriString(raw: String): String {
        if (raw.startsWith("baidumap://map/direction?", ignoreCase = true)) {
            var migrated = replaceParamValue(raw, "destination", "name:家", "故宫")
            migrated = replaceParamValue(migrated, "destination", "name:公司", "故宫")
            migrated = replaceParamValue(migrated, "destination", "家", "故宫")
            migrated = replaceParamValue(migrated, "destination", "公司", "故宫")
            migrated = replaceParamValue(migrated, "src", "com.leapflow.app", "andr.leapflow.app")
            if (!hasParam(migrated, "origin")) {
                migrated = appendQuery(migrated, "origin=我的位置")
            }
            if (!hasParam(migrated, "coord_type")) {
                migrated = appendQuery(migrated, "coord_type=bd09ll")
            }
            return migrated
        }
        if (raw.startsWith("baidumap://map/navi?", ignoreCase = true)) {
            var migrated = replaceParamValue(raw, "query", "家", "故宫")
            migrated = replaceParamValue(migrated, "query", "公司", "故宫")
            migrated = replaceParamValue(migrated, "src", "com.leapflow.app", "andr.leapflow.app")
            if (!hasParam(migrated, "coord_type")) {
                migrated = appendQuery(migrated, "coord_type=bd09ll")
            }
            return migrated
        }
        if (raw.startsWith("androidamap://keywordNavi?", ignoreCase = true)) {
            var migrated = replaceParamValue(raw, "keyword", "家", "故宫")
            migrated = replaceParamValue(migrated, "keyword", "公司", "故宫")
            if (!hasParam(migrated, "sourceApplication")) {
                migrated = appendQuery(migrated, "sourceApplication=LeapFlow")
            }
            if (!hasParam(migrated, "style")) {
                migrated = appendQuery(migrated, "style=2")
            }
            return migrated
        }
        // 早期高德协议使用 androidamap://navi?poiname=...，现改为 keywordNavi
        if (raw.startsWith("androidamap://navi?", ignoreCase = true)) {
            val parsed = runCatching { Uri.parse(raw) }.getOrNull()
            val poiname = parsed?.getQueryParameter("poiname")?.trim().orEmpty()
            if (poiname.isNotEmpty()) {
                val source = parsed?.getQueryParameter("sourceApplication")?.trim().orEmpty()
                    .ifBlank { "LeapFlow" }
                val style = parsed?.getQueryParameter("style")?.trim().orEmpty().ifBlank { "2" }
                val keyword = if (poiname == "家" || poiname == "公司") "故宫" else poiname
                return "androidamap://keywordNavi?sourceApplication=${Uri.encode(source)}" +
                    "&keyword=${Uri.encode(keyword)}&style=${Uri.encode(style)}"
            }
        }
        if (raw.startsWith("amapuri://route/plan", ignoreCase = true) &&
            !hasParam(raw, "dlat") && !hasParam(raw, "dlon")
        ) {
            val parsed = runCatching { Uri.parse(raw) }.getOrNull()
            val dname = parsed?.getQueryParameter("dname")?.trim().orEmpty()
            if (dname.isNotEmpty()) {
                val source = parsed?.getQueryParameter("sourceApplication")?.trim().orEmpty()
                    .ifBlank { "LeapFlow" }
                val keyword = if (dname == "家" || dname == "公司") "故宫" else dname
                return "androidamap://keywordNavi?sourceApplication=${Uri.encode(source)}" +
                    "&keyword=${Uri.encode(keyword)}&style=2"
            }
        }
        return raw
    }

    private fun migrateHttpRequest(step: ActionStep.HttpRequest, renameLegacyUi: Boolean): ActionStep.HttpRequest {
        val url = step.url.trim()
        val migrated = when (url) {
            "https://api.example.com/v1/summarize" -> step.copy(
                url = "https://httpbin.org/post",
                jsonExtractPath = when {
                    step.jsonExtractPath.isBlank() -> "json.text"
                    step.jsonExtractPath == "summary" ->
                        if (step.bodyTemplate.contains("\"content\"")) "json.content" else "json.text"
                    else -> step.jsonExtractPath
                }
            )
            "https://api.example.com/v1/hook" -> step.copy(
                url = "https://httpbin.org/post",
                jsonExtractPath = if (step.jsonExtractPath.isBlank() || step.jsonExtractPath == "reply") {
                    "json.text"
                } else {
                    step.jsonExtractPath
                }
            )
            "https://api.example.com/status" -> step.copy(
                url = "https://httpbin.org/json",
                jsonExtractPath = if (step.jsonExtractPath.isBlank() || step.jsonExtractPath == "result") {
                    "slideshow.title"
                } else {
                    step.jsonExtractPath
                }
            )
            else -> step
        }
        val oldLabel = step.label.trim()
        return if (renameLegacyUi && oldLabel in legacyHttpLabels) {
            migrated.copy(label = legacyHttpLabels.getValue(oldLabel))
        } else {
            migrated
        }
    }

    private fun replaceParamValue(uri: String, param: String, oldValue: String, newValue: String): String =
        Regex("([?&])${Regex.escape(param)}=${Regex.escape(oldValue)}(?=&|$)")
            .replace(uri, "$1$param=$newValue")

    private fun hasParam(uri: String, param: String): Boolean =
        Regex("[?&]${Regex.escape(param)}=").containsMatchIn(uri)

    private fun appendQuery(uri: String, pair: String): String = when {
        !uri.contains('?') -> "$uri?$pair"
        uri.endsWith("?") || uri.endsWith("&") -> "$uri$pair"
        else -> "$uri&$pair"
    }
}
