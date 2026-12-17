package com.magnumold.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Собственные векторные иконки приложения.
 *
 * Единая сетка: 24×24 dp. Цвет задаётся через tint в Icon.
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
            // Три горизонтальные линии толщиной 2 dp со скруглёнными концами.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(2f, 2f)
                lineTo(12.3125f, 2f)
                moveTo(19.1875f, 2f)
                lineTo(22f, 2f)

                moveTo(2f, 12f)
                lineTo(5.0625f, 12f)
                moveTo(10.9375f, 12f)
                lineTo(22f, 12f)

                moveTo(2f, 22f)
                lineTo(12.3125f, 22f)
                moveTo(19.1875f, 22f)
                lineTo(22f, 22f)
            }
            // Три круглые точки диаметром 2 dp.
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(16.75f, 2f)
                curveTo(16.75f, 2.5523f, 16.3023f, 3f, 15.75f, 3f)
                curveTo(15.1977f, 3f, 14.75f, 2.5523f, 14.75f, 2f)
                curveTo(14.75f, 1.4477f, 15.1977f, 1f, 15.75f, 1f)
                curveTo(16.3023f, 1f, 16.75f, 1.4477f, 16.75f, 2f)
                close()

                moveTo(9.25f, 12f)
                curveTo(9.25f, 12.5523f, 8.8023f, 13f, 8.25f, 13f)
                curveTo(7.6977f, 13f, 7.25f, 12.5523f, 7.25f, 12f)
                curveTo(7.25f, 11.4477f, 7.6977f, 11f, 8.25f, 11f)
                curveTo(8.8023f, 11f, 9.25f, 11.4477f, 9.25f, 12f)
                close()

                moveTo(16.75f, 22f)
                curveTo(16.75f, 22.5523f, 16.3023f, 23f, 15.75f, 23f)
                curveTo(15.1977f, 23f, 14.75f, 22.5523f, 14.75f, 22f)
                curveTo(14.75f, 21.4477f, 15.1977f, 21f, 15.75f, 21f)
                curveTo(16.3023f, 21f, 16.75f, 21.4477f, 16.75f, 22f)
                close()
            }
        }.build()
    }
}
