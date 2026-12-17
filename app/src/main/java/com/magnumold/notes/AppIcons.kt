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
    fun search(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "Search",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            // Полный видимый габарит — 16×16 dp с учётом обводки 2 dp.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round
            ) {
                // Четыре точные четверти окружности радиусом 5.5 dp.
                moveTo(12f, 6.5f)
                arcTo(5.5f, 5.5f, 0f, false, true, 6.5f, 12f)
                arcTo(5.5f, 5.5f, 0f, false, true, 1f, 6.5f)
                arcTo(5.5f, 5.5f, 0f, false, true, 6.5f, 1f)
                arcTo(5.5f, 5.5f, 0f, false, true, 12f, 6.5f)

                // Ручка заканчивается на (15, 15); круглый торец даёт границу 16 dp.
                moveTo(10.5f, 10.5f)
                lineTo(14.75f, 14.75f)
            }
        }.build()
    }

    fun settings(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "Settings",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            // Видимая геометрия ровно 16×16 dp с учётом круглых окончаний.
            // Толщина — 2,5 dp; вертикальные промежутки — 4,25 dp.
            // Расстояние между концами сегментов по горизонтали — 5 dp.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(1.25f, 1.25f)
                lineTo(8.5f, 1.25f)
                moveTo(13.5f, 1.25f)
                lineTo(14.75f, 1.25f)

                moveTo(1.25f, 8f)
                lineTo(3.2f, 8f)
                moveTo(8.2f, 8f)
                lineTo(14.75f, 8f)

                moveTo(1.25f, 14.75f)
                lineTo(8.5f, 14.75f)
                moveTo(13.5f, 14.75f)
                lineTo(14.75f, 14.75f)
            }
        }.build()
    }

    fun modules(): ImageVector {
        return ImageVector.Builder(
            name = "Modules",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                // Девять заполненных квадратов 3×3 dp, радиус скругления 1 dp.
                // Координаты 0.5, 6.5 и 12.5 дают одинаковые промежутки по 3 dp.
                for (y in listOf(0f, 6.5f, 13f)) {
                    for (x in listOf(0f, 6.5f, 13f)) {
                        moveTo(x + 1f, y)
                        lineTo(x + 2f, y)
                        arcTo(1f, 1f, 0f, false, true, x + 3f, y + 1f)
                        lineTo(x + 3f, y + 2f)
                        arcTo(1f, 1f, 0f, false, true, x + 2f, y + 3f)
                        lineTo(x + 1f, y + 3f)
                        arcTo(1f, 1f, 0f, false, true, x, y + 2f)
                        lineTo(x, y + 1f)
                        arcTo(1f, 1f, 0f, false, true, x + 1f, y)
                        close()
                    }
                }
            }
        }.build()
    }
}
