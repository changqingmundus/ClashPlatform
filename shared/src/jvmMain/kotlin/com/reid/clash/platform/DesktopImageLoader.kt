package com.reid.clash.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 使用逐级缩放方式调整图片尺寸。
 *
 * 相比一次性缩放，可以减少大尺寸图片缩小后的锯齿。
 */
private fun scaleImageStepwise(
    src: BufferedImage,
    targetSize: Int
): BufferedImage {
    var current = src

    while (current.width > targetSize * 2 || current.height > targetSize * 2) {
        val nextWidth = (current.width / 2).coerceAtLeast(targetSize)
        val nextHeight = (current.height / 2).coerceAtLeast(targetSize)

        val next = BufferedImage(
            nextWidth,
            nextHeight,
            BufferedImage.TYPE_INT_ARGB
        )

        val graphics = next.createGraphics()

        graphics.setRenderingHint(
            RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BICUBIC
        )

        graphics.setRenderingHint(
            RenderingHints.KEY_RENDERING,
            RenderingHints.VALUE_RENDER_QUALITY
        )

        graphics.setRenderingHint(
            RenderingHints.KEY_ANTIALIASING,
            RenderingHints.VALUE_ANTIALIAS_ON
        )

        graphics.drawImage(
            current,
            0,
            0,
            nextWidth,
            nextHeight,
            null
        )

        graphics.dispose()
        current = next
    }

    val finalWidth = targetSize
    val finalHeight = targetSize

    val result = BufferedImage(
        finalWidth,
        finalHeight,
        BufferedImage.TYPE_INT_ARGB
    )

    val graphics = result.createGraphics()

    graphics.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION,
        RenderingHints.VALUE_INTERPOLATION_BICUBIC
    )

    graphics.setRenderingHint(
        RenderingHints.KEY_RENDERING,
        RenderingHints.VALUE_RENDER_QUALITY
    )

    graphics.setRenderingHint(
        RenderingHints.KEY_ANTIALIASING,
        RenderingHints.VALUE_ANTIALIAS_ON
    )

    graphics.drawImage(
        current,
        0,
        0,
        finalWidth,
        finalHeight,
        null
    )

    graphics.dispose()

    return result
}

/**
 * 优先加载 PNG，其次尝试 ICO。
 *
 * 从桌面程序资源目录中寻找指定名称的图标，
 * 并转换为 Compose ImageBitmap。
 */
actual fun loadPreferredPngOrIco(
    baseNames: List<String>,
    targetPx: Int
): ImageBitmap? {
    return try {
        val workingDirectory = File(System.getProperty("user.dir"))

        val searchDirectories = listOf(
            workingDirectory,
            File(workingDirectory, "resources"),
            File(workingDirectory, "assets"),
            File(workingDirectory, "icons"),
            File(workingDirectory, "src/main/resources")
        )

        for (baseName in baseNames) {
            for (directory in searchDirectories) {
                val pngFile = File(directory, "$baseName.png")

                if (pngFile.exists() && pngFile.isFile) {
                    val image = ImageIO.read(pngFile)

                    if (image != null) {
                        return scaleImageStepwise(
                            image,
                            targetPx
                        ).toComposeImageBitmap()
                    }
                }

                val icoFile = File(directory, "$baseName.ico")

                if (icoFile.exists() && icoFile.isFile) {
                    val bytes = icoFile.readBytes()
                    val image = decodeIcoEntry(bytes)

                    if (image != null) {
                        return scaleImageStepwise(
                            image,
                            targetPx
                        ).toComposeImageBitmap()
                    }
                }
            }
        }

        null
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

/**
 * 从 ICO 文件中解码图像。
 *
 * 优先尝试 ICO 内嵌 PNG，
 * 如果不是 PNG，则尝试按 BMP 数据解码。
 */
private fun decodeIcoEntry(
    bytes: ByteArray
): BufferedImage? {
    if (bytes.size < 22) return null

    val buffer = ByteBuffer
        .wrap(bytes)
        .order(ByteOrder.LITTLE_ENDIAN)

    val reserved = buffer.short.toInt() and 0xFFFF
    val type = buffer.short.toInt() and 0xFFFF
    val count = buffer.short.toInt() and 0xFFFF

    if (reserved != 0 || type != 1 || count <= 0) {
        return null
    }

    var bestOffset = -1
    var bestSize = -1
    var bestDimension = -1

    repeat(count) { index ->
        val entryOffset = 6 + index * 16

        if (entryOffset + 16 > bytes.size) {
            return@repeat
        }

        val width = (bytes[entryOffset].toInt() and 0xFF)
            .let { if (it == 0) 256 else it }

        val height = (bytes[entryOffset + 1].toInt() and 0xFF)
            .let { if (it == 0) 256 else it }

        val imageSize = ByteBuffer
            .wrap(bytes, entryOffset + 8, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int

        val imageOffset = ByteBuffer
            .wrap(bytes, entryOffset + 12, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int

        if (
            imageSize > 0 &&
            imageOffset >= 0 &&
            imageOffset + imageSize <= bytes.size
        ) {
            val dimension = width * height

            if (dimension > bestDimension) {
                bestDimension = dimension
                bestOffset = imageOffset
                bestSize = imageSize
            }
        }
    }

    if (bestOffset < 0 || bestSize <= 0) {
        return null
    }

    val imageBytes = bytes.copyOfRange(
        bestOffset,
        bestOffset + bestSize
    )

    // 优先尝试直接解码 PNG。
    val pngImage = ImageIO.read(
        ByteArrayInputStream(imageBytes)
    )

    if (pngImage != null) {
        return pngImage
    }

    // 尝试解码 BMP。
    return try {
        val bmpHeader = ByteBuffer
            .wrap(imageBytes)
            .order(ByteOrder.LITTLE_ENDIAN)

        if (imageBytes.size < 40) {
            return null
        }

        val headerSize = bmpHeader.int

        if (headerSize < 40) {
            return null
        }

        val width = bmpHeader.int
        val doubledHeight = bmpHeader.int

        if (width <= 0 || doubledHeight <= 0) {
            return null
        }

        val height = doubledHeight / 2

        if (height <= 0) {
            return null
        }

        val bitCount = ByteBuffer
            .wrap(imageBytes, 14, 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .short
            .toInt() and 0xFFFF

        if (bitCount !in listOf(24, 32)) {
            return null
        }

        val pixelOffset = headerSize

        val rowStride = ((width * bitCount + 31) / 32) * 4

        if (pixelOffset + rowStride * height > imageBytes.size) {
            return null
        }

        val image = BufferedImage(
            width,
            height,
            BufferedImage.TYPE_INT_ARGB
        )

        val bytesPerPixel = bitCount / 8

        for (y in 0 until height) {
            val sourceY = height - 1 - y

            for (x in 0 until width) {
                val pixelOffsetInBytes =
                    pixelOffset +
                    sourceY * rowStride +
                    x * bytesPerPixel

                val blue = imageBytes[pixelOffsetInBytes]
                    .toInt() and 0xFF

                val green = imageBytes[pixelOffsetInBytes + 1]
                    .toInt() and 0xFF

                val red = imageBytes[pixelOffsetInBytes + 2]
                    .toInt() and 0xFF

                val alpha = if (bitCount == 32) {
                    imageBytes[pixelOffsetInBytes + 3]
                        .toInt() and 0xFF
                } else {
                    255
                }

                val argb = (
                    (alpha shl 24) or
                    (red shl 16) or
                    (green shl 8) or
                    blue
                )

                image.setRGB(x, y, argb)
            }
        }

        image
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}