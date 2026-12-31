package com.pmpmastery.ai.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pmpmastery.ai.R
import com.pmpmastery.ai.app.AppContainer
import kotlinx.coroutines.flow.Flow

val LocalApp = staticCompositionLocalOf<AppContainer> { error("No app container") }
/** Where screens go next. Every screen gets this and never the navigation library itself. */
class Nav(val go: (String) -> Unit, val back: () -> Unit, val top: (String) -> Unit, val menu: () -> Unit, val swap: (String) -> Unit)
val LocalNav = staticCompositionLocalOf<Nav> { error("No navigation") }

@Composable inline fun <reified T : ViewModel> vm(key: String? = null, crossinline make: (AppContainer) -> T): T { val a = LocalApp.current; return viewModel(key = key, factory = viewModelFactory { initializer { make(a) } }) }
@Composable fun <T> Flow<T>.state(initial: T): State<T> = collectAsStateWithLifecycle(initial)

@Composable fun Ico(@DrawableRes id: Int, label: String? = null, size: Dp = 22.dp, tint: Color = LocalContentColor.current, modifier: Modifier = Modifier) = Icon(painterResource(id), label, modifier.size(size), tint)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(title: String, root: Boolean = false, actions: @Composable RowScope.() -> Unit = {}, bottom: @Composable () -> Unit = {}, onBack: (() -> Unit)? = null, body: LazyListScope.() -> Unit) {
    val nav = LocalNav.current
    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom), bottomBar = bottom, topBar = { Bar(title, root, onBack ?: nav.back, actions) }) { p ->
        LazyColumn(Modifier.fillMaxSize().padding(p).imePadding().testTag("list"), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = body)
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Bar(title: String, root: Boolean, back: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val nav = LocalNav.current
    TopAppBar(title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }, navigationIcon = { if (root) IconButton(nav.menu) { Ico(R.drawable.i_menu, "Open menu") } else IconButton(back) { Ico(R.drawable.i_arrow_left, "Back") } }, actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background))
}

@Composable fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, color: Color = MaterialTheme.colorScheme.surfaceContainerLowest, border: Boolean = true, pad: Dp = 16.dp, gap: Dp = 8.dp, content: @Composable ColumnScope.() -> Unit) {
    val s = MaterialTheme.shapes.medium
    Column(modifier.fillMaxWidth().clip(s).background(color).then(if (border) Modifier.border(1.dp, ink.line, s) else Modifier).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(pad), Arrangement.spacedBy(gap), content = content)
}
@Composable fun Head(text: String, action: String? = null, onAction: () -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); if (action != null) TextButton(onAction, contentPadding = PaddingValues(8.dp, 0.dp)) { Text(action) } }
@Composable fun Muted(text: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium, align: TextAlign? = null) = Text(text, modifier, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)
@Composable fun Line() = HorizontalDivider(color = ink.line)

