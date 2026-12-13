package com.velocity.launcher.debug.perf

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import com.velocity.launcher.BuildConfig
import com.velocity.launcher.util.PerfOverlayDelegate

/**
 * Installs the debug performance overlay before the first activity is created.
 *
 * Declared only in the debug manifest, so the release build has neither this class
 * nor a [PerfOverlayDelegate] assignment. Android creates every declared provider
 * before [android.app.Application.onCreate], which is what lets the launcher read
 * [PerfOverlayDelegate.api] once during its first composition.
 */
class DebugPerfOverlayProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        if (BuildConfig.DEBUG) {
            PerfOverlayDelegate.api = DebugPerfOverlayHost
        }
        return true
    }

    // The provider exists only for its onCreate side effect. It is not exported and
    // holds no data, so every accessor below reports "nothing here" rather than
    // throwing in a code path no caller can reach.
    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
