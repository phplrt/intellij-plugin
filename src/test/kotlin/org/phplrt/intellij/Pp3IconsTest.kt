package org.phplrt.intellij

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.SVGLoader
import com.intellij.util.ui.ImageUtil
import java.awt.Color

class Pp3IconsTest : BasePlatformTestCase() {
    fun testIconsAreLoaded() {
        assertEquals(16, Pp3Icons.FILE.iconWidth)
        assertEquals(16, Pp3Icons.FILE.iconHeight)
        assertEquals(16, Pp3Icons.REDUCER_VARIABLE.iconWidth)
        assertEquals(16, Pp3Icons.REDUCER_VARIABLE.iconHeight)
    }

    fun testPluginLogoIsDrawn() {
        assertEquals(Color(255, 61, 82), findColor("/META-INF/pluginIcon.svg"))
        assertEquals(Color.WHITE, findColor("/META-INF/pluginIcon_dark.svg"))
    }

    /**
     * @return the color the logo is painted with, the edges of its shape aside
     */
    private fun findColor(path: String): Color? {
        val image = ImageUtil.toBufferedImage(SVGLoader.load(javaClass.getResource(path)!!, 1f))

        assertEquals(40, image.width)
        assertEquals(40, image.height)

        // Note: The shape is kept apart from the sides of the picture.
        for (side in 0 until 40) {
            assertEquals(0, Color(image.getRGB(side, 0), true).alpha)
            assertEquals(0, Color(image.getRGB(0, side), true).alpha)
            assertEquals(0, Color(image.getRGB(side, 39), true).alpha)
            assertEquals(0, Color(image.getRGB(39, side), true).alpha)
        }

        return (0 until 40 * 40)
            .map { Color(image.getRGB(it % 40, it / 40), true) }
            .firstOrNull { it.alpha == 255 }
            ?.let { Color(it.red, it.green, it.blue) }
    }
}
