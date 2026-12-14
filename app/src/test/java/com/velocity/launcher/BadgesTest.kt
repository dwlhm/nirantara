package com.velocity.launcher

import android.os.UserHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.velocity.launcher.data.AppKey
import com.velocity.launcher.data.AppModel
import com.velocity.launcher.data.Badges
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.set
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * The notification dot belongs to one app in one profile: a work notification does not mark the
 * personal app, and muting one app's badge leaves its other profile's copy alone.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BadgesTest {

    private val pkgs = listOf("a", "b", "c")
    private val profiles = listOf(0, 10)

    private fun app(pkg: String, userId: Int) = AppModel(
        label = pkg,
        packageName = pkg,
        className = "Main",
        userHandle = UserHandle.getUserHandleForUid(userId * 100_000),
        appKey = AppKey(pkg, "Main", userId.toLong()).token
    )

    @Test
    fun aDotShowsExactlyForANotifiedUnmutedAppInItsOwnProfile() = runBlocking<Unit> {
        val apps = pkgs.flatMap { p -> profiles.map { u -> app(p, u) } }
        val arbApps = Arb.set(Arb.element(apps), 0..apps.size)
        checkAll(PropTestConfig(seed = 20261214L, iterations = 300), arbApps, arbApps) { notifiedApps, mutedApps ->
            val notified = notifiedApps.map { Badges.key(it.packageName, it.userHandle.hashCode()) }.toSet()
            val muted = mutedApps.map { it.appKey }.toSet()
            for (app in apps) {
                assertEquals("$app", app in notifiedApps && app !in mutedApps, Badges.shows(app, notified, muted))
            }
        }
    }

    @Test
    fun aWorkNotificationDoesNotMarkThePersonalApp() {
        val notified = setOf(Badges.key("a", 10))
        assertEquals(false, Badges.shows(app("a", 0), notified, emptySet()))
        assertEquals(true, Badges.shows(app("a", 10), notified, emptySet()))
    }
}
