package app.bridgelink.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.bridgelink.android.R

/** File type for the coloured badge in activity rows. Pure, so the unit test can run it. */
enum class FileKind { PDF, PHOTO, AUDIO, VIDEO, ARCHIVE, DOC, NOTE, LINK, CLIP, OTHER }

object FileKinds {
    fun of(name: String): FileKind {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "pdf" -> FileKind.PDF
            "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp" -> FileKind.PHOTO
            "mp3", "m4a", "aac", "wav", "flac", "ogg" -> FileKind.AUDIO
            "mp4", "mov", "mkv", "webm", "avi", "3gp" -> FileKind.VIDEO
            "zip", "rar", "7z", "tar", "gz" -> FileKind.ARCHIVE
            "txt", "md", "doc", "docx", "rtf", "pages", "odt", "csv", "xls", "xlsx", "key", "ppt", "pptx" -> FileKind.DOC
            else -> FileKind.OTHER
        }
    }

    /** The badge for a History row: files by their name, then photo, link, clipboard, or note. */
    fun forHistory(kind: String, title: String): FileKind = when (kind) {
        "file" -> of(title)
        "scan" -> FileKind.PDF
        "photo" -> FileKind.PHOTO
        "link" -> FileKind.LINK
        "clip", "clipboard" -> FileKind.CLIP
        else -> FileKind.NOTE
    }

    @DrawableRes
    fun icon(kind: FileKind): Int = when (kind) {
        FileKind.PDF, FileKind.DOC -> R.drawable.lc_file_text
        FileKind.PHOTO -> R.drawable.lc_image
        FileKind.AUDIO -> R.drawable.lc_file_audio
        FileKind.VIDEO -> R.drawable.lc_file_video_camera
        FileKind.ARCHIVE -> R.drawable.lc_file_archive
        FileKind.NOTE -> R.drawable.lc_sticky_note
        FileKind.LINK -> R.drawable.lc_link
        FileKind.CLIP -> R.drawable.lc_clipboard_list
        FileKind.OTHER -> R.drawable.lc_file
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, actionTag: String = "", onAction: () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = BridgeTokens.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            title,
            color = Bridge.colors.ink,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Bold,
            fontSize = BridgeTokens.section,
            modifier = Modifier.semantics { heading() },
        )
        if (action != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = BridgeTokens.buttonMin).then(if (actionTag.isEmpty()) Modifier else Modifier.testTag(actionTag)),
            ) {
                Text(action, color = Bridge.colors.teal, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.rowSub)
            }
        }
    }
}

/** A tinted rounded square holding one line icon. */
@Composable
fun IconWell(@DrawableRes res: Int, well: Color, ink: Color) {
    Box(
        modifier = Modifier.size(BridgeTokens.well).clip(RoundedCornerShape(BridgeTokens.wellRadius)).background(well),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(res, null, ink, BridgeTokens.wellIcon)
    }
}

@Composable
private fun cardBorder(): BorderStroke {
    val c = Bridge.colors
    return BorderStroke(BridgeTokens.hairline, if (c.dark) c.line else c.ink.copy(alpha = 0.05f))
}

/** A quick-action tile: icon well, title, one short line. The whole tile is the button. */
@Composable
fun ActionTile(
    @DrawableRes icon: Int,
    well: Color,
    ink: Color,
    title: String,
    line: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
) {
    val c = Bridge.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BridgeTokens.tileRadius),
        color = c.card,
        border = cardBorder(),
        modifier = modifier.heightIn(min = BridgeTokens.tileMin).testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s12)
                .alpha(if (dimmed) BridgeTokens.dimmed else 1f),
            verticalArrangement = Arrangement.spacedBy(BridgeTokens.s2),
        ) {
            IconWell(icon, well, ink)
            Box(Modifier.height(BridgeTokens.s4))
            Text(title, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.tileTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(line, color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.tileSub, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Two tiles side by side. */
@Composable
fun TileRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12), content = content)
}