@Composable fun Item(title: String, sub: String? = null, @DrawableRes icon: Int? = null, tint: Color = MaterialTheme.colorScheme.primary, trailing: String? = null, maxLines: Int = 2, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).heightIn(min = 52.dp).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    if (icon != null) Ico(icon, tint = tint)
    Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleSmall, maxLines = maxLines, overflow = TextOverflow.Ellipsis); if (sub != null) Muted(sub, style = MaterialTheme.typography.bodySmall) }
    if (trailing != null) Muted(trailing, style = MaterialTheme.typography.labelLarge)
    Ico(R.drawable.i_chevron_right, size = 18.dp, tint = MaterialTheme.colorScheme.outline)
}
@Composable fun Primary(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, @DrawableRes icon: Int? = null, onClick: () -> Unit) = Button(onClick, modifier.heightIn(min = 48.dp), enabled, shape = MaterialTheme.shapes.small) { if (icon != null) { Ico(icon, size = 18.dp); Spacer(Modifier.width(8.dp)) }; Text(text, textAlign = TextAlign.Center) }
@Composable fun Second(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, @DrawableRes icon: Int? = null, onClick: () -> Unit) = OutlinedButton(onClick, modifier.heightIn(min = 48.dp), enabled, shape = MaterialTheme.shapes.small, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), contentPadding = PaddingValues(14.dp, 8.dp)) { if (icon != null) { Ico(icon, size = 18.dp); Spacer(Modifier.width(8.dp)) }; Text(text, textAlign = TextAlign.Center) }
@Composable fun Tag(text: String, bg: Color = MaterialTheme.colorScheme.surfaceContainerHighest, fg: Color = MaterialTheme.colorScheme.onSurfaceVariant) = Text(text, Modifier.clip(RoundedCornerShape(5.dp)).background(bg).padding(7.dp, 3.dp), style = MaterialTheme.typography.labelMedium, color = fg)
@Composable fun Chip(text: String, on: Boolean, onClick: () -> Unit) = FilterChip(on, onClick, { Text(text) }, leadingIcon = if (on) { { Ico(R.drawable.i_check, size = 16.dp) } } else null, shape = MaterialTheme.shapes.small, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer, selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer))
@OptIn(ExperimentalLayoutApi::class)
@Composable fun <T> Picks(label: String, all: List<T>, on: Set<T>, name: (T) -> String, toggle: (T) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { Text(label, style = MaterialTheme.typography.titleSmall); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { all.forEach { Chip(name(it), it in on) { toggle(it) } } } }
@Composable fun Switchy(title: String, sub: String? = null, on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Switch) { set(!on) }.padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleSmall); if (sub != null) Muted(sub, style = MaterialTheme.typography.bodySmall) }; Switch(on, set) }
@Composable fun Choice(title: String, sub: String? = null, on: Boolean, set: () -> Unit) = Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.RadioButton, onClick = set).padding(vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { RadioButton(on, null, Modifier.padding(6.dp)); Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.bodyLarge); if (sub != null) Muted(sub, style = MaterialTheme.typography.bodySmall) } }
@Composable fun Empty(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) = Column(Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) { Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center); Muted(text, align = TextAlign.Center); if (action != null) Primary(action, onClick = onAction) }
@Composable fun Notice(text: String, bg: Color = ink.goldSoft, @DrawableRes icon: Int = R.drawable.i_circle_alert) = Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(bg).padding(12.dp), Arrangement.spacedBy(10.dp)) { Ico(icon, size = 18.dp, tint = MaterialTheme.colorScheme.onSurface); Text(text, style = MaterialTheme.typography.bodyMedium) }
@Composable fun Ask(title: String, text: String, yes: String, no: String = "Cancel", danger: Boolean = false, onNo: () -> Unit, onYes: () -> Unit) = AlertDialog(onNo, { TextButton(onYes, colors = if (danger) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors()) { Text(yes) } }, dismissButton = { TextButton(onNo) { Text(no) } }, title = { Text(title, style = MaterialTheme.typography.titleLarge) }, text = { Text(text) })
@Composable fun Waiting(text: String = "Loading") = Row(Modifier.fillMaxWidth().padding(24.dp), Arrangement.Center, Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp); Spacer(Modifier.width(12.dp)); Muted(text) }
@Composable fun Entry(value: String, set: (String) -> Unit, label: String, modifier: Modifier = Modifier, lines: Int = 1, number: Boolean = false, error: String? = null, done: (() -> Unit)? = null) = OutlinedTextField(value, set, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = lines == 1, minLines = lines, isError = error != null, supportingText = error?.let { { Text(it) } }, shape = MaterialTheme.shapes.small,
    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = if (number) androidx.compose.ui.text.input.KeyboardType.Decimal else androidx.compose.ui.text.input.KeyboardType.Text, imeAction = if (done != null) androidx.compose.ui.text.input.ImeAction.Done else androidx.compose.ui.text.input.ImeAction.Default), keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { done?.invoke() }))
@Composable fun Letter(text: String, bg: Color, fg: Color, square: Boolean = false) = Box(Modifier.size(28.dp).clip(if (square) RoundedCornerShape(7.dp) else CircleShape).background(bg), Alignment.Center) { Text(text, style = MaterialTheme.typography.labelLarge, color = fg) }

/** Understands **bold** and nothing else, which is all the notes use. */
fun rich(s: String): AnnotatedString = buildAnnotatedString { s.split("**").forEachIndexed { i, p -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(p) } else append(p) } }
@Composable fun Reading(text: String, modifier: Modifier = Modifier) = Text(rich(text), modifier, style = readingStyle)

fun pct(x: Double) = "${Math.round(x * 100)}%"
fun clock(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }
fun span(ms: Long): String { val m = ms / 60000; return when { ms < 60000 -> "${ms / 1000} s"; m < 60 -> "$m min"; else -> "${m / 60} h ${m % 60} min" } }
fun plural(n: Int, one: String, many: String = one + "s") = "$n ${if (n == 1) one else many}"
