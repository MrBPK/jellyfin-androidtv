package org.jellyfin.androidtv.ui.playback.overlay

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import androidx.leanback.app.PlaybackSupportFragment
import androidx.leanback.app.PlaybackSupportFragmentGlueHost
import androidx.leanback.widget.Action
import androidx.leanback.widget.OnActionClickedListener
import androidx.leanback.widget.PlaybackSeekDataProvider
import androidx.leanback.widget.PlaybackSeekUi
import org.jellyfin.androidtv.ui.playback.overlay.action.CustomAction

/**
 * How long after the last left/right press on the seek bar the seek is applied.
 */
private const val SEEK_CONFIRM_DELAY_MS = 1000L

class CustomPlaybackFragmentGlueHost(
	private val fragment: PlaybackSupportFragment,
) : PlaybackSupportFragmentGlueHost(fragment) {
	override fun setOnActionClickedListener(listener: OnActionClickedListener?) {
		if (listener == null) {
			fragment.setOnPlaybackItemViewClickedListener(null)
			return
		}

		fragment.setOnPlaybackItemViewClickedListener { itemViewHolder, item, _, _ ->
			// Call our custom function and pass the view instance
			if (item is CustomAction) item.onCustomActionClicked(itemViewHolder.view)
			if (item is Action) listener.onActionClicked(item)
		}
	}

	override fun setPlaybackSeekUiClient(client: PlaybackSeekUi.Client?) {
		super.setPlaybackSeekUiClient(client?.let(::AutoConfirmSeekClient))
	}

	/**
	 * Leanback pauses playback while the seek bar is scrubbed and only seeks once OK is pressed.
	 * Press OK on the user's behalf shortly after the last scrub step, so playback resumes on its own.
	 */
	private inner class AutoConfirmSeekClient(
		private val client: PlaybackSeekUi.Client,
	) : PlaybackSeekUi.Client() {
		private val handler = Handler(Looper.getMainLooper())
		private var seekBar: View? = null

		private val confirm = Runnable {
			// OK on the seek bar is the only public way to end leanback's seek mode,
			// and it ends it exactly as the user pressing OK would.
			val seekBar = seekBar?.takeIf { it.isFocused } ?: return@Runnable
			seekBar.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
			seekBar.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
		}

		override fun isSeekEnabled(): Boolean = client.isSeekEnabled

		override fun getPlaybackSeekDataProvider(): PlaybackSeekDataProvider? = client.playbackSeekDataProvider

		override fun onSeekStarted() {
			// Seeking starts from a left/right press on the focused seek bar.
			seekBar = fragment.view?.findFocus()
			client.onSeekStarted()
			scheduleConfirm()
		}

		override fun onSeekPositionChanged(pos: Long) {
			client.onSeekPositionChanged(pos)
			scheduleConfirm()
		}

		override fun onSeekFinished(cancelled: Boolean) {
			handler.removeCallbacks(confirm)
			seekBar = null
			client.onSeekFinished(cancelled)
		}

		private fun scheduleConfirm() {
			handler.removeCallbacks(confirm)
			handler.postDelayed(confirm, SEEK_CONFIRM_DELAY_MS)
		}
	}
}
