package com.velocity.launcher.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.velocity.launcher.R

/**
 * The three families of docs/design (README, Tipografi), bundled under res/font with their OFL
 * licences in assets/licenses: Bricolage Grotesque for the clock, titles and rail letters, Figtree
 * for everything else, IBM Plex Mono for numbers that must line up.
 */
@OptIn(ExperimentalTextApi::class)
object ArusFonts {

    private fun variable(res: Int, weight: Int) =
        Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

    val display: FontFamily = FontFamily(
        variable(R.font.bricolage_grotesque, 300),
        variable(R.font.bricolage_grotesque, 400),
        variable(R.font.bricolage_grotesque, 500),
        variable(R.font.bricolage_grotesque, 600),
        variable(R.font.bricolage_grotesque, 700)
    )

    val sans: FontFamily = FontFamily(
        variable(R.font.figtree, 400),
        variable(R.font.figtree, 500),
        variable(R.font.figtree, 600),
        variable(R.font.figtree, 700)
    )

    val mono: FontFamily = FontFamily(Font(R.font.ibm_plex_mono_medium, FontWeight.Medium))

    /** Material's type scale with every style set in Figtree. */
    val typography: Typography = Typography().let { t ->
        Typography(
            displayLarge = t.displayLarge.copy(fontFamily = display),
            displayMedium = t.displayMedium.copy(fontFamily = display),
            displaySmall = t.displaySmall.copy(fontFamily = display),
            headlineLarge = t.headlineLarge.copy(fontFamily = display),
            headlineMedium = t.headlineMedium.copy(fontFamily = display),
            headlineSmall = t.headlineSmall.copy(fontFamily = display),
            titleLarge = t.titleLarge.copy(fontFamily = display),
            titleMedium = t.titleMedium.copy(fontFamily = sans),
            titleSmall = t.titleSmall.copy(fontFamily = sans),
            bodyLarge = t.bodyLarge.copy(fontFamily = sans),
            bodyMedium = t.bodyMedium.copy(fontFamily = sans),
            bodySmall = t.bodySmall.copy(fontFamily = sans),
            labelLarge = t.labelLarge.copy(fontFamily = sans),
            labelMedium = t.labelMedium.copy(fontFamily = sans),
            labelSmall = t.labelSmall.copy(fontFamily = sans)
        )
    }
}
