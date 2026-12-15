package com.velocity.launcher.ui.compose.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector
import com.velocity.launcher.data.Spaces

/** One icon choice for a space, paired with the key persisted in [com.velocity.launcher.data.Space.iconKey]. */
data class SpaceIcon(val key: String, val icon: ImageVector)

/**
 * Ordered catalog of the 30 icons a space can carry. Biasa's `"home"` is first; any unknown key
 * falls back to it so a renamed or removed key never crashes the pill or switcher.
 */
object SpaceIcons {
    val catalog: List<SpaceIcon> = listOf(
        SpaceIcon(Spaces.BIASA_ICON, Icons.Outlined.Home),
        SpaceIcon("work", Icons.Outlined.WorkOutline),
        SpaceIcon("center_focus_strong", Icons.Outlined.CenterFocusStrong),
        SpaceIcon("bedtime", Icons.Outlined.Bedtime),
        SpaceIcon("directions_car", Icons.Outlined.DirectionsCar),
        SpaceIcon("fitness_center", Icons.Outlined.FitnessCenter),
        SpaceIcon("school", Icons.Outlined.School),
        SpaceIcon("flight", Icons.Outlined.Flight),
        SpaceIcon("sports_esports", Icons.Outlined.SportsEsports),
        SpaceIcon("menu_book", Icons.AutoMirrored.Outlined.MenuBook),
        SpaceIcon("weekend", Icons.Outlined.Weekend),
        SpaceIcon("local_cafe", Icons.Outlined.LocalCafe),
        SpaceIcon("music_note", Icons.Outlined.MusicNote),
        SpaceIcon("movie", Icons.Outlined.Movie),
        SpaceIcon("photo_camera", Icons.Outlined.PhotoCamera),
        SpaceIcon("brush", Icons.Outlined.Brush),
        SpaceIcon("code", Icons.Outlined.Code),
        SpaceIcon("terminal", Icons.Outlined.Terminal),
        SpaceIcon("shopping_bag", Icons.Outlined.ShoppingBag),
        SpaceIcon("account_balance_wallet", Icons.Outlined.AccountBalanceWallet),
        SpaceIcon("favorite", Icons.Outlined.FavoriteBorder),
        SpaceIcon("star", Icons.Outlined.StarOutline),
        SpaceIcon("bolt", Icons.Outlined.Bolt),
        SpaceIcon("eco", Icons.Outlined.Eco),
        SpaceIcon("pets", Icons.Outlined.Pets),
        SpaceIcon("child_care", Icons.Outlined.ChildCare),
        SpaceIcon("restaurant", Icons.Outlined.Restaurant),
        SpaceIcon("self_improvement", Icons.Outlined.SelfImprovement),
        SpaceIcon("public", Icons.Outlined.Public),
        SpaceIcon("lock", Icons.Outlined.Lock)
    )

    private val byKey: Map<String, ImageVector> = catalog.associate { it.key to it.icon }

    /** The icon for [key], falling back to the home icon when [key] is unknown. */
    fun iconFor(key: String): ImageVector = byKey[key] ?: catalog.first().icon
}
