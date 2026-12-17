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
            // Видимая геометрия ровно 18×18 dp: границы 3..21 на холсте 24×24.
            // Толщина полосок и диаметр круглых точек — ровно 2 dp.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 4f)
                lineTo(12.25f, 4f)
                moveTo(17.75f, 4f)
                lineTo(20f, 4f)

                moveTo(4f, 12f)
                lineTo(6.45f, 12f)
                moveTo(11.15f, 12f)
                lineTo(20f, 12f)

                moveTo(4f, 20f)
                lineTo(12.25f, 20f)
                moveTo(17.75f, 20f)
                lineTo(20f, 20f)
            }
            // Три круглые точки диаметром ровно 2 dp.
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(16f, 4f)
                curveTo(16f, 4.552285f, 15.552285f, 5f, 15f, 5f)
                curveTo(14.447715f, 5f, 14f, 4.552285f, 14f, 4f)
                curveTo(14f, 3.447715f, 14.447715f, 3f, 15f, 3f)
                curveTo(15.552285f, 3f, 16f, 3.447715f, 16f, 4f)
                close()

                moveTo(10f, 12f)
                curveTo(10f, 12.552285f, 9.552285f, 13f, 9f, 13f)
                curveTo(8.447715f, 13f, 8f, 12.552285f, 8f, 12f)
                curveTo(8f, 11.447715f, 8.447715f, 11f, 9f, 11f)
                curveTo(9.552285f, 11f, 10f, 11.447715f, 10f, 12f)
                close()

                moveTo(16f, 20f)
                curveTo(16f, 20.552285f, 15.552285f, 21f, 15f, 21f)
                curveTo(14.447715f, 21f, 14f, 20.552285f, 14f, 20f)
                curveTo(14f, 19.447715f, 14.447715f, 19f, 15f, 19f)
                curveTo(15.552285f, 19f, 16f, 19.447715f, 16f, 20f)
                close()
            }
        }.build()
    }
}
