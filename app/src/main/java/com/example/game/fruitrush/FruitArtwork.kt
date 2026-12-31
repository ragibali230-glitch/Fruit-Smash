package com.example.game.fruitrush

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

enum class FruitKind(val displayName: String, val splashColor: Color) {
    BANANA("BANANA", Color(0xFFFFD60A)),
    APPLE("APPLE", Color(0xFFEF233C)),
    MANGO("MANGO", Color(0xFFFF9F1C)),
    GRAPES("GRAPES", Color(0xFF8338EC)),
    STRAWBERRY("STRAWBERRY", Color(0xFFFF2A6D)),
    ORANGE("ORANGE", Color(0xFFFF7B00)),
    WATERMELON("MELON", Color(0xFFFF4D6D)),
    BOMB("BOMB", Color(0xFF2B2D42)),
    ROTTEN("ROTTEN", Color(0xFF6B705C)),
}

@Composable
fun FruitIconCanvas(
    kind: FruitKind,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        when (kind) {
            FruitKind.BANANA -> drawBanana()
            FruitKind.APPLE -> drawApple(rotten = false)
            FruitKind.MANGO -> drawMango()
            FruitKind.GRAPES -> drawGrapes()
            FruitKind.STRAWBERRY -> drawStrawberry()
            FruitKind.ORANGE -> drawOrange()
            FruitKind.WATERMELON -> drawWatermelon()
            FruitKind.BOMB -> drawBomb()
            FruitKind.ROTTEN -> drawApple(rotten = true)
        }
    }
}

private fun DrawScope.drawBanana() {
    val w = size.width
    val h = size.height
    val path = Path().apply {
        moveTo(w * 0.22f, h * 0.72f)
        cubicTo(w * 0.42f, h * 0.90f, w * 0.80f, h * 0.70f, w * 0.82f, h * 0.20f)
        cubicTo(w * 0.72f, h * 0.17f, w * 0.67f, h * 0.23f, w * 0.65f, h * 0.30f)
        cubicTo(w * 0.58f, h * 0.56f, w * 0.38f, h * 0.64f, w * 0.22f, h * 0.62f)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFFF36D), Color(0xFFFFD000), Color(0xFFE5A400)),
            start = Offset(w * 0.2f, h * 0.2f),
            end = Offset(w * 0.85f, h * 0.85f),
        ),
    )
    drawPath(
        path = path,
        color = Color(0xFFC58A00),
        style = Stroke(width = w * 0.03f, cap = StrokeCap.Round),
    )
    // Specular highlight curve
    val shine = Path().apply {
        moveTo(w * 0.34f, h * 0.70f)
        quadraticTo(w * 0.62f, h * 0.64f, w * 0.72f, h * 0.35f)
    }
    drawPath(
        path = shine,
        color = Color.White.copy(alpha = 0.65f),
        style = Stroke(width = w * 0.045f, cap = StrokeCap.Round),
    )
    // Tips
    drawCircle(Color(0xFF6B4423), radius = w * 0.05f, center = Offset(w * 0.21f, h * 0.67f))
    drawRoundRect(
        color = Color(0xFF6B4423),
        topLeft = Offset(w * 0.73f, h * 0.12f),
        size = Size(w * 0.09f, h * 0.11f),
        cornerRadius = CornerRadius(w * 0.03f),
    )
}

