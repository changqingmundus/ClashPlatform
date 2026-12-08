
package com.reid.clash.main.pages.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private var _appLogo: ImageVector? = null

val AppLogo: ImageVector
    get() {
        return _appLogo ?: ImageVector.Builder(
            name = "Logo",
            defaultWidth = 64.dp,
            defaultHeight = 64.dp,
            viewportWidth = 64f,
            viewportHeight = 64f
        ).apply {
            path(
                fill = SolidColor(Color.Black)
            ) {
                moveTo(11.0444f, 52.278f)
                curveTo(12.4099f, 34.7191f, 13.8993f, 23.7219f, 17.463f, 5.8044f)
                curveTo(17.6232f, 4.9985f, 18.6336f, 4.7206f, 19.1838f, 5.3309f)
                lineTo(25.871f, 12.7492f)
                curveTo(26.1403f, 13.0479f, 26.5633f, 13.1541f, 26.9458f, 13.0299f)
                curveTo(30.8276f, 11.7692f, 33.2995f, 11.8531f, 36.9707f, 13.0338f)
                curveTo(37.3516f, 13.1564f, 37.7718f, 13.0493f, 38.0397f, 12.7521f)
                lineTo(44.6859f, 5.3793f)
                curveTo(45.2439f, 4.7602f, 46.2701f, 5.0574f, 46.4124f, 5.8786f)
                curveTo(49.6566f, 24.5953f, 51.1424f, 35.7394f, 53.0155f, 54.5167f)
                curveTo(53.069f, 55.0528f, 52.6837f, 55.5416f, 52.1495f, 55.6117f)
                curveTo(36.6621f, 57.6452f, 27.4798f, 57.6398f, 11.7428f, 55.6069f)
                curveTo(11.6831f, 55.5991f, 11.6251f, 55.5862f, 11.5694f, 55.5685f)
                curveTo(-0.3868f, 54.8517f, 4.1368f, 42.3029f, 7.1814f, 43.0641f)
                curveTo(8.2922f, 43.3418f, 7.9267f, 44.5052f, 7.4802f, 45.9266f)
                curveTo(6.7353f, 48.2975f, 5.765f, 51.3859f, 11.0444f, 52.278f)
                close()

                moveTo(40.5754f, 27.3606f)
                curveTo(41.8735f, 27.3606f, 42.9259f, 26.3082f, 42.9259f, 25.01f)
                curveTo(42.9259f, 23.7118f, 41.8735f, 22.6594f, 40.5754f, 22.6594f)
                curveTo(39.2772f, 22.6594f, 38.2248f, 23.7118f, 38.2248f, 25.01f)
                curveTo(38.2248f, 26.3082f, 39.2772f, 27.3606f, 40.5754f, 27.3606f)
                close()

                moveTo(25.6886f, 25.01f)
                curveTo(25.6886f, 26.3082f, 24.6362f, 27.3606f, 23.338f, 27.3606f)
                curveTo(22.0398f, 27.3606f, 20.9874f, 26.3082f, 20.9874f, 25.01f)
                curveTo(20.9874f, 23.7119f, 22.0398f, 22.6595f, 23.338f, 22.6595f)
                curveTo(24.6362f, 22.6595f, 25.6886f, 23.7119f, 25.6886f, 25.01f)
                close()

                moveTo(31.9567f, 32.54f)
                curveTo(32.3716f, 33.1087f, 33.0133f, 33.5186f, 33.6997f, 33.7251f)
                curveTo(34.4534f, 33.9518f, 35.2935f, 33.9427f, 35.9864f, 33.5952f)
                curveTo(36.1098f, 33.5333f, 36.1596f, 33.383f, 36.0977f, 33.2596f)
                curveTo(36.0358f, 33.1362f, 35.8856f, 33.0863f, 35.7622f, 33.1482f)
                curveTo(35.2088f, 33.4258f, 34.5053f, 33.4453f, 33.8438f, 33.2463f)
                curveTo(33.1823f, 33.0473f, 32.5953f, 32.6396f, 32.2671f, 32.106f)
                curveTo(32.1262f, 31.877f, 31.7871f, 31.877f, 31.6463f, 32.106f)
                curveTo(31.3181f, 32.6396f, 30.731f, 33.0473f, 30.0696f, 33.2463f)
                curveTo(29.408f, 33.4453f, 28.7045f, 33.4258f, 28.1512f, 33.1482f)
                curveTo(28.0278f, 33.0863f, 27.8775f, 33.1362f, 27.8156f, 33.2596f)
                curveTo(27.7537f, 33.383f, 27.8036f, 33.5333f, 27.927f, 33.5952f)
                curveTo(28.6199f, 33.9427f, 29.46f, 33.9518f, 30.2136f, 33.7251f)
                curveTo(30.9001f, 33.5186f, 31.5417f, 33.1087f, 31.9567f, 32.54f)
                close()
            }
        }.build().also {
            _appLogo = it
        }
    }
