package com.velocity.launcher.ui.compose.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.velocity.launcher.R
import com.velocity.launcher.data.AppModel

/** What a screen reader says for this app: a work app is named as such, its label being the personal one's. */
@Composable
fun AppModel.spokenLabel(): String =
    if (isWorkProfile) stringResource(R.string.app_work, label) else label
