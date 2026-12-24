package app.bridgelink.android.ui

import androidx.activity.compose.BackHandler
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.bridgelink.android.R

/** Every colour the redesign uses. Light and dark are fixed; the wallpaper never changes them. */
data class BridgeColors(
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val line: Color,
    val teal: Color,
    val tealDeep: Color,
    val onTeal: Color,
    val mint: Color,
    val iconWell: Color,
    val ok: Color,
    val okSoft: Color,
    val wait: Color,
    val heroTop: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val offTop: Color,
    val offEnd: Color,
    val heroInk: Color,
    val heroMuted: Color,
    val heroGlass: Color,
    val heroGlassLine: Color,
    val heroGlow: Color,
    val linkGlow: Color,
    val liveDot: Color,
    val idleDot: Color,
    val heroButton: Color,
    val heroButtonInk: Color,
    val indigoWell: Color,
    val indigoInk: Color,
    val amberWell: Color,
    val amberInk: Color,
    val roseWell: Color,
    val roseInk: Color,
    val filePdf: Color,
    val fileNote: Color,
    val filePhoto: Color,
    val fileOther: Color,
    val fileInk: Color,
    val fileAudio: Color,
    val fileDoc: Color,
    val fileLink: Color,
    val fileClip: Color,
    val photoSky: Color,
    val photoGrass: Color,
    val photoSun: Color,
    val switchOff: Color,
    val switchThumbOn: Color,
    val avatars: List<Color>,
)

val LightBridge = BridgeColors(
    dark = false,
    bg = Color(0xFFE8F0F0),
    card = Color(0xFFFFFFFF),
    ink = Color(0xFF12202A),
    muted = Color(0xFF5A6C75),
    faint = Color(0xFF8A9AA2),
    line = Color(0xFFDCE6E6),
    teal = Color(0xFF0C6B67),
    tealDeep = Color(0xFF0A524F),
    onTeal = Color(0xFFFFFFFF),
    mint = Color(0xFFDCEEEC),
    iconWell = Color(0xFFE7F3F2),
    ok = Color(0xFF177A50),
    okSoft = Color(0xFFD6F1E4),
    wait = Color(0xFFC47B00),
    heroTop = Color(0xFF0B6A66),
    heroMid = Color(0xFF155A6A),
    heroEnd = Color(0xFF1B4060),
    offTop = Color(0xFFF7FBFA),
    offEnd = Color(0xFFEEF3F5),
    heroInk = Color(0xFFFFFFFF),
    heroMuted = Color(0xC7FFFFFF),
    heroGlass = Color(0x24FFFFFF),
    heroGlassLine = Color(0x2EFFFFFF),
    heroGlow = Color(0x29FFFFFF),
    linkGlow = Color(0xB37EE7DE),
    liveDot = Color(0xFF7CFFC8),
    idleDot = Color(0xFFB0BEC2),
    heroButton = Color(0xFFFFFFFF),
    heroButtonInk = Color(0xFF0C6B67),
    indigoWell = Color(0xFFE6EEF4),
    indigoInk = Color(0xFF1C3F62),
    amberWell = Color(0xFFF8EEDB),
    amberInk = Color(0xFF8A5A10),
    roseWell = Color(0xFFF6E6EA),
    roseInk = Color(0xFF8A3D4A),
    filePdf = Color(0xFFC44A3A),
    fileNote = Color(0xFF0C6B67),
    filePhoto = Color(0xFFC4842A),
    fileOther = Color(0xFF1C3F62),
    fileInk = Color(0xFFFFFFFF),
    fileAudio = Color(0xFF7A5AC8),
    fileDoc = Color(0xFF2F6FD0),
    fileLink = Color(0xFF8A6A2A),
    fileClip = Color(0xFF3A5BA8),
    photoSky = Color(0xFF7EB6D4),
    photoGrass = Color(0xFF6FA36A),
    photoSun = Color(0xFFFFE9B8),
    switchOff = Color(0xFFC5D2D4),
    switchThumbOn = Color(0xFFFFFFFF),
    avatars = listOf(
        Color(0xFF0C6B67), Color(0xFF3A5BA8), Color(0xFFB0681E), Color(0xFFA8455E),
        Color(0xFF6A4FB0), Color(0xFF2E7F7A), Color(0xFF6E7A2A),
    ),
)

