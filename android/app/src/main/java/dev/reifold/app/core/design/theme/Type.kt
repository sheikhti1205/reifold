package dev.reifold.app.core.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One radius family across the full Expressive scale. Chips and inputs take the
 * small end, row groups and cards the middle, sheets and dialogs the large end.
 * A component picks the slot that matches how much surface it covers, so a
 * larger radius always means a larger moment.
 */
object Radius {
    val xs = 6.dp
    val small = 10.dp
    val medium = 14.dp
    val large = 22.dp
    val extraLarge = 28.dp
    val largeIncreased = 26.dp
    val extraLargeIncreased = 32.dp
    val extraExtraLarge = 36.dp
}

internal val ReiFoldShapes = Shapes(
    extraSmall = RoundedCornerShape(Radius.xs),
    small = RoundedCornerShape(Radius.small),
    medium = RoundedCornerShape(Radius.medium),
    large = RoundedCornerShape(Radius.large),
    extraLarge = RoundedCornerShape(Radius.extraLarge),
    largeIncreased = RoundedCornerShape(Radius.largeIncreased),
    extraLargeIncreased = RoundedCornerShape(Radius.extraLargeIncreased),
    extraExtraLarge = RoundedCornerShape(Radius.extraExtraLarge),
)

/**
 * System sans with a fixed hierarchy. Sizes are sp so the user's font scale
 * applies; nothing in the app overrides them with hard-coded text sizes.
 *
 * Every style carries an emphasised partner one weight step heavier. The base
 * style stays for body text and secondary labels; the emphasised partner is for
 * the one element a screen or surface is about.
 */
private val DisplayLarge = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 40.sp,
    lineHeight = 48.sp,
    letterSpacing = (-0.5).sp,
)

private val DisplayMedium = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 32.sp,
    lineHeight = 40.sp,
    letterSpacing = (-0.4).sp,
)

private val DisplaySmall = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 28.sp,
    lineHeight = 36.sp,
    letterSpacing = (-0.3).sp,
)

private val HeadlineLarge = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 26.sp,
    lineHeight = 34.sp,
    letterSpacing = (-0.2).sp,
)

private val HeadlineMedium = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 24.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.2).sp,
)

private val HeadlineSmall = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 20.sp,
    lineHeight = 28.sp,
    letterSpacing = (-0.1).sp,
)

private val TitleLarge = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 17.sp,
    lineHeight = 24.sp,
)

private val TitleMedium = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 24.sp,
)

private val TitleSmall = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
)

private val BodyLarge = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 24.sp,
)

private val BodyMedium = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Normal,
    fontSize = 15.sp,
    lineHeight = 22.sp,
)

private val BodySmall = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp,
)

private val LabelLarge = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Medium,
    fontSize = 14.sp,
    lineHeight = 20.sp,
    letterSpacing = 0.1.sp,
)

private val LabelMedium = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    letterSpacing = 0.2.sp,
)

private val LabelSmall = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.6.sp,
)

/** One weight step heavier, which is all an emphasised style needs to lead. */
private fun TextStyle.emphasised(): TextStyle = copy(
    fontWeight = if ((fontWeight ?: FontWeight.Normal).weight < FontWeight.SemiBold.weight) {
        FontWeight.SemiBold
    } else {
        FontWeight.Bold
    },
)

internal val ReiFoldTypography = Typography(
    displayLarge = DisplayLarge,
    displayMedium = DisplayMedium,
    displaySmall = DisplaySmall,
    headlineLarge = HeadlineLarge,
    headlineMedium = HeadlineMedium,
    headlineSmall = HeadlineSmall,
    titleLarge = TitleLarge,
    titleMedium = TitleMedium,
    titleSmall = TitleSmall,
    bodyLarge = BodyLarge,
    bodyMedium = BodyMedium,
    bodySmall = BodySmall,
    labelLarge = LabelLarge,
    labelMedium = LabelMedium,
    labelSmall = LabelSmall,
    displayLargeEmphasized = DisplayLarge.emphasised(),
    displayMediumEmphasized = DisplayMedium.emphasised(),
    displaySmallEmphasized = DisplaySmall.emphasised(),
    headlineLargeEmphasized = HeadlineLarge.emphasised(),
    headlineMediumEmphasized = HeadlineMedium.emphasised(),
    headlineSmallEmphasized = HeadlineSmall.emphasised(),
    titleLargeEmphasized = TitleLarge.emphasised(),
    titleMediumEmphasized = TitleMedium.emphasised(),
    titleSmallEmphasized = TitleSmall.emphasised(),
    bodyLargeEmphasized = BodyLarge.emphasised(),
    bodyMediumEmphasized = BodyMedium.emphasised(),
    bodySmallEmphasized = BodySmall.emphasised(),
    labelLargeEmphasized = LabelLarge.emphasised(),
    labelMediumEmphasized = LabelMedium.emphasised(),
    labelSmallEmphasized = LabelSmall.emphasised(),
)

/** Spacing scale. Only these steps are used inside the app. */
object Spacing {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val huge = 40.dp
    val giant = 48.dp
}