private fun DrawScope.drawApple(rotten: Boolean) {
    val w = size.width
    val h = size.height
    val c1 = if (rotten) Color(0xFF8C8755) else Color(0xFFFF5C6C)
    val c2 = if (rotten) Color(0xFF5E613C) else Color(0xFFE01E37)
    val c3 = if (rotten) Color(0xFF3E4027) else Color(0xFF9E0B22)
    val applePath = Path().apply {
        moveTo(w * 0.50f, h * 0.30f)
        cubicTo(w * 0.36f, h * 0.16f, w * 0.12f, h * 0.28f, w * 0.16f, h * 0.58f)
        cubicTo(w * 0.20f, h * 0.84f, w * 0.40f, h * 0.90f, w * 0.50f, h * 0.83f)
        cubicTo(w * 0.60f, h * 0.90f, w * 0.80f, h * 0.84f, w * 0.84f, h * 0.58f)
        cubicTo(w * 0.88f, h * 0.28f, w * 0.64f, h * 0.16f, w * 0.50f, h * 0.30f)
        close()
    }
    drawPath(
        path = applePath,
        brush = Brush.radialGradient(
            colors = listOf(c1, c2, c3),
            center = Offset(w * 0.38f, h * 0.42f),
            radius = w * 0.56f,
        ),
    )
    // Stem
    drawLine(
        color = Color(0xFF6B4423),
        start = Offset(w * 0.50f, h * 0.30f),
        end = Offset(w * 0.54f, h * 0.12f),
        strokeWidth = w * 0.06f,
        cap = StrokeCap.Round,
    )
    // Leaf
    val leaf = Path().apply {
        moveTo(w * 0.52f, h * 0.22f)
        quadraticTo(w * 0.72f, h * 0.08f, w * 0.78f, h * 0.22f)
        quadraticTo(w * 0.66f, h * 0.30f, w * 0.52f, h * 0.22f)
        close()
    }
    drawPath(
        path = leaf,
        color = if (rotten) Color(0xFF535D3C) else Color(0xFF2DC653),
    )
    if (rotten) {
        // Bruise spots & warning X
        drawCircle(Color(0xFF332D1B).copy(alpha = 0.7f), radius = w * 0.10f, center = Offset(w * 0.36f, h * 0.55f))
        drawCircle(Color(0xFF332D1B).copy(alpha = 0.6f), radius = w * 0.08f, center = Offset(w * 0.65f, h * 0.66f))
        drawLine(Color(0xFF251F14), Offset(w * 0.42f, h * 0.42f), Offset(w * 0.58f, h * 0.58f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
        drawLine(Color(0xFF251F14), Offset(w * 0.58f, h * 0.42f), Offset(w * 0.42f, h * 0.58f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
    } else {
        drawOval(
            color = Color.White.copy(alpha = 0.58f),
            topLeft = Offset(w * 0.25f, h * 0.36f),
            size = Size(w * 0.13f, h * 0.22f),
        )
    }
}

private fun DrawScope.drawMango() {
    val w = size.width
    val h = size.height
    rotate(degrees = -22f, pivot = Offset(w * 0.5f, h * 0.55f)) {
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.18f)
            cubicTo(w * 0.86f, h * 0.24f, w * 0.88f, h * 0.78f, w * 0.48f, h * 0.88f)
            cubicTo(w * 0.22f, h * 0.82f, w * 0.16f, h * 0.38f, w * 0.50f, h * 0.18f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFD166), Color(0xFFFF9F1C), Color(0xFFE73C51)),
                start = Offset(w * 0.25f, h * 0.2f),
                end = Offset(w * 0.8f, h * 0.88f),
            ),
        )
        drawOval(
            color = Color.White.copy(alpha = 0.45f),
            topLeft = Offset(w * 0.30f, h * 0.32f),
            size = Size(w * 0.12f, h * 0.24f),
        )
    }
    // Leaf
    val leaf = Path().apply {
        moveTo(w * 0.46f, h * 0.20f)
        quadraticTo(w * 0.68f, h * 0.05f, w * 0.80f, h * 0.22f)
        quadraticTo(w * 0.62f, h * 0.28f, w * 0.46f, h * 0.20f)
        close()
    }
    drawPath(leaf, color = Color(0xFF1EB980))
    drawLine(Color(0xFF6B4423), Offset(w * 0.46f, h * 0.22f), Offset(w * 0.42f, h * 0.11f), strokeWidth = w * 0.05f, cap = StrokeCap.Round)
}

