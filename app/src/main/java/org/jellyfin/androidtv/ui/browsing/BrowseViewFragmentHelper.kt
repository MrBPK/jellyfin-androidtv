package org.jellyfin.androidtv.ui.browsing

import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.androidtv.data.repository.ItemRepository
import org.jellyfin.androidtv.preference.LiveTvPreferences
import org.jellyfin.preference.Preference
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.liveTvApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.LocationType
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.TimerInfoDto
import org.jellyfin.sdk.model.api.TimerInfoDtoQueryResult
import org.jellyfin.sdk.model.serializer.toUUIDOrNull
import org.koin.android.ext.android.inject
import java.util.UUID

/**
 * A row of Live TV channels sharing a tag. The server tags M3U channels with their playlist's name, e.g. a language.
 */
data class ChannelRow(val tag: String, val channels: List<BaseItemDto>)

fun EnhancedBrowseFragment.getLiveTvRecordingsAndTimers(
	callback: (recordings: BaseItemDtoQueryResult, timers: TimerInfoDtoQueryResult, channelRows: List<ChannelRow>) -> Unit,
	errorCallback: (exception: Throwable) -> Unit,
) {
	val api by inject<ApiClient>()
	val liveTvPreferences by inject<LiveTvPreferences>()

	lifecycleScope.launch {
		runCatching {
			val recordings = async(Dispatchers.IO) {
				api.liveTvApi.getRecordings(
					fields = ItemRepository.itemFields,
					enableImages = true,
					limit = 40,
				).content
			}

			val timers = async(Dispatchers.IO) {
				api.liveTvApi.getTimers().content
			}

			// Optional, so a failure here only means no grouped rows.
			val channelRows = async(Dispatchers.IO) {
				runCatching { getChannelRows(api, liveTvPreferences) }.getOrDefault(emptyList())
			}

			Triple(recordings.await(), timers.await(), channelRows.await())
		}.fold(
			onSuccess = { (recordings, timers, channelRows) -> callback(recordings, timers, channelRows) },
			onFailure = { exception -> errorCallback(exception) }
		)
	}
}

private suspend fun getChannelRows(api: ApiClient, liveTvPreferences: LiveTvPreferences): List<ChannelRow> {
	if (liveTvPreferences.shouldUpdate) liveTvPreferences.update()

	val channels = api.liveTvApi.getLiveTvChannels(
		fields = ItemRepository.itemFields + ItemFields.TAGS,
		sortBy = setOf(ItemSortBy.SORT_NAME),
	).content.items
	val channelsByTag = channels
		.flatMap { channel -> channel.tags.orEmpty().map { tag -> tag to channel } }
		.groupBy({ it.first }, { it.second })

	return channelsByTag.keys
		.sortedWith(String.CASE_INSENSITIVE_ORDER)
		.inSavedOrder(liveTvPreferences[LiveTvPreferences.rowOrder]) { it }
		.map { tag ->
			ChannelRow(
				tag = tag,
				channels = channelsByTag.getValue(tag)
					.inSavedOrder(liveTvPreferences[LiveTvPreferences.rowChannelOrder(tag)]) { it.id.toString() },
			)
		}
}

/**
 * Items listed in [savedOrder] (keys, one per line) come first in that order; the rest keep their current order.
 */
internal fun <T> List<T>.inSavedOrder(savedOrder: String, key: (T) -> String): List<T> {
	val positions = savedOrder.lines().filter { it.isNotBlank() }.withIndex().associate { (index, value) -> value to index }
	return sortedBy { positions[key(it)] ?: Int.MAX_VALUE }
}

fun EnhancedBrowseFragment.saveChannelRowOrder(tags: List<String>) =
	saveLiveTvPreference(LiveTvPreferences.rowOrder, tags.joinToString("\n"))

fun EnhancedBrowseFragment.saveChannelOrder(tag: String, channelIds: List<UUID>) =
	saveLiveTvPreference(LiveTvPreferences.rowChannelOrder(tag), channelIds.joinToString("\n"))

private fun EnhancedBrowseFragment.saveLiveTvPreference(preference: Preference<String>, value: String) {
	val liveTvPreferences by inject<LiveTvPreferences>()

	// Not tied to the screen, so leaving right after a change still saves it.
	ProcessLifecycleOwner.get().lifecycleScope.launch(Dispatchers.IO) {
		liveTvPreferences.transaction { this[preference] = value }
	}
}

fun EnhancedBrowseFragment.getLiveTvTimers(
	callback: (timers: TimerInfoDtoQueryResult) -> Unit,
	errorCallback: (exception: Throwable) -> Unit,
) {
	val api by inject<ApiClient>()

	lifecycleScope.launch {
		runCatching {
			withContext(Dispatchers.IO) {
				api.liveTvApi.getTimers().content
			}
		}.fold(
			onSuccess = { timers -> callback(timers) },
			onFailure = { exception -> errorCallback(exception) }
		)
	}
}

fun getTimerProgramInfo(timer: TimerInfoDto): BaseItemDto {
	val programInfo = timer.programInfo ?: BaseItemDto(
		id = requireNotNull(timer.id?.toUUIDOrNull()),
		channelName = timer.channelName,
		name = timer.name.orEmpty(),
		type = BaseItemKind.PROGRAM,
		timerId = timer.id,
		seriesTimerId = timer.seriesTimerId,
		startDate = timer.startDate,
		endDate = timer.endDate,
		mediaType = MediaType.UNKNOWN,
	)
	return programInfo.copy(
		locationType = LocationType.VIRTUAL,
	)
}