val DarkBridge = BridgeColors(
    dark = true,
    bg = Color(0xFF0B1216),
    card = Color(0xFF171F25),
    ink = Color(0xFFE8EEF1),
    muted = Color(0xFF8C9BA3),
    faint = Color(0xFF6A7A82),
    line = Color(0xFF2A353C),
    teal = Color(0xFF3ECFC4),
    tealDeep = Color(0xFF2BB0A6),
    onTeal = Color(0xFF062321),
    mint = Color(0xFF14302E),
    iconWell = Color(0xFF1D2E2E),
    ok = Color(0xFF3DCF9A),
    okSoft = Color(0xFF14352A),
    wait = Color(0xFFE8C27A),
    heroTop = Color(0xFF0A4A48),
    heroMid = Color(0xFF12394C),
    heroEnd = Color(0xFF152E44),
    offTop = Color(0xFF171F25),
    offEnd = Color(0xFF121A20),
    heroInk = Color(0xFFF2F8F8),
    heroMuted = Color(0xB8E2EEEE),
    heroGlass = Color(0x14FFFFFF),
    heroGlassLine = Color(0x1FFFFFFF),
    heroGlow = Color(0x1AFFFFFF),
    linkGlow = Color(0xB35EEAD4),
    liveDot = Color(0xFF7CFFC8),
    idleDot = Color(0xFF6A7A82),
    heroButton = Color(0xFF3ECFC4),
    heroButtonInk = Color(0xFF062321),
    indigoWell = Color(0xFF1A2833),
    indigoInk = Color(0xFF9BB6CC),
    amberWell = Color(0xFF2A2418),
    amberInk = Color(0xFFE8C27A),
    roseWell = Color(0xFF2A1C22),
    roseInk = Color(0xFFE09AA8),
    filePdf = Color(0xFFC44A3A),
    fileNote = Color(0xFF0C6B67),
    filePhoto = Color(0xFFC4842A),
    fileOther = Color(0xFF2F5A80),
    fileInk = Color(0xFFFFFFFF),
    fileAudio = Color(0xFF7A5AC8),
    fileDoc = Color(0xFF2F6FD0),
    fileLink = Color(0xFF8A6A2A),
    fileClip = Color(0xFF3A5BA8),
    photoSky = Color(0xFF7EB6D4),
    photoGrass = Color(0xFF6FA36A),
    photoSun = Color(0xFFFFE9B8),
    switchOff = Color(0xFF33434A),
    switchThumbOn = Color(0xFF062321),
    avatars = listOf(
        Color(0xFF0C6B67), Color(0xFF3A5BA8), Color(0xFFB0681E), Color(0xFFA8455E),
        Color(0xFF6A4FB0), Color(0xFF2E7F7A), Color(0xFF6E7A2A),
    ),
)

val LocalBridge = staticCompositionLocalOf { LightBridge }

/** The current redesign colours. Read inside a composable. */
object Bridge {
    val colors: BridgeColors
        @Composable get() = LocalBridge.current
}

/** Plus Jakarta Sans, bundled under res/font (SIL Open Font License, see THIRD_PARTY_NOTICES.md). */
val Jakarta = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
)

private val Base = Typography()

private fun TextStyle.jakarta(weight: FontWeight? = null, size: Int? = null, tight: Boolean = false) = copy(
    fontFamily = Jakarta,
    fontWeight = weight ?: fontWeight,
    fontSize = size?.sp ?: fontSize,
    // Jakarta is drawn wide; the mockups use a slightly negative tracking everywhere.
    letterSpacing = if (tight) (-0.025).em else (-0.01).em,
    lineHeight = if (tight) 1.2.em else 1.35.em,
)

