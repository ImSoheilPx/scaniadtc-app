package ir.pxcommunity.scaniadtc

import android.content.Context
import android.content.Intent

// Play handles updates for this channel.
fun latest(): Release? = null

@Suppress("UNUSED_PARAMETER")
fun prepareUpdate(context: Context, release: Release, progress: (Int) -> Unit): Intent =
    error("Managed by Google Play")
