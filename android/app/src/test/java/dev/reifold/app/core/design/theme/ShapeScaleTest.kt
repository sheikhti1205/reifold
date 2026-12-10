package dev.reifold.app.core.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Expressive shape scale only works if it actually rises. A component that
 * picks a larger slot must read as a larger surface, so the order is pinned
 * here rather than trusted to the resource file.
 */
class ShapeScaleTest {

    @Test
    fun `radii rise from chips to large surfaces`() {
        val sizes = listOf(
            ReiFoldShapes.extraSmall,
            ReiFoldShapes.small,
            ReiFoldShapes.medium,
            ReiFoldShapes.large,
            ReiFoldShapes.largeIncreased,
            ReiFoldShapes.extraLarge,
            ReiFoldShapes.extraLargeIncreased,
            ReiFoldShapes.extraExtraLarge,
        ).map { (it as RoundedCornerShape).topStart.value }

        assertTrue(sizes.zipWithNext().all { (smaller, larger) -> smaller < larger })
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
            assertTrue(emphasised.fontWeight.weight > base.fontWeight.weight)
        }
    }
}