val BridgeType = Typography(
    displayLarge = Base.displayLarge.jakarta(FontWeight.Bold, tight = true),
    displayMedium = Base.displayMedium.jakarta(FontWeight.Bold, tight = true),
    displaySmall = Base.displaySmall.jakarta(FontWeight.Bold, tight = true),
    headlineLarge = Base.headlineLarge.jakarta(FontWeight.Bold, tight = true),
    headlineMedium = Base.headlineMedium.jakarta(FontWeight.Bold, 24, tight = true),
    headlineSmall = Base.headlineSmall.jakarta(FontWeight.Bold, 22, tight = true),
    titleLarge = Base.titleLarge.jakarta(FontWeight.Bold, 20, tight = true),
    titleMedium = Base.titleMedium.jakarta(FontWeight.Bold, 16, tight = true),
    titleSmall = Base.titleSmall.jakarta(FontWeight.SemiBold, 14),
    bodyLarge = Base.bodyLarge.jakarta(FontWeight.Medium, 16),
    bodyMedium = Base.bodyMedium.jakarta(FontWeight.Medium, 14),
    bodySmall = Base.bodySmall.jakarta(FontWeight.Medium, 12),
    labelLarge = Base.labelLarge.jakarta(FontWeight.Bold, 15),
    labelMedium = Base.labelMedium.jakarta(FontWeight.SemiBold, 12),
    labelSmall = Base.labelSmall.jakarta(FontWeight.SemiBold, 11),
)

/** Fixed schemes only. DYNAMIC stays false so the wallpaper colour is never applied. */
object BridgeScheme {
    const val DYNAMIC = false
}

object BridgeTokens {
    val s0 = 0.dp
    val s1 = 1.dp
    val s2 = 2.dp
    val s4 = 4.dp
    val s6 = 6.dp
    val s8 = 8.dp
    val s10 = 10.dp
    val s12 = 12.dp
    val s14 = 14.dp
    val s16 = 16.dp
    val s20 = 20.dp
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

    // Redesign (round A). Sizes follow the approved mockups, about 10% larger for reading.
    val topBar = 56.dp
    val brandMark = 30.dp
    val brandRadius = 9.dp
    val heroRadius = 24.dp
    val heroPad = 16.dp
    val deviceRadius = 16.dp
    val deviceGlyph = 32.dp
    val bridgeWidth = 56.dp
    val lock = 28.dp
    val lockIcon = 15.dp
    val lockRing = 4.dp
    val wire = 2.dp
    val wireDash = 4.dp
    val statusDot = 9.dp
    val dotRing = 4.dp
    val heroButton = 50.dp
    val buttonRadius = 14.dp
    val buttonIcon = 19.dp
    val tileRadius = 18.dp
    val tileMin = 92.dp
    val well = 34.dp
    val wellRadius = 10.dp
    val wellIcon = 19.dp
    val listRadius = 20.dp
    val rowMin = 60.dp
    val fileIcon = 40.dp
    val fileRadius = 12.dp
    val fileGlyph = 20.dp
    val stepBadge = 28.dp
    val stepRadius = 9.dp
    val hairline = 1.dp
    val navIcon = 24.dp
    val noteMin = 112.dp
    val progressBar = 8.dp
    val glow = 220.dp
    val heroTitle = 24.sp
    val heroMeta = 13.sp
    val deviceName = 13.sp
    val deviceSub = 11.sp
    val tileTitle = 15.sp
    val tileSub = 12.sp
    val section = 15.sp
    val rowTitle = 15.sp
    val rowSub = 12.sp
    val navLabel = 11.sp
    val brandName = 19.sp
    val pageTitle = 20.sp
    val stepText = 15.sp
    val helpText = 12.sp
    val badgeText = 11.sp
    val dimmed = 0.5f

