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
            // Толщина полос — 2,5 dp, радиус всех четырёх углов каждой полосы — 1 dp.
            // Координаты скорректированы так, чтобы сохранить прежние внешние границы 16×16 dp
            // и прежние видимые промежутки между сегментами.
            path(fill = SolidColor(Color.Black)) {
                fun roundedBar(left: Float, centerY: Float, right: Float) {
                    val half = strokeWidthDp / 2f
                    val radius = 1f
                    val top = centerY - half
                    val bottom = centerY + half

                    moveTo(left + radius, top)
                    lineTo(right - radius, top)
                    arcTo(radius, radius, 0f, false, true, right, top + radius)
                    lineTo(right, bottom - radius)
                    arcTo(radius, radius, 0f, false, true, right - radius, bottom)
                    lineTo(left + radius, bottom)
                    arcTo(radius, radius, 0f, false, true, left, bottom - radius)
                    lineTo(left, top + radius)
                    arcTo(radius, radius, 0f, false, true, left + radius, top)
                    close()
                }

                // Первая строка
                roundedBar(0f, 1.25f, 9.75f)
                roundedBar(12.25f, 1.25f, 16f)

                // Вторая строка
                roundedBar(0f, 8f, 4.45f)
                roundedBar(6.95f, 8f, 16f)

                // Третья строка
                roundedBar(0f, 14.75f, 9.75f)
                roundedBar(12.25f, 14.75f, 16f)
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
