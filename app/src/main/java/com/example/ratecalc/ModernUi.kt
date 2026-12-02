package com.example.ratecalc

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The "modern gradient" look: blue gradient header, soft white cards, gradient total bar, floating bottom bar.

private val BlueDark = Color(0xFF1B3FD0)
private val BlueMid = Color(0xFF2F6BF0)
private val BlueLight = Color(0xFF5AA9FF)

/** Round translucent button used on the gradient header. */
@Composable
fun HeaderIcon(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.padding(start = 8.dp).size(42.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun GradientHeader(
    title: String,
    subtitle: String,
    onCalendar: () -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(Brush.linearGradient(listOf(BlueDark, BlueMid, BlueLight)))
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.10f), radius = size.width * 0.35f, center = Offset(size.width * 0.95f, 0f))
                drawCircle(Color.White.copy(alpha = 0.07f), radius = size.width * 0.28f, center = Offset(size.width * 0.1f, size.height))
            }
    ) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 26.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.18f))
                    .clickable(onClick = onCalendar),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.DateRange, "Change date", tint = Color.White) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, maxLines = 1)
            }
            actions()
        }
    }
}

/** Three lines with knobs, drawn by hand (the icon is not in the small icon set). */
@Composable
fun TuneIcon(tint: Color) {
    Canvas(Modifier.size(24.dp)) {
        val stroke = 2.dp.toPx()
        val y1 = size.height * 0.32f
        val y2 = size.height * 0.68f
        drawLine(tint, Offset(0f, y1), Offset(size.width, y1), strokeWidth = stroke)
        drawLine(tint, Offset(0f, y2), Offset(size.width, y2), strokeWidth = stroke)
        drawCircle(tint, radius = 3.8.dp.toPx(), center = Offset(size.width * 0.68f, y1))
        drawCircle(tint, radius = 3.8.dp.toPx(), center = Offset(size.width * 0.32f, y2))
    }
}

/** Search bar with a round button on the right (its menu holds Undo and Redo). */
@Composable
fun ModernSearchRow(query: String, onQuery: (String) -> Unit, undo: UndoUi, focusRequester: FocusRequester) {
    var menuOpen by remember { mutableStateOf(false) }
    val barShape = RoundedCornerShape(28.dp)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).height(54.dp)
                .shadow(5.dp, barShape, ambientColor = Color(0x331B3FD0), spotColor = Color(0x331B3FD0))
                .clip(barShape)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = TextStyle(fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text("Search Products...", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        inner()
                    }
                }
            )
            if (query.isNotEmpty()) {
                Box(Modifier.size(32.dp).clip(CircleShape).clickable { onQuery("") }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Close, "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Box {
            Box(
                Modifier.size(54.dp)
                    .shadow(5.dp, CircleShape, ambientColor = Color(0x331B3FD0), spotColor = Color(0x331B3FD0))
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable { menuOpen = true },
                contentAlignment = Alignment.Center
            ) { TuneIcon(MaterialTheme.colorScheme.primary) }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Undo") },
                    enabled = undo.canUndo,
                    onClick = { menuOpen = false; undo.onUndo() }
                )
                DropdownMenuItem(
                    text = { Text("Redo") },
                    enabled = undo.canRedo,
                    onClick = { menuOpen = false; undo.onRedo() }
                )
            }
        }
    }
}

/** White rounded card with a soft blue shadow. */
@Composable
fun SoftCard(onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    var m = Modifier.fillMaxWidth()
        .shadow(6.dp, shape, ambientColor = Color(0x331B3FD0), spotColor = Color(0x331B3FD0))
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Row(m.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

/** Violet capsule: used for tablets, both "Normal" and "CC" products. */
@Composable
private fun TabletPicture() {
    Canvas(Modifier.size(30.dp)) {
        rotate(-40f) {
            val h = size.height * 0.46f
            val top = (size.height - h) / 2f
            val corner = CornerRadius(h / 2f, h / 2f)
            drawRoundRect(Color(0xFF7C4DDB), Offset(0f, top), Size(size.width, h), corner)
            clipRect(left = size.width / 2f) {
                drawRoundRect(Color(0xFFE4D8FF), Offset(0f, top), Size(size.width, h), corner)
            }
            drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(size.width * 0.14f, top + h * 0.14f), Size(size.width * 0.72f, h * 0.2f), CornerRadius(h / 6f, h / 6f))
        }
    }
}

/** Green jar with a lid and a label: used for products sold as "Pot". */
@Composable
private fun PotPicture() {
    Canvas(Modifier.size(30.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(Color(0xFF2E9E5B), Offset(w * 0.2f, h * 0.06f), Size(w * 0.6f, h * 0.2f), CornerRadius(3.dp.toPx()))
        drawRoundRect(Color(0xFF6FD08C), Offset(w * 0.1f, h * 0.24f), Size(w * 0.8f, h * 0.68f), CornerRadius(8.dp.toPx()))
        drawRoundRect(Color.White.copy(alpha = 0.9f), Offset(w * 0.26f, h * 0.46f), Size(w * 0.48f, h * 0.28f), CornerRadius(3.dp.toPx()))
    }
}

/** Round pastel badge: a tablet picture (Normal and CC products) or a pot picture (Pot products). */
@Composable
fun ProductAvatar(p: Product) {
    val pot = Calc.stockIsPot(p)
    Box(
        Modifier.size(56.dp).clip(CircleShape).background(if (pot) Color(0xFFE6F8DD) else Color(0xFFF1E6FF)),
        contentAlignment = Alignment.Center
    ) { if (pot) PotPicture() else TabletPicture() }
}

@Composable
private fun WalletIcon() {
    Canvas(Modifier.size(26.dp)) {
        val stroke = 2.dp.toPx()
        drawRoundRect(
            Color.White,
            topLeft = Offset(0f, size.height * 0.2f),
            size = Size(size.width, size.height * 0.66f),
            cornerRadius = CornerRadius(5.dp.toPx()),
            style = Stroke(stroke)
        )
        drawRoundRect(
            Color.White,
            topLeft = Offset(size.width * 0.52f, size.height * 0.42f),
            size = Size(size.width * 0.48f, size.height * 0.26f),
            cornerRadius = CornerRadius(4.dp.toPx())
        )
    }
}

@Composable
private fun PillButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.22f else 0.10f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White.copy(alpha = if (enabled) 1f else 0.5f), fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** Blue gradient Grand Total card; the number still rolls like the old odometer. */
@Composable
fun GradientTotalBar(
    total: Double,
    showHistoryButton: Boolean,
    clearLabel: String,
    canSave: Boolean,
    onHistory: () -> Unit,
    onClear: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .shadow(8.dp, shape, ambientColor = Color(0x551B3FD0), spotColor = Color(0x551B3FD0))
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(BlueDark, BlueMid)))
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { WalletIcon() }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Grand Total", color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp)
                OdometerText(money(total), fontSize = 28.sp, color = Color.White)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showHistoryButton) PillButton("History", canSave, onHistory)
                PillButton(clearLabel, true, onClear)
            }
        }
    }
}

/** Floating rounded bottom bar with the three tabs. */
@Composable
fun FloatingNav(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("Calculate", "CC", "History")
    val icons = listOf(Icons.Default.ShoppingCart, Icons.Default.Star, Icons.Default.DateRange)
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (i in labels.indices) {
                val on = i == selected
                val tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(26.dp))
                        .background(if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { onSelect(i) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icons[i], null, tint = tint)
                    Text(labels[i], fontSize = 12.sp, color = tint, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}
