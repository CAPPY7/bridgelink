package app.bridgelink.android.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton

@Composable
fun PageScroll(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(BridgeTokens.s24),
        verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
        content = content,
    )
}

@Composable
fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(BridgeTokens.radius)) {
        Column(
            modifier = Modifier.padding(BridgeTokens.s16),
            verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8),
            content = content,
        )
    }
}

@Composable
fun BigButton(
    text: String,
    tag: String = "",
    onClick: () -> Unit,
    tonal: Boolean = false,
    outlined: Boolean = false,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val base = Modifier.fillMaxWidth().heightIn(min = BridgeTokens.buttonMin)
    val modifier = if (tag.isEmpty()) base else base.testTag(tag)
    val label: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
            Text(
                text,
                fontSize = BridgeTokens.button,
                modifier = Modifier.alpha(if (loading) 0f else 1f),
            )
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(BridgeTokens.s16).testTag(if (tag.isEmpty()) "loading" else "$tag-loading"),
                    strokeWidth = BridgeTokens.s4,
                )
            }
        }
    }
    when {
        outlined -> OutlinedButton(onClick = onClick, enabled = enabled && !loading, modifier = modifier) { label() }
        tonal -> FilledTonalButton(onClick = onClick, enabled = enabled && !loading, modifier = modifier) { label() }
        else -> Button(onClick = onClick, enabled = enabled && !loading, modifier = modifier) { label() }
    }
}

@Composable
fun BridgeRow(title: String, selected: Boolean = false, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = BridgeTokens.buttonMin)) {
        Text(
            title,
            modifier = Modifier.fillMaxWidth(),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun BridgeConfirm(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, line: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = BridgeTokens.s32, bottom = BridgeTokens.s12),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8),
    ) {
        Icon(icon, contentDescription = title, modifier = Modifier.size(BridgeTokens.icon), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            line,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun LoadLine(model: PhoneModel, page: String, retry: () -> Unit) {
    val sentence = PageStateCopy.sentence(model.loading == page, model.failed == page)
    if (sentence.isNotEmpty()) {
        Text(sentence, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("state-$page"))
        if (model.failed == page) {
            BigButton("Try again", "retry-$page", retry, tonal = true)
        }
    }
}

@Composable
fun TransferLine(detail: String) {
    if (detail.isEmpty()) return
    Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("transfer-detail"))
}

@Composable
fun ConnectionDot(kind: String) {
    val target = when (kind) {
        "on" -> BridgeTokens.connected
        "wait" -> BridgeTokens.waiting
        else -> BridgeTokens.idle
    }
    val color by animateColorAsState(target, label = "dot")
    Box(Modifier.size(BridgeTokens.dot).clip(CircleShape).background(color))
}

@Composable
fun BatteryCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(BridgeTokens.radius)) {
        Column(Modifier.padding(BridgeTokens.s16), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s4)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = BridgeTokens.bodySmall)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
fun RecentList(lines: List<String>) {
    if (lines.isEmpty()) {
        Text(
            "Nothing yet. Pair with the Mac, then send a note or a file.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
        lines.take(6).forEach { line ->
            Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = BridgeTokens.body)
        }
    }
}

@Composable
internal fun PairCover(model: PhoneModel, actions: PhoneActions) {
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
