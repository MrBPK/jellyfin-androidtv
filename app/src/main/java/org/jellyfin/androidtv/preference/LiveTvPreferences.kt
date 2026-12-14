package org.jellyfin.androidtv.preference

import org.jellyfin.androidtv.preference.store.DisplayPreferencesStore
import org.jellyfin.preference.booleanPreference
import org.jellyfin.preference.stringPreference
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.api.ItemSortBy

class LiveTvPreferences(
	api: ApiClient,
) : DisplayPreferencesStore(
	displayPreferencesId = "livetv",
	api = api,
) {
	companion object {
		val channelOrder = stringPreference("livetv-channelorder", ItemSortBy.DATE_PLAYED.name)
		val colorCodeGuide = booleanPreference("guide-colorcodedbackgrounds", false)
		val favsAtTop = booleanPreference("livetv-favoritechannelsattop", true)
		val showHDIndicator = booleanPreference("guide-indicator-hd", false)
		val showLiveIndicator = booleanPreference("guide-indicator-live", true)
		val showNewIndicator = booleanPreference("guide-indicator-new", false)
		val showPremiereIndicator = booleanPreference("guide-indicator-premiere", true)
		val showRepeatIndicator = booleanPreference("guide-indicator-repeat", false)

		/**
		 * Order of the channel rows on the Live TV screen: row tags, one per line. Rows not listed follow by name.
		 */
		val rowOrder = stringPreference("livetv-roworder", "")

		/**
		 * Order of the channels in the row for [tag]: channel ids, one per line. Channels not listed follow by name.
		 */
		fun rowChannelOrder(tag: String) = stringPreference("livetv-rowchannels-$tag", "")
	}
}
