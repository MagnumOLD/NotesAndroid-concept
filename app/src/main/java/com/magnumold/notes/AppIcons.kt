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
            // Геометрия 16×16 dp по видимым границам, центрирована на холсте 24×24 dp.
            // Толщина линий и диаметр точек пропорционально уменьшены.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4545455f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4.7272725f, 4.7272725f)
                lineTo(12.227273f, 4.7272725f)
                moveTo(17.59091f, 4.7272725f)
                lineTo(19.272728f, 4.7272725f)

                moveTo(4.7272725f, 12f)
                lineTo(6.590909f, 12f)
                moveTo(11.227273f, 12f)
                lineTo(19.272728f, 12f)

                moveTo(4.7272725f, 19.272728f)
                lineTo(12.227273f, 19.272728f)
                moveTo(17.59091f, 19.272728f)
                lineTo(19.272728f, 19.272728f)
            }
            // Три круглые точки диаметром 1.4545455 dp.
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(15.454545f, 4.7272725f)
                curveTo(15.454545f, 5.129f, 15.129f, 5.4545455f, 14.727273f, 5.4545455f)
                curveTo(14.325545f, 5.4545455f, 14f, 5.129f, 14f, 4.7272725f)
                curveTo(14f, 4.325545f, 14.325545f, 4f, 14.727273f, 4f)
                curveTo(15.129f, 4f, 15.454545f, 4.325545f, 15.454545f, 4.7272725f)
                close()

                moveTo(10f, 12f)
                curveTo(10f, 12.401727f, 9.674455f, 12.727273f, 9.272727f, 12.727273f)
                curveTo(8.871f, 12.727273f, 8.545455f, 12.401727f, 8.545455f, 12f)
                curveTo(8.545455f, 11.598273f, 8.871f, 11.272727f, 9.272727f, 11.272727f)
                curveTo(9.674455f, 11.272727f, 10f, 11.598273f, 10f, 12f)
                close()

                moveTo(15.454545f, 19.272728f)
                curveTo(15.454545f, 19.674455f, 15.129f, 20f, 14.727273f, 20f)
                curveTo(14.325545f, 20f, 14f, 19.674455f, 14f, 19.272728f)
                curveTo(14f, 18.871f, 14.325545f, 18.545455f, 14.727273f, 18.545455f)
                curveTo(15.129f, 18.545455f, 15.454545f, 18.871f, 15.454545f, 19.272728f)
                close()
            }
        }.build()
    }
}
