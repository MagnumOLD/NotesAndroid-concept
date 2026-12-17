package com.magnumold.notes

import androidx.compose.ui.graphics.Color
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
    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "Search",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Полный видимый габарит — 16×16 dp с учётом обводки 2 dp.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                // Настоящая окружность: радиус 5.5 dp, внешние границы 4..17 dp.
                moveTo(16f, 10.5f)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(5f, 5f, 16f, 16f),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 360f,
                    forceMoveTo = false
                )

                // Ручка заканчивается на (19, 19); круглый торец даёт границу 20 dp.
                moveTo(14.5f, 14.5f)
                lineTo(19f, 19f)
            }
        }.build()
    }

    val Settings: ImageVector by lazy {
        ImageVector.Builder(
            name = "Settings",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Видимая геометрия ровно 16×16 dp: границы 4..20 на холсте 24×24.
            // Толщина полосок — ровно 2 dp. Разрывы между концами линий — ровно 5 dp.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(5f, 5f)
                lineTo(12.125f, 5f)
                moveTo(17.125f, 5f)
                lineTo(19f, 5f)

                moveTo(5f, 12f)
                lineTo(6.7f, 12f)
                moveTo(11.7f, 12f)
                lineTo(19f, 12f)

                moveTo(5f, 19f)
                lineTo(12.125f, 19f)
                moveTo(17.125f, 19f)
                lineTo(19f, 19f)
            }
        }.build()
    }
}
