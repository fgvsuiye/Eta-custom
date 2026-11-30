package io.github.mangi.eta.ui.components.custom

import io.github.mangi.eta.ui.components.TopLayer
import io.github.mangi.eta.ui.components.currentGlassOverlayBackdrop
import io.github.mangi.eta.ui.components.rememberGlassBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopup
import androidx.compose.runtime.remember
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import android.os.Build
import android.view.WindowManager
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text

internal data class MessageMenuAction(
    val title: String,
    val icon: ImageVector,
    val unavailable: String? = null,
    val invoke: () -> Unit,
)

/** Content slot only: the existing message host still owns the single menu and controllers. */
internal val LocalCustomMessageActionSlots = compositionLocalOf<(@Composable () -> Unit)?> { null }

/** v342 metrics, with no full-width row forcing an almost full-screen card. */
@Composable
internal fun CustomMessageMenuDialog(
    actions: List<MessageMenuAction>,
    anchorBounds: androidx.compose.ui.geometry.Rect,
    show: Boolean,
    onDismiss: () -> Unit,
    onUnavailable: (String) -> Unit,
) {
    // 会话列表长按菜单完全同款：GlassPopup 从消息行 bounds 玻璃形变展开。
    // show 由 Host 的 menuOpen 直接驱动（长按事件置 true），进入/退出形变均由
    // GlassPopup 内部 animateFloatAsState 播放；本层不再自建 state（自建会导致
    // 首组合帧即目标值，动画被跳过——即上一版闪现的根因）。
    android.util.Log.d("CustomMessageMenu", "Dialog show=$show bounds=$anchorBounds actions=${actions.size}")
    val overlayBackdrop = currentGlassOverlayBackdrop() ?: rememberGlassBackdrop()
    TopLayer {
        GlassPopup(
            show = show,
            onDismissRequest = onDismiss,
            anchorBounds = anchorBounds,
            backdrop = overlayBackdrop,
        ) {
            actions.forEach { action ->
                GlassPopupItem(
                    text = action.title,
                    icon = action.icon,
                    contentColor = if (action.unavailable == null) {
                        androidx.compose.ui.graphics.Color.Unspecified
                    } else {
                        MiuixTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    },
                    onClick = {
                        val reason = action.unavailable
                        if (reason != null) {
                            onUnavailable(reason)
                        } else {
                            onDismiss()
                            action.invoke()
                        }
                    },
                )
            }
        }
    }
}