private fun DrawScope.drawGrapes() {
    val w = size.width
    val h = size.height
    drawLine(Color(0xFF5A8F29), Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.28f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
    val leaf = Path().apply {
        moveTo(w * 0.50f, h * 0.20f)
        quadraticTo(w * 0.72f, h * 0.06f, w * 0.76f, h * 0.24f)
        quadraticTo(w * 0.60f, h * 0.28f, w * 0.50f, h * 0.20f)
        close()
    }
    drawPath(leaf, color = Color(0xFF38B000))

    val r = w * 0.145f
    val centers = listOf(
        Offset(w * 0.34f, h * 0.38f),
        Offset(w * 0.50f, h * 0.36f),
        Offset(w * 0.66f, h * 0.38f),
        Offset(w * 0.41f, h * 0.56f),
        Offset(w * 0.59f, h * 0.56f),
        Offset(w * 0.50f, h * 0.74f),
    )
    centers.forEach { c ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFC77DFF), Color(0xFF7B2CBF), Color(0xFF480CA8)),
                center = Offset(c.x - r * 0.3f, c.y - r * 0.35f),
                radius = r * 1.4f,
            ),
            radius = r,
            center = c,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.55f),
            radius = r * 0.28f,
            center = Offset(c.x - r * 0.32f, c.y - r * 0.34f),
        )
    }
}

private fun DrawScope.drawStrawberry() {
    val w = size.width
    val h = size.height
    val berry = Path().apply {
        moveTo(w * 0.50f, h * 0.88f)
        cubicTo(w * 0.16f, h * 0.72f, w * 0.12f, h * 0.30f, w * 0.34f, h * 0.26f)
        quadraticTo(w * 0.50f, h * 0.22f, w * 0.66f, h * 0.26f)
        cubicTo(w * 0.88f, h * 0.30f, w * 0.84f, h * 0.72f, w * 0.50f, h * 0.88f)
        close()
    }
    drawPath(
        path = berry,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFF5E88), Color(0xFFFF1E56), Color(0xFFC9003B)),
            center = Offset(w * 0.38f, h * 0.42f),
            radius = w * 0.56f,
        ),
    )
    // Seeds
    val seeds = listOf(
        Offset(w * 0.34f, h * 0.44f), Offset(w * 0.50f, h * 0.42f), Offset(w * 0.66f, h * 0.44f),
        Offset(w * 0.41f, h * 0.58f), Offset(w * 0.59f, h * 0.58f),
        Offset(w * 0.50f, h * 0.71f),
    )
    seeds.forEach { s ->
        drawOval(
            color = Color(0xFFFFE66D),
            topLeft = Offset(s.x - w * 0.025f, s.y - h * 0.035f),
            size = Size(w * 0.05f, h * 0.07f),
        )
    }
    // Crown leaves
    val crown = Path().apply {
        moveTo(w * 0.28f, h * 0.26f)
        lineTo(w * 0.38f, h * 0.14f)
        lineTo(w * 0.50f, h * 0.24f)
        lineTo(w * 0.62f, h * 0.14f)
        lineTo(w * 0.72f, h * 0.26f)
        quadraticTo(w * 0.50f, h * 0.36f, w * 0.28f, h * 0.26f)
        close()
    }
    drawPath(crown, color = Color(0xFF2DC653))
    drawOval(
        color = Color.White.copy(alpha = 0.42f),
        topLeft = Offset(w * 0.26f, h * 0.34f),
        size = Size(w * 0.10f, h * 0.18f),
    )
}

