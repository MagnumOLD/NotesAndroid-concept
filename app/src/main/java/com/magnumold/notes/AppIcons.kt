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
 * Единая сетка: 16×16 dp. Цвет задаётся через tint в Icon.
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
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                // Четыре точные четверти окружности радиусом 5.5 dp.
                moveTo(12f, 6.5f)
                arcTo(5.5f, 5.5f, 0f, false, true, 6.5f, 12f)
                arcTo(5.5f, 5.5f, 0f, false, true, 1f, 6.5f)
                arcTo(5.5f, 5.5f, 0f, false, true, 6.5f, 1f)
                arcTo(5.5f, 5.5f, 0f, false, true, 12f, 6.5f)

                // Ручка заканчивается на (15, 15); круглый торец даёт границу 16 dp.
                moveTo(10.5f, 10.5f)
                lineTo(15f, 15f)
            }
        }.build()
    }


    fun editorUndo(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "EditorUndo",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                // Обычная стрелка влево; видимые границы с обводкой 2 dp — 16×16 dp.
                moveTo(7f, 1f)
                lineTo(1f, 8f)
                lineTo(7f, 15f)
                moveTo(1f, 8f)
                lineTo(15f, 8f)
            }
        }.build()
    }

    fun editorRedo(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "EditorRedo",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                // Зеркальная версия editorUndo; видимые границы с обводкой 2 dp — 16×16 dp.
                moveTo(9f, 1f)
                lineTo(15f, 8f)
                lineTo(9f, 15f)
                moveTo(1f, 8f)
                lineTo(15f, 8f)
            }
        }.build()
    }

    fun selectionMore(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "SelectionMore",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round
            ) {
                // Три одинаковые горизонтальные линии; круглый торец радиусом 1 dp.
                // Видимый габарит с учётом обводки — 16×16 dp.
                moveTo(1f, 1f); lineTo(15f, 1f)
                moveTo(1f, 8f); lineTo(15f, 8f)
                moveTo(1f, 15f); lineTo(15f, 15f)
            }
        }.build()
    }

    fun selectionPin(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "SelectionPin",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                // Утверждённый силуэт 8Б: широкая головка, короткий симметричный скос,
                // центральный стержень. Координаты скорректированы под stroke 2 dp.
                moveTo(1f, 1f)
                lineTo(15f, 1f)
                lineTo(12.63f, 6.04f)
                lineTo(15f, 8.28f)
                lineTo(1f, 8.28f)
                lineTo(3.37f, 6.04f)
                close()
                moveTo(8f, 8.28f)
                lineTo(8f, 15f)
            }
        }.build()
    }

    fun selectionFolder(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "SelectionFolder",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                // Исходные пропорции варианта 4 сохранены в верхней части.
                // Верхняя геометрия поднята без растяжения; увеличен только нижний корпус.
                // Обводка 2 dp даёт видимые границы ровно от 0 до 16 dp.
                moveTo(1f, 3f)
                lineTo(1f, 2f)
                curveTo(1f, 1.45f, 1.45f, 1f, 2f, 1f)
                lineTo(7f, 1f)
                lineTo(8.5f, 2.5f)
                lineTo(14f, 2.5f)
                curveTo(14.55f, 2.5f, 15f, 2.95f, 15f, 3.5f)
                lineTo(15f, 14f)
                curveTo(15f, 14.55f, 14.55f, 15f, 14f, 15f)
                lineTo(2f, 15f)
                curveTo(1.45f, 15f, 1f, 14.55f, 1f, 14f)
                close()
            }
        }.build()
    }

    fun selectionClose(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "SelectionClose",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round
            ) {
                // Видимый габарит 16×16 dp: круглый торец радиусом 1 dp
                // выходит от осевой линии на 1 dp до каждой границы.
                moveTo(1f, 1f)
                lineTo(15f, 15f)
                moveTo(15f, 1f)
                lineTo(1f, 15f)
            }
        }.build()
    }


    fun selectionShare(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "SelectionShare",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                // Соединительные линии заканчиваются под заполненными точками.
                moveTo(3.75f, 7.1f)
                lineTo(12.25f, 2.85f)
                moveTo(3.75f, 8.9f)
                lineTo(12.25f, 13.15f)
            }
            path(fill = SolidColor(Color.Black)) {
                // Три точки радиусом 2 dp. Их внешние границы задают
                // полный видимый габарит иконки — ровно 16×16 dp.
                moveTo(4f, 8f)
                arcTo(2f, 2f, 0f, false, true, 0f, 8f)
                arcTo(2f, 2f, 0f, false, true, 4f, 8f)
                close()

                moveTo(16f, 2f)
                arcTo(2f, 2f, 0f, false, true, 12f, 2f)
                arcTo(2f, 2f, 0f, false, true, 16f, 2f)
                close()

                moveTo(16f, 14f)
                arcTo(2f, 2f, 0f, false, true, 12f, 14f)
                arcTo(2f, 2f, 0f, false, true, 16f, 14f)
                close()
            }
        }.build()
    }

    fun selectionTrash(strokeWidthDp: Float = 2f): ImageVector {
        return ImageVector.Builder(
            name = "SelectionTrash",
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                // Открытая корзина: широкий корпус с лёгким сужением книзу.
                // Скругление нижних углов — 1 dp; внешний габарит с обводкой — 16×16 dp.
                moveTo(1f, 1f)
                lineTo(15f, 1f)
                lineTo(14f, 14f)
                arcTo(1f, 1f, 0f, false, true, 13f, 15f)
                lineTo(3f, 15f)
                arcTo(1f, 1f, 0f, false, true, 2f, 14f)
                close()

                // Две симметричные вертикальные полоски внутри корпуса.
                moveTo(5.5f, 5f)
                lineTo(5.5f, 11.5f)
                moveTo(10.5f, 5f)
                lineTo(10.5f, 11.5f)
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
            // Сохраняем исходную композицию из шести объединённых групп квадратов.
            // Контуры вписаны в сетку с учётом обводки 2 dp.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = strokeWidthDp,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round
            ) {
                fun roundedOutline(left: Float, top: Float, right: Float, bottom: Float) {
                    val radius = 0.875f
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

                // Координаты исходных групп равномерно вписаны в диапазон 1..15 dp.
                roundedOutline(1f, 1f, 9.3125f, 3.625f)
                roundedOutline(12.375f, 1f, 15f, 3.625f)
                roundedOutline(1f, 6.6875f, 3.625f, 9.3125f)
                roundedOutline(6.6875f, 6.6875f, 15f, 9.3125f)
                roundedOutline(1f, 12.375f, 9.3125f, 15f)
                roundedOutline(12.375f, 12.375f, 15f, 15f)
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