    // Redesign (round B): the remaining phone pages.
    val titleBig = 24.sp
    val topAction = 44.dp
    val chip = 34.dp
    val chipRadius = 17.dp
    val chipText = 13.sp
    val field = 46.dp
    val fieldRadius = 15.dp
    val fieldText = 15.sp
    val avatar = 44.dp
    val avatarSmall = 40.dp
    val avatarText = 15.sp
    val fab = 58.dp
    val fabRadius = 19.dp
    val dirBox = 28.dp
    val dirRadius = 9.dp
    val dirIcon = 15.dp
    val groupLabel = 12.sp
    val rowTime = 12.sp
    val countBadge = 22.dp
    val unread = 8.dp
    val bigWell = 56.dp
    val bigWellRadius = 17.dp
    val bigWellIcon = 28.dp
    val bigRowRadius = 22.dp
    val bigRowMin = 94.dp
    val bigRowTitle = 17.sp
    val bigRowSub = 12.5.sp
    val chevron = 20.dp
    val settingRowMin = 58.dp
    val settingTitle = 15.sp
    val settingSub = 12.sp
    val bannerRadius = 16.dp
    val bannerText = 14.sp
    val liveDot = 8.dp
    val liveRing = 3.dp
    val footText = 12.sp
    val bubbleRadius = 19.dp
    val bubbleTail = 6.dp
    val bubbleText = 15.sp
    val bubbleTime = 11.sp
    val bubbleMax = 0.78f
    val composer = 48.dp
    val dayText = 12.sp
    val pad = 300.dp
    val padRadius = 26.dp
    val padDotGap = 22.dp
    val padDot = 1.4.dp
    val padIcon = 36.dp
    val padTitle = 16.sp
    val padHint = 13.sp
    val padButton = 54.dp
    val art = 52.dp
    val artRadius = 14.dp
    val ctrl = 38.dp
    val ctrlPlay = 44.dp
    val ctrlIcon = 17.dp
    val segment = 38.dp
    val segmentRadius = 14.dp
    val segmentInner = 11.dp
    val switchScale = 0.82f
    val mirrorDevice = 66.dp
    val mirrorDeviceRadius = 20.dp
    val mirrorGlyph = 32.dp
    val mirrorWire = 56.dp
    val mirrorTitle = 22.sp
    val trackHint = 13.sp
    val sliderKnob = 20.dp
    val sliderRing = 3.dp
    val sliderTrack = 6.dp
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
    val bridge = if (colors == DarkColors) DarkBridge else LightBridge
    CompositionLocalProvider(LocalBridge provides bridge) {
        MaterialTheme(colorScheme = colors, typography = BridgeType) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                PhoneShell(model, actions)
            }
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
                    BridgeTop(model, actions, wide = true)
                    Box(Modifier.weight(1f)) { PageHost(model, actions, animate) }
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = { BridgeTop(model, actions, wide = false) },
                // A Texts conversation has its own composer at the bottom, like the mockup, so the bar steps aside.
                bottomBar = { if (!(model.page == Page.Messages && model.smsThread != null)) BridgeBar(model) },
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
    val inThread = model.page == Page.Messages && model.smsThread != null
    BackHandler(enabled = inThread || model.page.underMore()) {
        if (inThread) model.smsThread = null else model.page = Page.More
    }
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
        Page.More -> MorePage(model, actions)
    }
}

/** Top bar. Home shows the brand; other pages show their title, page buttons, and one short link line. */
@Composable
private fun BridgeTop(model: PhoneModel, actions: PhoneActions, wide: Boolean) {
    val c = Bridge.colors
    val page = model.page
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = BridgeTokens.s16)
            .heightIn(min = BridgeTokens.topBar),
        verticalArrangement = Arrangement.Center,
    ) {
        if (page == Page.Home) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10),
                modifier = Modifier.semantics(mergeDescendants = true) { heading() },
            ) {
                BrandMark()
                Text(
                    "BridgeLink",
                    color = c.ink,
                    fontFamily = Jakarta,
                    fontWeight = FontWeight.Bold,
                    fontSize = BridgeTokens.brandName,
                    letterSpacing = (-0.03).em,
                )
            }
        } else if (page == Page.Messages && model.smsThread != null) {
            ThreadTop(model)
        } else {
            val sub = page.underMore() && !wide
            Row(Modifier.fillMaxWidth().padding(top = BridgeTokens.s4), verticalAlignment = Alignment.CenterVertically) {
                if (sub) BackButton("Back to More", "top-back") { model.page = Page.More }
                Text(
                    page.header(),
                    color = c.ink,
                    fontFamily = Jakarta,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (sub) BridgeTokens.pageTitle else BridgeTokens.titleBig,
                    letterSpacing = (-0.035).em,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TopActions(model, actions)
            }
            if (page.showsLinkLine()) {
                Box(Modifier.padding(top = BridgeTokens.s0, bottom = BridgeTokens.s8)) {
                    LinkStrip(model, "link-state", compact = true)
                }
            } else {
                Box(Modifier.height(BridgeTokens.s4))
            }
        }
    }
}