/** White rounded card for lists and forms. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(BridgeTokens.listRadius),
        color = Bridge.colors.card,
        border = cardBorder(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(content = content)
    }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = BridgeTokens.s14).height(BridgeTokens.hairline).background(Bridge.colors.line))
}

/** Coloured file badge: red PDF, blue document, teal note, purple audio, a small landscape for photos. */
@Composable
fun FileBadge(kind: FileKind) {
    val c = Bridge.colors
    val fill = when (kind) {
        FileKind.PDF -> c.filePdf
        FileKind.DOC -> c.fileDoc
        FileKind.NOTE -> c.fileNote
        FileKind.AUDIO -> c.fileAudio
        FileKind.LINK -> c.fileLink
        FileKind.CLIP -> c.fileClip
        FileKind.PHOTO, FileKind.VIDEO -> c.filePhoto
        else -> c.fileOther
    }
    val shape = RoundedCornerShape(BridgeTokens.fileRadius)
    if (kind == FileKind.PHOTO) {
        Canvas(Modifier.size(BridgeTokens.fileIcon).clip(shape)) {
            drawRect(c.photoSky, size = Size(size.width, size.height * 0.46f))
            drawRect(c.photoGrass, topLeft = Offset(0f, size.height * 0.46f), size = Size(size.width, size.height * 0.54f))
            drawCircle(c.photoSun, radius = size.width * 0.18f, center = Offset(size.width * 0.3f, size.height * 0.4f))
        }
        return
    }
    Box(
        modifier = Modifier.size(BridgeTokens.fileIcon).clip(shape).background(fill),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(FileKinds.icon(kind), null, c.fileInk, BridgeTokens.fileGlyph)
    }
}

/** One activity row: badge, title, one muted line, optional trailing control. */
@Composable
fun ActivityRow(
    kind: FileKind,
    title: String,
    line: String,
    tag: String = "",
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = Bridge.colors
    val base = Modifier.fillMaxWidth().heightIn(min = BridgeTokens.rowMin)
    val tagged = if (tag.isEmpty()) base else base.testTag(tag)
    val body: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s10),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
        ) {
            FileBadge(kind)
            Column(Modifier.weight(1f)) {
                Text(title, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(line, color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.rowSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (trailing != null) trailing()
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, color = Color.Transparent, modifier = tagged) { body() }
    } else {
        Box(tagged) { body() }
    }
}

/** The one big button on a card: icon plus label, 50 dp tall. */
@Composable
fun PillButton(
    text: String,
    @DrawableRes icon: Int,
    tag: String,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BridgeTokens.buttonRadius),
        color = container,
        contentColor = content,
        modifier = modifier.fillMaxWidth().heightIn(min = BridgeTokens.heroButton).testTag(tag),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s8, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = BridgeTokens.s16, vertical = BridgeTokens.s12),
        ) {
            LineIcon(icon, null, content, BridgeTokens.buttonIcon)
            Text(text, color = content, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.button)
        }
    }
}

/** Scrolling page body for redesigned pages: 16 dp sides, 12 dp between blocks. */
@Composable
fun DesignScroll(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = BridgeTokens.s16, end = BridgeTokens.s16, top = BridgeTokens.s4, bottom = BridgeTokens.s24),
        verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
        content = content,
    )
}

/** The app icon art, used as the Home header logo. */
@Composable
fun BrandMark(size: Dp = BridgeTokens.brandMark) {
    Image(
        bitmap = ImageBitmap.imageResource(R.drawable.brand_mark),
        contentDescription = null,
        filterQuality = FilterQuality.None,
        modifier = Modifier.size(size).clip(RoundedCornerShape(BridgeTokens.brandRadius)),
    )
}

/** One Lucide line icon. Decorative icons pass a null description. */
@Composable
fun LineIcon(@DrawableRes res: Int, description: String?, tint: Color, size: Dp = BridgeTokens.navIcon) {
    Icon(painterResource(res), contentDescription = description, tint = tint, modifier = Modifier.size(size))
}
