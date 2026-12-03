package app.bridgelink.android.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Teal = Color(0xFF0E6B66)
private val TealSoft = Color(0xFF8ED9D2)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EFEB),
    onPrimaryContainer = Color(0xFF062E2C),
    background = Color(0xFFF4F7F6),
    surface = Color.White,
    onBackground = Color(0xFF141618),
    onSurface = Color(0xFF141618),
    onSurfaceVariant = Color(0xFF4E5B58),
)

private val DarkColors = darkColorScheme(
    primary = TealSoft,
    onPrimary = Color(0xFF062E2C),
    primaryContainer = Color(0xFF0E4A46),
    onPrimaryContainer = Color(0xFFD3EFEB),
    background = Color(0xFF101416),
    surface = Color(0xFF1A2124),
    onBackground = Color(0xFFF4F6F8),
    onSurface = Color(0xFFF4F6F8),
    onSurfaceVariant = Color(0xFFB7C2BE),
)

/** Fixed schemes only. DYNAMIC stays false so the wallpaper colour is never applied. */
object BridgeScheme {
    const val DYNAMIC = false
}

object BridgeTokens {
    val s0 = 0.dp
    val s4 = 4.dp
    val s8 = 8.dp
    val s12 = 12.dp
    val s16 = 16.dp
    val s24 = 24.dp
    val s32 = 32.dp
    val buttonMin = 48.dp
    val icon = 48.dp
    val preview = 176.dp
    val dot = 16.dp
    val radius = 16.dp
    val rail = 600.dp
    val label = 12.sp
    val body = 16.sp
    val bodySmall = 14.sp
    val button = 16.sp
    val connected = Color(0xFF1B8A4A)
    val waiting = Color(0xFFC47B00)
    val idle = Color(0xFF8B949E)
}

@Composable
fun BridgeApp(model: PhoneModel, actions: PhoneActions) {
    val dark = isSystemInDarkTheme()
    val colors = when {
        BridgeScheme.DYNAMIC && dark -> DarkColors
        BridgeScheme.DYNAMIC -> LightColors
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            PhoneShell(model, actions)
        }
    }
}

@Composable
private fun PhoneShell(model: PhoneModel, actions: PhoneActions) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model.toastSeq) {
        val text = model.toast
        if (model.toastSeq > 0 && text.isNotBlank()) {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text, withDismissAction = true, duration = SnackbarDuration.Short)
        }
    }
    val scale = Settings.Global.getFloat(
        LocalContext.current.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
    val animate = MotionGate.allows(scale)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = ShellWidth.usesRail(maxWidth.value.toInt())
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                BridgeRail(model)
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    BridgeTop(model)
                    Box(Modifier.weight(1f)) { PageHost(model, actions, animate) }
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = { BridgeTop(model) },
                bottomBar = { BridgeBar(model) },
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) { PageHost(model, actions, animate) }
            }
        }
        SnackbarHost(
            snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).testTag("toast"),
        )
    }
}

@Composable
private fun PageHost(model: PhoneModel, actions: PhoneActions, animate: Boolean) {
    Box(Modifier.fillMaxSize()) {
        if (animate) {
            AnimatedContent(
                targetState = model.page,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "page",
            ) { page -> PageSwitch(page, model, actions) }
        } else {
            PageSwitch(model.page, model, actions)
        }
        if (model.askPair) PairCover(model, actions)
    }
}

@Composable
private fun PageSwitch(page: Page, model: PhoneModel, actions: PhoneActions) {
    when (page) {
        Page.Home -> if (model.setupDone) HomePage(model, actions) else SetupPage(model, actions)
        Page.Send -> SendPage(model, actions)
        Page.Notifications -> NotificationsPage(model, actions)
        Page.Messages -> MessagesPage(model, actions)
        Page.Files -> FilesPage(model, actions)
        Page.History -> HistoryPage(model, actions)
        Page.Remote -> RemotePage(model, actions)
        Page.Mirror -> MirrorPage(model, actions)
        Page.Settings -> SettingsPage(model, actions)
    }
}

@Composable
private fun PairCover(model: PhoneModel, actions: PhoneActions) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(BridgeTokens.s24),
            verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
        ) {
            Text(model.pairTitle, style = MaterialTheme.typography.headlineMedium)
            Text(model.pairDetail, color = MaterialTheme.colorScheme.onSurfaceVariant)
            BigButton(model.pairButton, "pair-accept", actions::acceptPair)
            BigButton("Cancel", "pair-cancel", actions::cancelPair, tonal = true)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BridgeTop(model: PhoneModel) {
    TopAppBar(
        title = { Text(model.page.title) },
        actions = { LinkStrip(model, "link-state", compact = true) },
    )
}

@Composable
private fun BridgeBar(model: PhoneModel) {
    val primary = listOf(Page.Home, Page.Send, Page.Notifications, Page.Messages, Page.Files)
    val extra = listOf(Page.Remote, Page.Mirror, Page.History, Page.Settings)
    var moreOpen by remember { mutableStateOf(false) }
    NavigationBar {
        primary.forEach { page ->
            NavigationBarItem(
                selected = model.page == page,
                onClick = { model.page = page },
                icon = { Icon(page.icon(), contentDescription = page.title) },
                label = { Text(page.label) },
                modifier = Modifier.testTag("nav-" + page.name.lowercase()),
            )
        }
        NavigationBarItem(
            selected = extra.contains(model.page),
            onClick = { moreOpen = true },
            icon = {
                Icon(Icons.Filled.MoreHoriz, contentDescription = "More")
                DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                    extra.forEach { page ->
                        DropdownMenuItem(
                            text = { Text(page.label) },
                            leadingIcon = { Icon(page.icon(), contentDescription = page.title) },
                            onClick = {
                                model.page = page
                                moreOpen = false
                            },
                            modifier = Modifier.testTag("nav-" + page.name.lowercase()),
                        )
                    }
                }
            },
            label = { Text("More") },
            modifier = Modifier.testTag("nav-more"),
        )
    }
}

@Composable
private fun BridgeRail(model: PhoneModel) {
    NavigationRail {
        Page.entries.forEach { page ->
            NavigationRailItem(
                selected = model.page == page,
                onClick = { model.page = page },
                icon = { Icon(page.icon(), contentDescription = page.title) },
                label = { Text(page.label) },
                modifier = Modifier.testTag("nav-" + page.name.lowercase()),
            )
        }
    }
}

private fun Page.icon(): ImageVector = when (this) {
    Page.Home -> Icons.Filled.Home
    Page.Send -> Icons.Filled.Send
    Page.Notifications -> Icons.Filled.Notifications
    Page.Messages -> Icons.Filled.Email
    Page.Files -> Icons.Filled.Folder
    Page.History -> Icons.Filled.History
    Page.Remote -> Icons.Filled.PhoneAndroid
    Page.Mirror -> Icons.Filled.Cast
    Page.Settings -> Icons.Filled.Settings
}
