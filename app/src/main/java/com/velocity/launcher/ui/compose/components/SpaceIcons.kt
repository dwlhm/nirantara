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
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.velocity.launcher.R
import com.velocity.launcher.data.Spaces

/**
 * One icon choice for a space, paired with the key persisted in [com.velocity.launcher.data.Space.iconKey]
 * and the name TalkBack reads for it ([label]).
 */
data class SpaceIcon(val key: String, val icon: ImageVector, @StringRes val label: Int)

/**
 * Ordered catalog of the 30 icons a space can carry. Biasa's `"home"` is first; any unknown key
 * falls back to it so a renamed or removed key never crashes the pill or switcher.
 */
object SpaceIcons {
    val catalog: List<SpaceIcon> = listOf(
        SpaceIcon(Spaces.BIASA_ICON, Icons.Outlined.Home, R.string.space_icon_home),
        SpaceIcon("work", Icons.Outlined.WorkOutline, R.string.space_icon_work),
        SpaceIcon("center_focus_strong", Icons.Outlined.CenterFocusStrong, R.string.space_icon_center_focus_strong),
        SpaceIcon("bedtime", Icons.Outlined.Bedtime, R.string.space_icon_bedtime),
        SpaceIcon("directions_car", Icons.Outlined.DirectionsCar, R.string.space_icon_directions_car),
        SpaceIcon("fitness_center", Icons.Outlined.FitnessCenter, R.string.space_icon_fitness_center),
        SpaceIcon("school", Icons.Outlined.School, R.string.space_icon_school),
        SpaceIcon("flight", Icons.Outlined.Flight, R.string.space_icon_flight),
        SpaceIcon("sports_esports", Icons.Outlined.SportsEsports, R.string.space_icon_sports_esports),
        SpaceIcon("menu_book", Icons.AutoMirrored.Outlined.MenuBook, R.string.space_icon_menu_book),
        SpaceIcon("weekend", Icons.Outlined.Weekend, R.string.space_icon_weekend),
        SpaceIcon("local_cafe", Icons.Outlined.LocalCafe, R.string.space_icon_local_cafe),
        SpaceIcon("music_note", Icons.Outlined.MusicNote, R.string.space_icon_music_note),
        SpaceIcon("movie", Icons.Outlined.Movie, R.string.space_icon_movie),
        SpaceIcon("photo_camera", Icons.Outlined.PhotoCamera, R.string.space_icon_photo_camera),
        SpaceIcon("brush", Icons.Outlined.Brush, R.string.space_icon_brush),
        SpaceIcon("code", Icons.Outlined.Code, R.string.space_icon_code),
        SpaceIcon("terminal", Icons.Outlined.Terminal, R.string.space_icon_terminal),
        SpaceIcon("shopping_bag", Icons.Outlined.ShoppingBag, R.string.space_icon_shopping_bag),
        SpaceIcon("account_balance_wallet", Icons.Outlined.AccountBalanceWallet, R.string.space_icon_account_balance_wallet),
        SpaceIcon("favorite", Icons.Outlined.FavoriteBorder, R.string.space_icon_favorite),
        SpaceIcon("star", Icons.Outlined.StarOutline, R.string.space_icon_star),
        SpaceIcon("bolt", Icons.Outlined.Bolt, R.string.space_icon_bolt),
        SpaceIcon("eco", Icons.Outlined.Eco, R.string.space_icon_eco),
        SpaceIcon("pets", Icons.Outlined.Pets, R.string.space_icon_pets),
        SpaceIcon("child_care", Icons.Outlined.ChildCare, R.string.space_icon_child_care),
        SpaceIcon("restaurant", Icons.Outlined.Restaurant, R.string.space_icon_restaurant),
        SpaceIcon("self_improvement", Icons.Outlined.SelfImprovement, R.string.space_icon_self_improvement),
        SpaceIcon("public", Icons.Outlined.Public, R.string.space_icon_public),
        SpaceIcon("lock", Icons.Outlined.Lock, R.string.space_icon_lock)
    )

    private val byKey: Map<String, ImageVector> = catalog.associate { it.key to it.icon }

    /** The icon for [key], falling back to the home icon when [key] is unknown. */
    fun iconFor(key: String): ImageVector = byKey[key] ?: catalog.first().icon
}