private fun DrawScope.drawOrange() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.50f, h * 0.56f)
    val r = w * 0.36f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFCA3A), Color(0xFFFF7F11), Color(0xFFD64B00)),
            center = Offset(c.x - r * 0.32f, c.y - r * 0.34f),
            radius = r * 1.45f,
        ),
        radius = r,
        center = c,
    )
    // Peel texture dots
    val dots = listOf(
        Offset(w * 0.56f, h * 0.62f),
        Offset(w * 0.66f, h * 0.54f),
        Offset(w * 0.60f, h * 0.72f),
        Offset(w * 0.44f, h * 0.72f),
    )
    dots.forEach { d ->
        drawCircle(Color(0xFFCC4400).copy(alpha = 0.35f), radius = w * 0.024f, center = d)
    }
    // Gloss highlight
    drawOval(
        color = Color.White.copy(alpha = 0.5f),
        topLeft = Offset(w * 0.26f, h * 0.34f),
        size = Size(w * 0.16f, h * 0.12f),
    )
    // Leaf & stem
    drawLine(Color(0xFF6B4423), Offset(w * 0.50f, h * 0.20f), Offset(w * 0.52f, h * 0.11f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
    val leaf = Path().apply {
        moveTo(w * 0.50f, h * 0.20f)
        quadraticTo(w * 0.72f, h * 0.06f, w * 0.78f, h * 0.24f)
        quadraticTo(w * 0.62f, h * 0.29f, w * 0.50f, h * 0.20f)
        close()
    }
    drawPath(leaf, color = Color(0xFF2DC653))
}

private fun DrawScope.drawWatermelon() {
    val w = size.width
    val h = size.height
    val outer = Rect(w * 0.10f, h * 0.06f, w * 0.90f, h * 0.86f)
    // Green rind
    drawArc(
        color = Color(0xFF25A244),
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = true,
        topLeft = outer.topLeft,
        size = outer.size,
    )
    // Pale inner rind
    val mid = Rect(w * 0.16f, h * 0.12f, w * 0.84f, h * 0.80f)
    drawArc(
        color = Color(0xFFE9F5DB),
        startAngle = 16f,
        sweepAngle = 148f,
        useCenter = true,
        topLeft = mid.topLeft,
        size = mid.size,
    )
    // Juicy pink flesh
    val inner = Rect(w * 0.21f, h * 0.17f, w * 0.79f, h * 0.75f)
    drawArc(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFF6B8B), Color(0xFFEF233C)),
            center = Offset(w * 0.50f, h * 0.45f),
            radius = w * 0.36f,
        ),
        startAngle = 17f,
        sweepAngle = 146f,
        useCenter = true,
        topLeft = inner.topLeft,
        size = inner.size,
    )
    // Seeds
    val seeds = listOf(
        Offset(w * 0.36f, h * 0.54f),
        Offset(w * 0.50f, h * 0.58f),
        Offset(w * 0.64f, h * 0.54f),
        Offset(w * 0.43f, h * 0.64f),
        Offset(w * 0.57f, h * 0.64f),
    )
    seeds.forEach { s ->
        drawCircle(Color(0xFF1F2421), radius = w * 0.032f, center = s)
    }
}

private fun DrawScope.drawBomb() {
    val w = size.width
    val h = size.height
    val c = Offset(w * 0.50f, h * 0.58f)
    val r = w * 0.33f
    // Cap
    drawRoundRect(
        color = Color(0xFF495057),
        topLeft = Offset(w * 0.40f, h * 0.20f),
        size = Size(w * 0.20f, h * 0.12f),
        cornerRadius = CornerRadius(w * 0.03f),
    )
    // Fuse
    val fuse = Path().apply {
        moveTo(w * 0.50f, h * 0.22f)
        quadraticTo(w * 0.56f, h * 0.08f, w * 0.72f, h * 0.16f)
    }
    drawPath(fuse, color = Color(0xFF9C6644), style = Stroke(width = w * 0.05f, cap = StrokeCap.Round))
    // Spark glow
    drawCircle(Color(0xFFFFB703), radius = w * 0.09f, center = Offset(w * 0.74f, h * 0.16f))
    drawCircle(Color(0xFFFF4D00), radius = w * 0.055f, center = Offset(w * 0.74f, h * 0.16f))
    drawCircle(Color(0xFFFFFFCC), radius = w * 0.03f, center = Offset(w * 0.74f, h * 0.16f))

    // Iron body
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF6C757D), Color(0xFF2B2D42), Color(0xFF11131C)),
            center = Offset(c.x - r * 0.32f, c.y - r * 0.35f),
            radius = r * 1.4f,
        ),
        radius = r,
        center = c,
    )
    drawOval(
        color = Color.White.copy(alpha = 0.42f),
        topLeft = Offset(w * 0.28f, h * 0.38f),
        size = Size(w * 0.14f, h * 0.12f),
    )
    // Tiny danger ring
    drawCircle(
        color = Color(0xFFEF233C),
        radius = w * 0.08f,
        center = c,
        style = Stroke(width = w * 0.035f),
    )
}
