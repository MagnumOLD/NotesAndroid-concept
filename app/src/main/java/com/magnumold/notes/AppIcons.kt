package com.magnumold.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathData
import androidx.compose.ui.graphics.vector.PathFillType
import androidx.compose.ui.unit.dp

/**
 * Собственные векторные иконки приложения.
 *
 * Единая сетка: 24×24 dp. Цвет задаётся через tint в AppIcon.
 */
internal object AppIcons {
    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "Settings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Три тонкие линии с округлёнными концами.
            addPath(
                pathData = PathData {
                    moveTo(4f, 6f)
                    lineTo(12.25f, 6f)
                    moveTo(17.75f, 6f)
                    lineTo(20f, 6f)

                    moveTo(4f, 12f)
                    lineTo(6.25f, 12f)
                    moveTo(11.75f, 12f)
                    lineTo(20f, 12f)

                    moveTo(4f, 18f)
                    lineTo(12.25f, 18f)
                    moveTo(17.75f, 18f)
                    lineTo(20f, 18f)
                },
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round
            )

            // Точки-регуляторы диаметром 1.5 dp.
            addPath(
                pathData = PathData {
                    moveTo(15.75f, 6f)
                    curveTo(15.75f, 6.4142f, 15.4142f, 6.75f, 15f, 6.75f)
                    curveTo(14.5858f, 6.75f, 14.25f, 6.4142f, 14.25f, 6f)
                    curveTo(14.25f, 5.5858f, 14.5858f, 5.25f, 15f, 5.25f)
                    curveTo(15.4142f, 5.25f, 15.75f, 5.5858f, 15.75f, 6f)
                    close()

                    moveTo(9.75f, 12f)
                    curveTo(9.75f, 12.4142f, 9.4142f, 12.75f, 9f, 12.75f)
                    curveTo(8.5858f, 12.75f, 8.25f, 12.4142f, 8.25f, 12f)
                    curveTo(8.25f, 11.5858f, 8.5858f, 11.25f, 9f, 11.25f)
                    curveTo(9.4142f, 11.25f, 9.75f, 11.5858f, 9.75f, 12f)
                    close()

                    moveTo(15.75f, 18f)
                    curveTo(15.75f, 18.4142f, 15.4142f, 18.75f, 15f, 18.75f)
                    curveTo(14.5858f, 18.75f, 14.25f, 18.4142f, 14.25f, 18f)
                    curveTo(14.25f, 17.5858f, 14.5858f, 17.25f, 15f, 17.25f)
                    curveTo(15.4142f, 17.25f, 15.75f, 17.5858f, 15.75f, 18f)
                    close()
                },
                pathFillType = PathFillType.NonZero,
                fill = SolidColor(Color.Black)
            )
        }.build()
    }
}
