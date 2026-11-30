package io.github.mangi.eta.ui.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.mangi.eta.ui.state.AgentAppState
import io.github.mangi.eta.ui.state.AgentMemoryStore
import io.github.mangi.eta.ui.state.AgentSkillsStore
import io.github.mangi.eta.ui.state.PermissionHealthStore

/** Activity 级状态所有者；配置变更只重建 UI，不替换正在运行的 Agent 会话。 */
internal class AgentAppViewModel(application: Application) : AndroidViewModel(application) {
    val state = AgentAppState(
        context = application,
        scope = viewModelScope,
    )
    /** Continue transactions survive disposal of the source conversation composition. */
    internal val continueScope: kotlinx.coroutines.CoroutineScope get() = viewModelScope
    val skills = AgentSkillsStore(application, viewModelScope)

    // 输入栏状态行：MCP 与技能开关宿主（Time-IU 移植，v4.0.0 适配）。
    private var mcpToolItems by mutableStateOf(emptyList<io.github.mangi.eta.ui.model.ToolToggleItem>())
    val toolAccess = io.github.mangi.eta.ui.components.ToolAccessHost(
        mcpItems = { mcpToolItems },
        skillItems = {
            skills.skillsState.skills.filter { it.installed }.map {
                io.github.mangi.eta.ui.model.ToolToggleItem(it.id, it.name, null, it.enabled, io.github.mangi.eta.ui.model.ToolToggleKind.Skill)
            }
        },
        onToggle = { item, enabled ->
            viewModelScope.launch {
                if (item.kind == io.github.mangi.eta.ui.model.ToolToggleKind.Mcp) {
                    runCatching {
                        val server = io.github.mangi.eta.data.repository.McpServerRepository.serverById(item.id) ?: return@launch
                        io.github.mangi.eta.data.repository.McpServerRepository.update(server.copy(enabled = enabled))
                    }
                } else {
                    skills.toggleSkill(item.id, enabled)
                }
            }
        },
    )

    init {
        // 状态行 MCP/技能面板需要技能列表；此前仅 Skills 设置页会刷新，
        // 冷启动后未打开过设置页时面板恒为 0/0。
        skills.refreshSkills()
        viewModelScope.launch {
            runCatching {
                io.github.mangi.eta.data.repository.McpServerRepository.serversFlow().collect { list ->
                    mcpToolItems = list.map {
                        io.github.mangi.eta.ui.model.ToolToggleItem(it.id, it.name, null, it.enabled, io.github.mangi.eta.ui.model.ToolToggleKind.Mcp)
                    }
                }
            }
        }
    }
    val memory = AgentMemoryStore(application, viewModelScope)
    val permissionHealth = PermissionHealthStore(application, viewModelScope)
    private val terminalHost = TerminalSessionHost.get(application)
    val terminalStore = terminalHost.terminal
    val consoleStore = terminalHost.console
}
