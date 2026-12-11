package com.rankly.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.rankly.app.ui.theme.PoorksColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Card "Bento": superficie arrotondata con bordo sottile, opzionalmente cliccabile o con gradiente.
 */
@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = PoorksColors.Card,
    brush: Brush? = null,
    borderColor: Color = PoorksColors.Outline.copy(alpha = 0.55f),
    borderBrush: Brush? = null,
    shape: Shape = MaterialTheme.shapes.large,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val background = if (brush != null) Modifier.background(brush, shape) else Modifier.background(color, shape)
    val border = if (borderBrush != null) Modifier.border(1.dp, borderBrush, shape) else Modifier.border(1.dp, borderColor, shape)
    val click = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Column(
        modifier = modifier
            .clip(shape)
            .then(background)
            .then(border)
            .then(click)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content
    )
}

/**
 * Raggi a ventaglio come quelli del logo, disegnati dietro al contenuto.
 *
 * @param centerFraction origine dei raggi in frazione della dimensione (0..1).
 */
fun Modifier.sunburst(
    centerFraction: Offset = Offset(0.5f, 0.5f),
    rays: Int = 16,
    alpha: Float = 0.14f,
    colors: List<Color> = listOf(PoorksColors.Sun, PoorksColors.Orange)
): Modifier = drawWithCache {
    val origin = Offset(size.width * centerFraction.x, size.height * centerFraction.y)
    val length = size.maxDimension * 1.6f
    val step = 2.0 * PI / rays
    val halfWidth = step * 0.22
    val paths = List(colors.size) { Path() }
    for (index in 0 until rays) {
        val angle = index * step
        val path = paths[index % colors.size]
        path.moveTo(origin.x, origin.y)
        path.lineTo(
            origin.x + (length * cos(angle - halfWidth)).toFloat(),
            origin.y + (length * sin(angle - halfWidth)).toFloat()
        )
        path.lineTo(
            origin.x + (length * cos(angle + halfWidth)).toFloat(),
            origin.y + (length * sin(angle + halfWidth)).toFloat()
        )
        path.close()
    }
    onDrawBehind {
        paths.forEachIndexed { index, path ->
            drawPath(path = path, color = colors[index].copy(alpha = alpha))
        }
    }
}
