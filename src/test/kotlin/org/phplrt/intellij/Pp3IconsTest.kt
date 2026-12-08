package org.phplrt.intellij

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.SVGLoader
import com.intellij.util.ui.ImageUtil
import java.awt.Color
import java.awt.image.BufferedImage

/**
 * Note: An icon is not loaded where there is no screen to draw it on, which
 *       is where the tests are run by a build server, so it is the pictures
 *       themselves that are drawn here.
 */
class Pp3IconsTest : BasePlatformTestCase() {
    private fun draw(path: String, size: Int): BufferedImage {
        val resource = javaClass.getResource(path)

        assertNotNull(path, resource)

        val image = ImageUtil.toBufferedImage(SVGLoader.load(resource!!, 1f))

        assertEquals(path, size, image.width)
        assertEquals(path, size, image.height)

        return image
    }

    /**
     * @return the color the picture is painted with, the edges of its shapes
     *         aside
     */
    private fun findColor(image: BufferedImage): Color? =
        (0 until image.width * image.height)
            .map { Color(image.getRGB(it % image.width, it / image.width), true) }
            .firstOrNull { it.alpha == 255 }
            ?.let { Color(it.red, it.green, it.blue) }

    fun testIconsAreDrawn() {
        assertEquals(Color(255, 61, 82), findColor(draw("/icons/pp3.svg", 16)))
        assertEquals(Color.WHITE, findColor(draw("/icons/pp3_dark.svg", 16)))

        assertNotNull(findColor(draw("/icons/reducerVariable.svg", 16)))
        assertNotNull(findColor(draw("/icons/reducerVariable_dark.svg", 16)))

        for (name in listOf("token", "fragment", "rule", "lexer", "annotation", "placeholder")) {
            assertNotNull(findColor(draw("/icons/$name.svg", 16)))
            assertNotNull(findColor(draw("/icons/${name}_dark.svg", 16)))
        }
    }

    fun testPluginLogoIsDrawn() {
        for ((path, color) in mapOf(
            "/META-INF/pluginIcon.svg" to Color(255, 61, 82),
            "/META-INF/pluginIcon_dark.svg" to Color.WHITE,
        )) {
            val image = draw(path, 40)

            // Note: The shape is kept apart from the sides of the picture.
            for (side in 0 until 40) {
                assertEquals(0, Color(image.getRGB(side, 0), true).alpha)
                assertEquals(0, Color(image.getRGB(0, side), true).alpha)
                assertEquals(0, Color(image.getRGB(side, 39), true).alpha)
                assertEquals(0, Color(image.getRGB(39, side), true).alpha)
            }

            assertEquals(color, findColor(image))
        }
    }
}
