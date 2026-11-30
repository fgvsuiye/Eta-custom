package io.github.mangi.eta.ui.components

import top.yukonga.miuix.kmp.glass.GlassPopup
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.eta.R
import io.github.mangi.eta.ui.model.AgentContextUsageUi
import io.github.mangi.eta.ui.model.ToolAccessUiState
import io.github.mangi.eta.ui.model.ToolToggleItem
import io.github.mangi.eta.ui.model.ToolToggleKind
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 输入栏状态行（por 口径）：
// 左侧只读数值「用量/窗口」；右侧「MCP/技能」与「内存」两个入口，
// 弹窗均为统计弹窗同款玻璃风格（GlassPopup + 分节标题 + 明细行）。

internal val LocalToolAccess = compositionLocalOf<ToolAccessHost?> { null }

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
    var showMemorySheet by remember { mutableStateOf(false) }
    var toolsBounds by remember { mutableStateOf(Rect.Zero) }
    var memoryBounds by remember { mutableStateOf(Rect.Zero) }
    val mcpItems = host.mcp()
    val skillItems = host.skills()
    val mcpEnabled = mcpItems.count { it.enabled }
    val skillEnabled = skillItems.count { it.enabled }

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
            StatusChipText(
                text = formatTokens(contextUsage.contextTokens) + "/" +
                    (contextUsage.contextWindow?.takeIf { it > 0 }?.let { formatTokens(it) } ?: "—"),
            )
        }
        Box(
            Modifier
                .wrapContentWidth()
                .onGloballyPositioned { toolsBounds = it.boundsInWindow() },
            contentAlignment = Alignment.CenterEnd,
        ) {
            StatusChipText(
                text = if (mcpItems.isEmpty() && skillItems.isEmpty()) {
                    stringResource(R.string.tool_access_skill_chip_plain)
                } else {
                    "MCP/技能 $mcpEnabled/${mcpItems.size}·$skillEnabled/${skillItems.size}"
                },
                onClick = { showToolsSheet = true },
                ellipsis = false,
            )
        }
        Box(
            Modifier
                .wrapContentWidth()
                .onGloballyPositioned { memoryBounds = it.boundsInWindow() },
            contentAlignment = Alignment.CenterEnd,
        ) {
            StatusChipText(text = "内存 ${memoryUsed}MB", onClick = { showMemorySheet = true }, ellipsis = false)
        }
    }
    if (showToolsSheet) {
        GlassStatsPopup(anchorBounds = toolsBounds, onDismiss = { showToolsSheet = false }) {
            StatsSectionHeader(
                title = stringResource(R.string.tool_access_title),
                value = "MCP $mcpEnabled/${mcpItems.size} · 技能 $skillEnabled/${skillItems.size}",
            )
            StatsDivider()
            ToolToggleList(state = host.state(), onToggle = host::toggle)
        }
    }
    if (showMemorySheet) {
        GlassStatsPopup(anchorBounds = memoryBounds, onDismiss = { showMemorySheet = false }) {
            StatsSectionHeader(title = "内存用量", value = "${memoryUsed}MB")
            StatsDivider()
            val runtime = Runtime.getRuntime()
            StatsDetailRow(label = "已用堆", value = "${memoryUsed}MB")
            StatsDetailRow(label = "当前堆", value = "${runtime.totalMemory() / (1024 * 1024)}MB")
            StatsDetailRow(label = "堆上限", value = "${runtime.maxMemory() / (1024 * 1024)}MB")
        }
    }
}

/** 面板内的开关列表：MCP 组与技能组同窗显示，各自独立开关。 */
@Composable
private fun ToolToggleList(
    state: ToolAccessUiState,
    onToggle: (ToolToggleItem, Boolean) -> Unit,
) {
    Column {
        if (state.mcpItems.isNotEmpty()) {
            StatsGroupLabel(text = stringResource(R.string.tool_access_mcp_section))
            state.mcpItems.forEach { ToolToggleRow(item = it, onToggle = onToggle) }
        }
        if (state.skillItems.isNotEmpty()) {
            StatsGroupLabel(text = stringResource(R.string.tool_access_skill_section))
            state.skillItems.forEach { ToolToggleRow(item = it, onToggle = onToggle) }
        }
        if (state.items.isEmpty()) {
            Text(
                text = stringResource(R.string.tool_access_empty),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
        Text(
            text = stringResource(R.string.tool_access_effect_note),
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
private fun StatsGroupLabel(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

/** 统计弹窗同款：从 chip bounds 玻璃展开的小面板。 */
@Composable
internal fun GlassStatsPopup(
    anchorBounds: Rect,
    onDismiss: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    val overlayBackdrop = currentGlassOverlayBackdrop() ?: rememberGlassBackdrop()
    TopLayer {
        GlassPopup(
            show = show,
            onDismissRequest = onDismiss,
            anchorBounds = anchorBounds,
            backdrop = overlayBackdrop,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                content = content,
            )
        }
    }
}

/** 统计弹窗同款节标题：图标省略、标题加粗 + 右侧数值。 */
@Composable
internal fun StatsSectionHeader(title: String, value: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        if (value != null) {
            Spacer(Modifier.weight(1f))
            Text(
                text = value,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
internal fun StatsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    )
}

@Composable
internal fun StatsDetailRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp, lineHeight = 18.sp),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp, lineHeight = 18.sp),
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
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

private fun formatTokens(tokens: Int?): String = when {
    tokens == null -> "—"
    tokens >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", tokens / 1_000_000.0)
    tokens >= 1000 -> String.format(java.util.Locale.US, "%dK", tokens / 1000)
    else -> tokens.toString()
}

private fun runtimeMemoryUsedMb(): Long {
    val runtime = Runtime.getRuntime()
    return (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
}
