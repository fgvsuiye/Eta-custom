package io.github.mangi.eta.ui.components

import top.yukonga.miuix.kmp.glass.GlassPopup
import android.app.ActivityManager
import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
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

// 输入栏状态行（por 口径终版）：
// 左侧只读数值「用量/窗口」；右侧「MCP/技能」与「内存」两个入口。
// 弹窗均为 GlassPopup（chip bounds 玻璃形变展开），show 由点击事件直接驱动。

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
    val context = LocalContext.current
    var showToolsSheet by remember { mutableStateOf(false) }
    var showMemorySheet by remember { mutableStateOf(false) }
    var toolsBounds by remember { mutableStateOf(Rect.Zero) }
    var memoryBounds by remember { mutableStateOf(Rect.Zero) }

    // por 口径：物理内存百分比（ActivityManager），2 秒一拍。
    var memoryUsage by remember { mutableStateOf(readMemoryUsage(context)) }
    LaunchedEffect(context) {
        while (true) {
            memoryUsage = readMemoryUsage(context)
            delay(MEMORY_REFRESH_MILLIS)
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
            // por 口径：MCP 与技能点击出现的内容一样，合并为一个入口，不显示具体数字。
            StatusChipText(
                text = stringResource(R.string.tool_access_mcp_skill_chip),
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
            StatusChipText(
                text = stringResource(R.string.memory_capsule, memoryUsage.usedPercent),
                onClick = { showMemorySheet = true },
                ellipsis = false,
            )
        }
    }
    GlassStatsPopup(show = showToolsSheet, anchorBounds = toolsBounds, onDismiss = { showToolsSheet = false }) {
            val state = host.state()
            StatsSectionHeader(
                title = stringResource(R.string.tool_access_title),
                value = stringResource(
                    R.string.tool_access_summary,
                    state.mcpEnabled, state.mcpItems.size,
                    state.skillEnabled, state.skillItems.size,
                ),
            )
            StatsDivider()
            ToolToggleList(state = state, onToggle = host::toggle)
    }
    GlassStatsPopup(
        show = showMemorySheet,
        anchorBounds = memoryBounds,
        onDismiss = { showMemorySheet = false },
        widthFraction = 0.94f,
    ) {
        MemoryUsageSheet(onDismiss = { showMemorySheet = false })
    }
}

/** 统计弹窗同款：从 chip bounds 玻璃形变展开的小面板。
 * 常驻组合（show=false 帧已渲染），show 由点击事件翻转才有形变动画。 */
@Composable
internal fun GlassStatsPopup(
    show: Boolean,
    anchorBounds: Rect,
    onDismiss: () -> Unit,
    widthFraction: Float = 0.86f,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val overlayBackdrop = currentGlassOverlayBackdrop() ?: rememberGlassBackdrop()
    val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    TopLayer {
        GlassPopup(
            show = show,
            onDismissRequest = onDismiss,
            anchorBounds = anchorBounds,
            backdrop = overlayBackdrop,
            sizing = top.yukonga.miuix.kmp.glass.GlassPopupSizing(
                minWidth = screenW * 0.5f,
                maxWidth = screenW * widthFraction,
            ),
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

/** MCP 与技能共用一个合并面板：两组同窗显示，各自独立开关。 */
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

// ---------- por 版内存口径（ActivityManager.MemoryInfo，只读，无需 Root） ----------

internal data class MemoryUsage(
    val usedPercent: Int,
    val usedBytes: Long,
    val availableBytes: Long,
    val totalBytes: Long,
    /** 内存拓展（ZRAM\/Swap）。系统设置页把它算进"总计"，我们只作参考展示。 */
    val swapTotalBytes: Long = 0L,
    val swapUsedBytes: Long = 0L,
)

private const val MEMORY_REFRESH_MILLIS = 2_000L

internal fun readMemoryUsage(context: Context): MemoryUsage {
    val info = ActivityManager.MemoryInfo()
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    am?.getMemoryInfo(info)
    val total = if (info.totalMem > 0) info.totalMem else 1L
    val used = (total - info.availMem).coerceAtLeast(0L)
    return MemoryUsage(
        usedPercent = ((used * 100.0) / total).let { if (it >= 99.5) 100 else it.toInt() },
        usedBytes = used,
        availableBytes = info.availMem,
        totalBytes = total,
    )
}

private fun formatTokens(tokens: Int?): String = when {
    tokens == null -> "—"
    tokens >= 1_000_000 -> String.format(java.util.Locale.US, "%.0fM", tokens / 1_000_000.0)
    tokens >= 1000 -> String.format(java.util.Locale.US, "%dK", tokens / 1000)
    else -> tokens.toString()
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(java.util.Locale.US, "%.1fGB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(java.util.Locale.US, "%.0fMB", bytes / 1_000_000.0)
    else -> String.format(java.util.Locale.US, "%dKB", bytes / 1024)
}
