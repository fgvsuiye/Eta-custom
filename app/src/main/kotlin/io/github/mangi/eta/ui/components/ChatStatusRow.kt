package io.github.mangi.eta.ui.components

import android.content.Context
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
import io.github.mangi.eta.ui.model.ToolToggleItem
import io.github.mangi.eta.ui.model.ToolToggleKind
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// 输入栏状态行（Time-IU 移植，v4.0.0 适配）：
// 左侧为只读实时数值（上下文用量 + 缓存命中），右侧为可点击的 MCP 与技能快捷入口。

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
    fun toggle(item: ToolToggleItem, enabled: Boolean) = onToggle(item, enabled)
}

@Composable
internal fun ChatStatusRow(
    contextTokens: Int?,
    contextWindow: Int?,
    cacheHitRateLabel: String?,
    modifier: Modifier = Modifier,
) {
    val host = LocalToolAccess.current ?: return
    var showMcpSheet by remember { mutableStateOf(false) }
    var showSkillSheet by remember { mutableStateOf(false) }
    val mcpItems = host.mcp()
    val skillItems = host.skills()
    val mcpEnabled = mcpItems.count { it.enabled }
    val skillEnabled = skillItems.count { it.enabled }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (contextTokens != null) {
                    StatusChipText(
                        text = "上下文 ${formatTokens(contextTokens)}" +
                            (contextWindow?.takeIf { it > 0 }?.let { " / ${formatTokens(it)}" } ?: ""),
                        modifier = Modifier,
                    )
                }
                StatusChipText(text = cacheHitRateLabel?.let { "缓存命中 $it" } ?: "缓存命中 —")
            }
        }
        Box(Modifier.wrapContentWidth(), contentAlignment = Alignment.CenterEnd) {
            val mcpLabel = when {
                mcpItems.isEmpty() -> stringResource(R.string.tool_access_mcp_chip_plain)
                mcpEnabled == 0 -> stringResource(R.string.tool_access_mcp_chip_off)
                else -> stringResource(R.string.tool_access_mcp_chip, mcpEnabled, mcpItems.size)
            }
            StatusChipText(mcpLabel, onClick = { showMcpSheet = true }, ellipsis = false)
        }
        Box(Modifier.wrapContentWidth(), contentAlignment = Alignment.CenterEnd) {
            val skillLabel = if (skillItems.isEmpty()) {
                stringResource(R.string.tool_access_skill_chip_plain)
            } else {
                stringResource(R.string.tool_access_skill_chip, skillEnabled)
            }
            StatusChipText(skillLabel, onClick = { showSkillSheet = true }, ellipsis = false)
        }
    }
    ToolAccessSheet(
        show = showMcpSheet,
        state = io.github.mangi.eta.ui.model.ToolAccessUiState(items = host.items()),
        kind = ToolToggleKind.Mcp,
        onRefresh = {},
        onToggle = host::toggle,
        onDismiss = { showMcpSheet = false },
    )
    ToolAccessSheet(
        show = showSkillSheet,
        state = io.github.mangi.eta.ui.model.ToolAccessUiState(items = host.items()),
        kind = ToolToggleKind.Skill,
        onRefresh = {},
        onToggle = host::toggle,
        onDismiss = { showSkillSheet = false },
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

private fun formatTokens(tokens: Int): String = when {
    tokens >= 1000 -> String.format(java.util.Locale.US, "%.1fk", tokens / 1000.0)
    else -> tokens.toString()
}
