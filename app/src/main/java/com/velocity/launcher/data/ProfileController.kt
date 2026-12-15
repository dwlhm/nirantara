package com.velocity.launcher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

/**
 * Snapshot of secondary Android user profiles visible to the launcher: Work Profile (managed) and
 * Android 15 Private Space. Used to keep profile controls zero-pixel when absent and to sync Work
 * Profile quiet mode with Spaces.
 */
data class ProfileStatus(
    val hasWorkProfile: Boolean = false,
    val isWorkProfilePaused: Boolean = false,
    val hasPrivateSpace: Boolean = false,
    val isPrivateSpaceLocked: Boolean = true
)

object ProfileController {

    fun inspect(context: Context): ProfileStatus {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return ProfileStatus()
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
            ?: return ProfileStatus()
        val myUser = Process.myUserHandle()

        val profiles = try {
            launcherApps.profiles
        } catch (_: Exception) {
            return ProfileStatus()
        }

        var workHandle: UserHandle? = null
        var privateHandle: UserHandle? = null
        for (handle in profiles) {
            if (handle == myUser) continue
            when (classify(handle, launcherApps)) {
                UserProfileType.WORK -> if (workHandle == null) workHandle = handle
                UserProfileType.PRIVATE -> if (privateHandle == null) privateHandle = handle
                else -> Unit
            }
        }

        val workPaused = workHandle?.let { isQuiet(userManager, it) } ?: false
        val privateLocked = privateHandle?.let { isQuiet(userManager, it) } ?: true
        return ProfileStatus(
            hasWorkProfile = workHandle != null,
            isWorkProfilePaused = workPaused,
            hasPrivateSpace = privateHandle != null,
            isPrivateSpaceLocked = privateLocked
        )
    }

    /** Pauses or resumes the managed Work Profile via OS Quiet Mode (API 28+, default launcher role). */
    fun setWorkProfilePaused(context: Context, paused: Boolean): Boolean {
        val handle = findProfile(context, UserProfileType.WORK) ?: return false
        return requestQuiet(context, handle, paused)
    }

    /** Locks or unlocks Android 15 Private Space via OS Quiet Mode (API 35+, ACCESS_HIDDEN_PROFILES). */
    fun setPrivateSpaceLocked(context: Context, locked: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return false
        val handle = findProfile(context, UserProfileType.PRIVATE) ?: return false
        return requestQuiet(context, handle, locked)
    }

    private fun findProfile(context: Context, target: UserProfileType): UserHandle? {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return null
        val myUser = Process.myUserHandle()
        val profiles = try {
            launcherApps.profiles
        } catch (_: Exception) {
            return null
        }
        return profiles.firstOrNull { it != myUser && classify(it, launcherApps) == target }
    }

    private fun classify(handle: UserHandle, launcherApps: LauncherApps): UserProfileType {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            try {
                val userType = launcherApps.getLauncherUserInfo(handle)?.userType
                if (userType != null) {
                    return when (userType) {
                        UserManager.USER_TYPE_PROFILE_PRIVATE -> UserProfileType.PRIVATE
                        UserManager.USER_TYPE_PROFILE_MANAGED -> UserProfileType.WORK
                        UserManager.USER_TYPE_PROFILE_CLONE -> UserProfileType.OTHER
                        else -> UserProfileType.OTHER
                    }
                }
            } catch (_: Exception) {
                // Fall through to legacy assumption
            }
        }
        return UserProfileType.WORK
    }

    private fun isQuiet(userManager: UserManager, handle: UserHandle): Boolean {
        return try {
            userManager.isQuietModeEnabled(handle)
        } catch (_: Exception) {
            false
        }
    }

    private fun requestQuiet(context: Context, handle: UserHandle, enableQuiet: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager ?: return false
        return try {
            userManager.requestQuietModeEnabled(enableQuiet, handle)
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
