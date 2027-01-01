package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.util.Option
import io.github.wskeei.swipegap.util.OptionIcon
import io.github.wskeei.swipegap.util.OptionMenuLabel

@Composable
fun <T> TextMenu(
    modifier: Modifier = Modifier,
    title: String,
    option: Option<T>,
    leadingContent: (@Composable () -> Unit)? = null,
    onOptionChange: ((Option<T>) -> Unit),
) {
    var expanded by remember { mutableStateOf(false) }
    val view = LocalView.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalLiquidGlassAccessibility.current.reduceMotion
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.985f else 1f,
        animationSpec = LiquidGlassMotion.pressSpring(reduced),
        label = "text_menu_press",
    )
    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = source,
                indication = LocalIndication.current,
            ) {
                LiquidGlassHaptics.tapLight(view)
                expanded = true
            }
            .fillMaxWidth().let {
                if (modifier == Modifier) {
                    it.itemPadding()
                } else {
                    it.then(modifier)
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingContent != null) {
                leadingContent()
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = option.label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PerfIcon(
                imageVector = PerfIcon.UnfoldMore,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LiquidGlassDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                option.options.forEach { otherOption ->
                    val selected = otherOption.value == option.value
                    DropdownMenuItem(
                        modifier = if (selected) {
                            Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        } else {
                            Modifier
                        },
                        leadingIcon = if (otherOption is OptionIcon) ({
                            PerfIcon(
                                imageVector = otherOption.icon,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }) else null,
                        trailingIcon = if (selected) ({
                            PerfIcon(
                                imageVector = PerfIcon.Check,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }) else null,
                        text = {
                            val text = if (otherOption is OptionMenuLabel) {
                                otherOption.menuLabel
                            } else {
                                otherOption.label
                            }
                            Text(
                                text = text,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            expanded = false
                            if (otherOption != option) {
                                LiquidGlassHaptics.selectionChip(view)
                                onOptionChange(otherOption)
                            }
                        },
                    )
                }
            }
        }
    }
}