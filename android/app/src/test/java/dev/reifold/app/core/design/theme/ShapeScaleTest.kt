package dev.reifold.app.core.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Expressive shape scale only works if it actually rises. A component that
 * picks a larger slot must read as a larger surface, so the order is pinned here
 * rather than trusted to the resource file.
 */
class ShapeScaleTest {

    @Test
    fun `radii rise from chips to large surfaces`() {
        val sizes = listOf(
            Radius.xs,
            Radius.small,
            Radius.medium,
            Radius.large,
            Radius.largeIncreased,
            Radius.extraLarge,
            Radius.extraLargeIncreased,
            Radius.extraExtraLarge,
        )

        assertTrue(sizes.zipWithNext().all { (smaller, larger) -> smaller < larger })
    }

    @Test
    fun `every shape slot uses the radius family`() {
        assertEquals(RoundedCornerShape(Radius.xs), ReiFoldShapes.extraSmall)
        assertEquals(RoundedCornerShape(Radius.small), ReiFoldShapes.small)
        assertEquals(RoundedCornerShape(Radius.medium), ReiFoldShapes.medium)
        assertEquals(RoundedCornerShape(Radius.large), ReiFoldShapes.large)
        assertEquals(RoundedCornerShape(Radius.largeIncreased), ReiFoldShapes.largeIncreased)
        assertEquals(RoundedCornerShape(Radius.extraLarge), ReiFoldShapes.extraLarge)
        assertEquals(RoundedCornerShape(Radius.extraLargeIncreased), ReiFoldShapes.extraLargeIncreased)
        assertEquals(RoundedCornerShape(Radius.extraExtraLarge), ReiFoldShapes.extraExtraLarge)
    }

    @Test
    fun `emphasised styles are heavier than their base style`() {
        val pairs = listOf(
            ReiFoldTypography.displayLarge to ReiFoldTypography.displayLargeEmphasized,
            ReiFoldTypography.headlineMedium to ReiFoldTypography.headlineMediumEmphasized,
            ReiFoldTypography.titleLarge to ReiFoldTypography.titleLargeEmphasized,
            ReiFoldTypography.bodyMedium to ReiFoldTypography.bodyMediumEmphasized,
        )

        pairs.forEach { (base, emphasised) ->
            val baseWeight = (base.fontWeight ?: FontWeight.Normal).weight
            val emphasisedWeight = (emphasised.fontWeight ?: FontWeight.Normal).weight
            assertTrue(emphasisedWeight > baseWeight)
        }
    }
}
