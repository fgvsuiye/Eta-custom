package io.github.mangi.eta.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.model.AgentContextUsageUi
import io.github.mangi.eta.ui.model.ToolAccessUiState
import io.github.mangi.eta.ui.model.ToolToggleItem
import io.github.mangi.eta.ui.model.ToolToggleKind
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 输入栏状态行（Time-IU 移植，按 por 版功能口径重组）：
// 左侧只读：上下文用量/模型上下文 + 输出速度；右侧快捷入口：MCP/技能（合并）+ 内存用量。
// 动画口径与会话统计一致：弹窗走玻璃展开。

/** 输入栏上方状态行的宿主：输入栏直接读取，不穿参数链。 */
internal val LocalToolAccess = compositionLocalOf<ToolAccessHost?> { null }

/** MCP 与技能的开关宿主：ViewModel 级持有，列表与开关都在这里。 */
internal class ToolAccessHost(
    private val mcpItems: () -> List<ToolToggleItem>,
    private val skillItems: () -> List<ToolToggleItem>,
    private val onToggle: (ToolToggleItem, Boolean) -> Unit,
) {
    fun items(): List<ToolToggleItem> = mcpItems() + skillItems()
    fun mcp(): List<ToolToggleItem> = mcpItems()
    fun skills(): List<ToolToggleItem> = skillItems()
    fun state(): ToolAccessUiState = ToolAccessUiState(items = items())
    fun toggle(item: ToolToggleItem, enabled: Boolean) = onToggle(item, enabled)
}

@Composable
internal fun ChatStatusRow(
    contextUsage: AgentContextUsageUi,
    modifier: Modifier = Modifier,
) {
    val host = LocalToolAccess.current ?: return
    var showToolsSheet by remember { mutableStateOf(false) }
    val mcpItems = host.mcp()
    val skillItems = host.skills()
    val mcpEnabled = mcpItems.count { it.enabled }
    val skillEnabled = skillItems.count { it.enabled }

    // 输出速度：会话统计同一口径（decode tokens / decode ms）。
    val stats = contextUsage.sessionStats
    val outputSpeed = if (stats.decodeMs > 0L && stats.decodeTokens > 0) {
        formatTokensPerSecond(
            stats.decodeTokens.toDouble() / (stats.decodeMs.toDouble() / 1_000.0),
        ) + " tok/s"
    } else null

    // 内存用量：app 进程 JVM 堆占用，2 秒一拍的只读诊断值。
    var memoryUsed by remember { mutableStateOf(runtimeMemoryUsedMb()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2_000)
            memoryUsed = runtimeMemoryUsedMb()
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChipText(
                    text = "上下文 ${formatTokens(contextUsage.contextTokens)}" +
                        (contextUsage.contextWindow?.takeIf { it > 0 }?.let { " / ${formatTokens(it)}" } ?: " / —"),
                )
                if (outputSpeed != null) {
                    StatusChipText(text = outputSpeed)
                }
            }
        }
        Box(Modifier.wrapContentWidth(), contentAlignment = Alignment.CenterEnd) {
            val toolsLabel = if (mcpItems.isEmpty() && skillItems.isEmpty()) {
                stringResource(R.string.tool_access_skill_chip_plain)
            } else {
                "MCP/技能 $mcpEnabled/${mcpItems.size}·$skillEnabled/${skillItems.size}"
            }
            StatusChipText(toolsLabel, onClick = { showToolsSheet = true }, ellipsis = false)
        }
        Box(Modifier.wrapContentWidth(), contentAlignment = Alignment.CenterEnd) {
            StatusChipText("内存 ${memoryUsed}MB", ellipsis = false)
        }
    }
    ToolAccessSheet(
        show = showToolsSheet,
        state = host.state(),
        kind = null,
        onRefresh = {},
        onToggle = host::toggle,
        onDismiss = { showToolsSheet = false },
    )
}

@Composable
private fun StatusChipText(
    text: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    ellipsis: Boolean = true,
) {
    val shape = RoundedCornerShape(8.dp)
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        maxLines = 1,
        overflow = if (ellipsis) TextOverflow.Ellipsis else TextOverflow.Clip,
        softWrap = false,
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (!ellipsis) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = 2.dp, vertical = 2.dp),
    )
}

private fun formatTokensPerSecond(tps: Double): String =
    String.format(java.util.Locale.US, if (tps >= 100.0) "%.0f" else "%.1f", tps)

private fun formatTokens(tokens: Int?): String = when {
    tokens == null -> "—"
    tokens >= 1000 -> String.format(java.util.Locale.US, "%.1fk", tokens / 1000.0)
    else -> tokens.toString()
}

private fun runtimeMemoryUsedMb(): Long {
    val runtime = Runtime.getRuntime()
    return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
}