@Composable
private fun navColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = Bridge.colors.teal,
    selectedTextColor = Bridge.colors.teal,
    indicatorColor = Bridge.colors.mint,
    unselectedIconColor = Bridge.colors.muted,
    unselectedTextColor = Bridge.colors.muted,
)

@Composable
private fun NavLabel(text: String) {
    Text(text, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.navLabel, maxLines = 1)
}

@Composable
private fun BridgeBar(model: PhoneModel) {
    val c = Bridge.colors
    val primary = listOf(Page.Home, Page.Send, Page.Notifications, Page.Messages, Page.More)
    Column {
        Box(Modifier.fillMaxWidth().height(BridgeTokens.hairline).background(c.line))
        NavigationBar(containerColor = c.card, tonalElevation = BridgeTokens.s0) {
            primary.forEach { page ->
                NavigationBarItem(
                    selected = model.page == page || (page == Page.More && model.page.underMore()),
                    onClick = {
                        if (page == Page.Messages && model.page == Page.Messages) model.smsThread = null
                        model.page = page
                    },
                    icon = { LineIcon(page.icon(), page.title, LocalContentColor.current) },
                    label = { NavLabel(page.label) },
                    colors = navColors(),
                    modifier = Modifier.testTag("nav-" + page.name.lowercase()),
                )
            }
        }
    }
}

@Composable
private fun BridgeRail(model: PhoneModel) {
    val c = Bridge.colors
    Row {
        NavigationRail(
            containerColor = c.card,
            header = { BrandMark() },
        ) {
            Page.entries.filter { it != Page.More }.forEach { page ->
                NavigationRailItem(
                    selected = model.page == page,
                    onClick = { model.page = page },
                    icon = { LineIcon(page.icon(), page.title, LocalContentColor.current) },
                    label = { NavLabel(page.label) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = c.teal,
                        selectedTextColor = c.teal,
                        indicatorColor = c.mint,
                        unselectedIconColor = c.muted,
                        unselectedTextColor = c.muted,
                    ),
                    modifier = Modifier.testTag("nav-" + page.name.lowercase()),
                )
            }
        }
        Box(Modifier.fillMaxHeight().width(BridgeTokens.hairline).background(c.line))
    }
}

/** The title in the top bar. Send reads "Send to Mac"; Alerts and Texts use their short names like the mockups. */
fun Page.header(): String = when (this) {
    Page.Send -> "Send to Mac"
    Page.Notifications, Page.Messages -> label
    else -> title
}

/** Pages reached from More. They show a back arrow to More. */
fun Page.underMore(): Boolean = this == Page.Files || this == Page.Remote || this == Page.Mirror || this == Page.History || this == Page.Settings

/** More and Alerts show the link in a banner and Settings in its first row, so the top bar skips it there. */
fun Page.showsLinkLine(): Boolean = this != Page.Home && this != Page.More && this != Page.Notifications && this != Page.Settings

@DrawableRes
fun Page.icon(): Int = when (this) {
    Page.Home -> R.drawable.lc_house
    Page.Send -> R.drawable.lc_send
    Page.Notifications -> R.drawable.lc_bell
    Page.Messages -> R.drawable.lc_message_square
    Page.Files -> R.drawable.lc_folder
    Page.History -> R.drawable.lc_history
    Page.Remote -> R.drawable.lc_mouse_pointer_2
    Page.Mirror -> R.drawable.lc_cast
    Page.Settings -> R.drawable.lc_settings
    Page.More -> R.drawable.lc_ellipsis
}
