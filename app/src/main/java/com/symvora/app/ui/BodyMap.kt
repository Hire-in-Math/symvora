package com.symvora.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import com.symvora.app.ui.theme.LocalPaint
import kotlin.math.abs
import kotlin.math.min

/** The person on the wall, in the same shapes as figure() in web/public/js/ui.js. */
private object Body {
    // The part of the drawing that is shown.
    const val LEFT = 22f
    const val TOP = 8f
    const val WIDTH = 156f
    const val HEIGHT = 340f

    val arms = path("M66 112Q50 146 47 198M134 112Q150 146 153 198")
    val legs = path("M85 214V316M115 214V316")
    val shorts = path("M85 210V246M115 210V246")
    val feet = path("M84 330H72M116 330H128")
    val neck = path("M100 72V96")
    val torso = path("M66 112Q67 96 84 94H116Q133 96 134 112L130 160V212H70V160Z")
    val hair = path("M68 46A32 32 0 0 1 132 46Q122 27 100 28T68 46Z")
    val calm = path("M92 60H108")
    val unwell = path("M91 63Q100 55 109 63")
    val head = Offset(100f, 46f)

    private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

    /** Which area a tap belongs to, in the drawing's own coordinates. */
    fun areaAt(x: Float, y: Float): String? = when {
        (Offset(x, y) - head).getDistance() <= 36f -> "head"
        abs(x - 100f) <= 20f && y in 72f..96f -> "throat"
        x in 66f..134f && y in 94f..154f -> "chest"
        x in 66f..134f && y in 154f..212f -> "belly"
        x in 34f..166f && y in 100f..344f -> "limbs"
        else -> null
    }
}

private fun DrawScope.toDrawing(): Pair<Float, Offset> {
    val scale = min(size.width / Body.WIDTH, size.height / Body.HEIGHT)
    return scale to Offset((size.width - Body.WIDTH * scale) / 2, (size.height - Body.HEIGHT * scale) / 2)
}

@Composable
fun BodyFigure(chosen: Set<String>, modifier: Modifier = Modifier, onPick: (String) -> Unit) {
    val paint = LocalPaint.current
    val pick by rememberUpdatedState(onPick)
    val ink = Color(0xFF10302A)
    val mouth = remember(chosen.isEmpty()) { if (chosen.isEmpty()) Body.calm else Body.unwell }
    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures { tap ->
                val scale = min(size.width / Body.WIDTH, size.height / Body.HEIGHT)
                val x = (tap.x - (size.width - Body.WIDTH * scale) / 2) / scale + Body.LEFT
                val y = (tap.y - (size.height - Body.HEIGHT * scale) / 2) / scale + Body.TOP
                Body.areaAt(x, y)?.let { pick(it) }
            }
        },
    ) {
        val (scale, origin) = toDrawing()
        fun line(path: Path, width: Float, color: Color, cap: StrokeCap = StrokeCap.Round) =
            drawPath(path, color, style = Stroke(width, cap = cap, join = StrokeJoin.Round))
        fun fill(id: String, normal: Color) = if (id in chosen) paint.stripe else normal
        withTransform({
            translate(origin.x, origin.y)
            scale(scale, scale, Offset.Zero)
            translate(-Body.LEFT, -Body.TOP)
        }) {
            // Everything once in ink and slightly larger, which makes the outline.
            line(Body.arms, 28f, ink)
            line(Body.legs, 35f, ink)
            line(Body.feet, 25f, ink)
            line(Body.neck, 29f, ink)
            line(Body.torso, 7f, ink)
            drawCircle(ink, 34.5f, Body.head)

            line(Body.arms, 21f, fill("limbs", Color.White))
            line(Body.legs, 28f, fill("limbs", Color.White))
            line(Body.feet, 18f, paint.stripe)
            line(Body.neck, 22f, fill("throat", Color.White))
            line(Body.shorts, 30f, Color(0xFF2C7A6B), StrokeCap.Butt)
            clipPath(Body.torso) {
                drawRect(fill("chest", Color(0xFFA9D6C4)), Offset(56f, 88f), Rect(56f, 88f, 144f, 154f).size)
                drawRect(fill("belly", Color(0xFFA9D6C4)), Offset(56f, 154f), Rect(56f, 154f, 144f, 216f).size)
            }
            drawLine(Color(0xFF7FB8A3), Offset(72f, 154f), Offset(128f, 154f), 2.5f)
            drawCircle(fill("head", Color.White), 31f, Body.head)
            drawPath(Body.hair, ink)
            drawCircle(ink, 3.5f, Offset(89f, 47f))
            drawCircle(ink, 3.5f, Offset(111f, 47f))
            line(mouth, 4f, ink)
        }
    }
}
