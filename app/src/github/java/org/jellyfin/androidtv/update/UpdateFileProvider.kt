package org.jellyfin.androidtv.update

import androidx.core.content.FileProvider

/** Shares a downloaded update with Android's package installer. Its own class, so it can't clash with a library's FileProvider. */
class UpdateFileProvider : FileProvider()
