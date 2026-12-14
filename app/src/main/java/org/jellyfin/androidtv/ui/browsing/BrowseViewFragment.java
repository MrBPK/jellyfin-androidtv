package org.jellyfin.androidtv.ui.browsing;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.PopupMenu;

import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.Row;

import org.jellyfin.androidtv.R;
import org.jellyfin.androidtv.auth.repository.UserRepository;
import org.jellyfin.androidtv.constant.ChangeTriggerType;
import org.jellyfin.androidtv.constant.Extras;
import org.jellyfin.androidtv.constant.LiveTvOption;
import org.jellyfin.androidtv.constant.QueryType;
import org.jellyfin.androidtv.data.querying.GetSeriesTimersRequest;
import org.jellyfin.androidtv.ui.GridButton;
import org.jellyfin.androidtv.ui.itemhandling.BaseRowItem;
import org.jellyfin.androidtv.ui.itemhandling.ItemRowAdapter;
import org.jellyfin.androidtv.ui.presentation.GridButtonPresenter;
import org.jellyfin.androidtv.ui.presentation.MutableObjectAdapter;
import org.jellyfin.androidtv.util.KeyProcessor;
import org.jellyfin.androidtv.util.Utils;
import org.jellyfin.sdk.model.api.BaseItemDto;
import org.jellyfin.sdk.model.api.BaseItemKind;
import org.jellyfin.sdk.model.api.CollectionType;
import org.jellyfin.sdk.model.api.TimerInfoDto;
import org.jellyfin.sdk.model.api.request.GetNextUpRequest;
import org.koin.java.KoinJavaComponent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import timber.log.Timber;

public class BrowseViewFragment extends EnhancedBrowseFragment {
    private static final int MENU_MOVE_TO_START = 1;
    private static final int MENU_MOVE_LEFT = 2;
    private static final int MENU_MOVE_RIGHT = 3;
    private static final int MENU_MOVE_ROW_TO_TOP = 4;
    private static final int MENU_MOVE_ROW_UP = 5;
    private static final int MENU_MOVE_ROW_DOWN = 6;
    private static final int MENU_MORE_OPTIONS = 7;

    private boolean isLiveTvLibrary;
    // Live TV channel rows, e.g. one per language, in screen order. Shown together, right before the views row.
    private List<ChannelRow> channelRowData = new ArrayList<>();
    private final List<ListRow> channelRows = new ArrayList<>();

    @Override
    protected void setupQueries(final RowLoader rowLoader) {
        CollectionType type = mFolder != null && mFolder.getCollectionType() != null ? mFolder.getCollectionType() : CollectionType.UNKNOWN;
        switch (type) {
            case MOVIES:
                itemType = BaseItemKind.MOVIE;

                //Resume
                mRows.add(new BrowseRowDef(getString(R.string.lbl_continue_watching), BrowsingUtils.createResumeItemsRequest(mFolder.getId(), BaseItemKind.MOVIE), 0, new ChangeTriggerType[]{ChangeTriggerType.MoviePlayback}));

                //Latest
                mRows.add(new BrowseRowDef(getString(R.string.lbl_latest), BrowsingUtils.createLatestMediaRequest(mFolder.getId()), new ChangeTriggerType[]{ChangeTriggerType.MoviePlayback, ChangeTriggerType.LibraryUpdated}));

                //Favorites
                mRows.add(new BrowseRowDef(getString(R.string.lbl_favorites), BrowsingUtils.createFavoriteItemsRequest(mFolder.getId(), BaseItemKind.MOVIE), 60, new ChangeTriggerType[]{ChangeTriggerType.LibraryUpdated, ChangeTriggerType.FavoriteUpdate}));

                //Collections
                mRows.add(new BrowseRowDef(getString(R.string.lbl_collections), BrowsingUtils.createCollectionsRequest(mFolder.getId()), 60, new ChangeTriggerType[]{ChangeTriggerType.LibraryUpdated}));

                rowLoader.loadRows(mRows);
                break;
            case TVSHOWS:
                itemType = BaseItemKind.SERIES;

                //Resume
                mRows.add(new BrowseRowDef(getString(R.string.lbl_continue_watching), BrowsingUtils.createResumeItemsRequest(mFolder.getId(), BaseItemKind.EPISODE), 0, new ChangeTriggerType[]{ChangeTriggerType.TvPlayback}));

                //Next up
                GetNextUpRequest getNextUpRequest = BrowsingUtils.createGetNextUpRequest(mFolder.getId());
                mRows.add(new BrowseRowDef(getString(R.string.lbl_next_up), getNextUpRequest, new ChangeTriggerType[]{ChangeTriggerType.TvPlayback}));

                //Latest content added
                mRows.add(new BrowseRowDef(getString(R.string.lbl_latest), BrowsingUtils.createLatestMediaRequest(mFolder.getId(), BaseItemKind.EPISODE, true), new ChangeTriggerType[]{ChangeTriggerType.LibraryUpdated}));

                //Favorites
                mRows.add(new BrowseRowDef(getString(R.string.lbl_favorites), BrowsingUtils.createFavoriteItemsRequest(mFolder.getId(), BaseItemKind.SERIES), 60, new ChangeTriggerType[]{ChangeTriggerType.LibraryUpdated, ChangeTriggerType.FavoriteUpdate}));

                rowLoader.loadRows(mRows);
                break;
            case MUSIC:
                //Latest
                mRows.add(new BrowseRowDef(getString(R.string.lbl_latest), BrowsingUtils.createLatestMediaRequest(mFolder.getId(), BaseItemKind.AUDIO, true), new ChangeTriggerType[]{ChangeTriggerType.LibraryUpdated}));

                //Last Played
                mRows.add(new BrowseRowDef(getString(R.string.lbl_last_played), BrowsingUtils.createLastPlayedRequest(mFolder.getId()), 0, false, true, new ChangeTriggerType[]{ChangeTriggerType.MusicPlayback, ChangeTriggerType.LibraryUpdated}));

                //Favorites
                mRows.add(new BrowseRowDef(getString(R.string.lbl_favorites), BrowsingUtils.createFavoriteItemsRequest(mFolder.getId(), BaseItemKind.MUSIC_ALBUM), 60, false, true, new ChangeTriggerType[]{ChangeTriggerType.LibraryUpdated, ChangeTriggerType.FavoriteUpdate}));

                //AudioPlaylists
                mRows.add(new BrowseRowDef(getString(R.string.lbl_playlists), BrowsingUtils.createPlaylistsRequest(), 60, false, true, new ChangeTriggerType[]{ChangeTriggerType.LibraryUpdated}, QueryType.AudioPlaylists));

                rowLoader.loadRows(mRows);
                break;
            case LIVETV:
                isLiveTvLibrary = true;
                showViews = true;

                //On now
                mRows.add(new BrowseRowDef(getString(R.string.lbl_on_now), BrowsingUtils.createLiveTVOnNowRequest()));

                //Upcoming
                mRows.add(new BrowseRowDef(getString(R.string.lbl_coming_up), BrowsingUtils.createLiveTVUpcomingRequest()));

                //Fav Channels
                mRows.add(new BrowseRowDef(getString(R.string.lbl_favorite_channels), BrowsingUtils.createLiveTVChannelsRequest(true)));

                //Latest Recordings
                BrowseViewFragmentHelperKt.getLiveTvRecordingsAndTimers(this, (recordings, timers, channelRows) -> {
                    // Grouped rows are added with the views row; without any, keep the single row of all channels
                    channelRowData = channelRows;
                    if (channelRows.isEmpty()) {
                        //Other Channels
                        mRows.add(new BrowseRowDef(getString(R.string.lbl_other_channels), BrowsingUtils.createLiveTVChannelsRequest(false)));
                    }

                    List<BaseItemDto> nearTimers = new ArrayList<>();
                    LocalDateTime next24 = LocalDateTime.now().plusDays(1);
                    //Get scheduled items for next 24 hours
                    for (TimerInfoDto timer : timers.getItems()) {
                        if (timer.getStartDate().isBefore(next24)) {
                            nearTimers.add(BrowseViewFragmentHelperKt.getTimerProgramInfo(timer));
                        }
                    }

                    if (recordings.getTotalRecordCount() > 0) {
                        List<BaseItemDto> dayItems = new ArrayList<>();
                        List<BaseItemDto> weekItems = new ArrayList<>();

                        LocalDateTime past24 = LocalDateTime.now().minusDays(1);
                        LocalDateTime pastWeek = LocalDateTime.now().minusWeeks(1);
                        for (BaseItemDto item : recordings.getItems()) {
                            if (item.getDateCreated() != null) {
                                if (item.getDateCreated().isAfter(past24)) {
                                    dayItems.add(item);
                                } else if (item.getDateCreated().isAfter(pastWeek)) {
                                    weekItems.add(item);
                                }
                            }
                        }

                        //First put all recordings in and retrieve
                        //All Recordings
                        mRows.add(new BrowseRowDef(getString(R.string.lbl_recent_recordings), BrowsingUtils.createLiveTVRecordingsRequest(), 50));
                        rowLoader.loadRows(mRows);

                        //Now insert our smart rows
                        if (!weekItems.isEmpty()) {
                            ItemRowAdapter weekAdapter = new ItemRowAdapter(requireContext(), weekItems, mCardPresenter, mRowsAdapter, true);
                            weekAdapter.Retrieve();
                            ListRow weekRow = new ListRow(new HeaderItem(getString(R.string.past_week)), weekAdapter);
                            mRowsAdapter.add(0, weekRow);
                        }
                        if (!nearTimers.isEmpty()) {
                            ItemRowAdapter scheduledAdapter = new ItemRowAdapter(requireContext(), nearTimers, mCardPresenter, mRowsAdapter, true);
                            scheduledAdapter.Retrieve();
                            ListRow scheduleRow = new ListRow(new HeaderItem(getString(R.string.scheduled_in_next_24_hours)), scheduledAdapter);
                            mRowsAdapter.add(0, scheduleRow);
                        }
                        if (!dayItems.isEmpty()) {
                            ItemRowAdapter dayAdapter = new ItemRowAdapter(requireContext(), dayItems, mCardPresenter, mRowsAdapter, true);
                            dayAdapter.Retrieve();
                            ListRow dayRow = new ListRow(new HeaderItem(getString(R.string.past_24_hours)), dayAdapter);
                            mRowsAdapter.add(0, dayRow);
                        }

                    } else {
                        // no recordings
                        rowLoader.loadRows(mRows);
                        if (!nearTimers.isEmpty()) {
                            ItemRowAdapter scheduledAdapter = new ItemRowAdapter(requireContext(), nearTimers, mCardPresenter, mRowsAdapter, true);
                            scheduledAdapter.Retrieve();
                            ListRow scheduleRow = new ListRow(new HeaderItem(getString(R.string.scheduled_in_next_24_hours)), scheduledAdapter);
                            mRowsAdapter.add(0, scheduleRow);
                        } else {
                            mTitle.setText(R.string.lbl_no_recordings);

                        }
                    }

                    return null;
                }, exception -> {
                    Timber.e(exception, "Failed to get Live TV recordings / timers");
                    return null;
                });

                break;

            default:
                boolean isRecordingsView = getArguments().getBoolean(Extras.IsLiveTvSeriesRecordings, false);
                if (isRecordingsView) {
                    mRows.add(new BrowseRowDef(getString(R.string.lbl_series_recordings), GetSeriesTimersRequest.INSTANCE));
                    rowLoader.loadRows(mRows);
                }
        }
    }

    @Override
    protected void addAdditionalRows(MutableObjectAdapter<Row> rowAdapter) {
        if (isLiveTvLibrary) {
            channelRows.clear();
            for (ChannelRow channelRow : channelRowData) {
                ItemRowAdapter adapter = new ItemRowAdapter(requireContext(), channelRow.getChannels(), mCardPresenter, mRowsAdapter, true);
                adapter.Retrieve();
                ListRow row = new ListRow(new HeaderItem(channelRow.getTag()), adapter);
                mRowsAdapter.add(row);
                channelRows.add(row);
            }

            //Views row
            HeaderItem gridHeader = new HeaderItem(mRowsAdapter.size(), getString(R.string.lbl_views));

            GridButtonPresenter mGridPresenter = new GridButtonPresenter();
            ArrayObjectAdapter gridRowAdapter = new ArrayObjectAdapter(mGridPresenter);
            gridRowAdapter.add(new GridButton(LiveTvOption.LIVE_TV_GUIDE_OPTION_ID, getString(R.string.lbl_live_tv_guide)));
            gridRowAdapter.add(new GridButton(LiveTvOption.LIVE_TV_RECORDINGS_OPTION_ID, getString(R.string.lbl_recorded_tv)));
            if (Utils.canManageRecordings(KoinJavaComponent.<UserRepository>get(UserRepository.class).getCurrentUser().getValue())) {
                gridRowAdapter.add(new GridButton(LiveTvOption.LIVE_TV_SCHEDULE_OPTION_ID, getString(R.string.lbl_schedule)));
                gridRowAdapter.add(new GridButton(LiveTvOption.LIVE_TV_SERIES_OPTION_ID, getString(R.string.lbl_series)));
            }

            mRowsAdapter.add(new ListRow(gridHeader, gridRowAdapter));

        } else {
            super.addAdditionalRows(rowAdapter);
        }
    }

    @Override
    public boolean onKey(View v, int keyCode, KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_UP
                && (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_Y)
                && mCurrentItem != null && channelRows.contains(mCurrentRow)) {
            showChannelRowMenu();
            return true;
        }

        return super.onKey(v, keyCode, event);
    }

    private void showChannelRowMenu() {
        ItemRowAdapter adapter = (ItemRowAdapter) mCurrentRow.getAdapter();
        int itemIndex = adapter.indexOf(mCurrentItem);
        int rowIndex = channelRows.indexOf(mCurrentRow);

        PopupMenu menu = new PopupMenu(requireContext(), requireActivity().getCurrentFocus(), Gravity.END);
        if (itemIndex > 0) {
            menu.getMenu().add(0, MENU_MOVE_TO_START, 0, R.string.lbl_move_to_start);
            menu.getMenu().add(0, MENU_MOVE_LEFT, 1, R.string.lbl_move_left);
        }
        if (itemIndex < adapter.size() - 1) menu.getMenu().add(0, MENU_MOVE_RIGHT, 2, R.string.lbl_move_right);
        if (rowIndex > 0) {
            menu.getMenu().add(0, MENU_MOVE_ROW_TO_TOP, 3, R.string.lbl_move_row_to_top);
            menu.getMenu().add(0, MENU_MOVE_ROW_UP, 4, R.string.lbl_move_row_up);
        }
        if (rowIndex < channelRows.size() - 1) menu.getMenu().add(0, MENU_MOVE_ROW_DOWN, 5, R.string.lbl_move_row_down);
        menu.getMenu().add(0, MENU_MORE_OPTIONS, 6, R.string.lbl_more_options);

        menu.setOnMenuItemClickListener(menuItem -> {
            int id = menuItem.getItemId();
            if (id == MENU_MOVE_TO_START) moveChannel(0);
            else if (id == MENU_MOVE_LEFT) moveChannel(itemIndex - 1);
            else if (id == MENU_MOVE_RIGHT) moveChannel(itemIndex + 1);
            else if (id == MENU_MOVE_ROW_TO_TOP) moveRow(0);
            else if (id == MENU_MOVE_ROW_UP) moveRow(rowIndex - 1);
            else if (id == MENU_MOVE_ROW_DOWN) moveRow(rowIndex + 1);
            // The standard item menu, e.g. to add the channel to favorites
            else if (id == MENU_MORE_OPTIONS) KoinJavaComponent.<KeyProcessor>get(KeyProcessor.class).handleKey(KeyEvent.KEYCODE_MENU, mCurrentItem, requireActivity());
            return true;
        });
        menu.show();
    }

    private void moveChannel(int toIndex) {
        ListRow row = mCurrentRow;
        BaseRowItem item = mCurrentItem;
        ItemRowAdapter adapter = (ItemRowAdapter) row.getAdapter();
        adapter.remove(item);
        adapter.add(toIndex, item);
        mRowsFragment.setSelectedPosition(mRowsAdapter.indexOf(row), false, new ListRowPresenter.SelectItemViewHolderTask(toIndex));

        List<UUID> channelIds = new ArrayList<>();
        for (Object channel : adapter) channelIds.add(((BaseRowItem) channel).getItemId());
        BrowseViewFragmentHelperKt.saveChannelOrder(this, row.getHeaderItem().getName(), channelIds);
    }

    private void moveRow(int toIndex) {
        ListRow row = mCurrentRow;
        int itemIndex = ((ItemRowAdapter) row.getAdapter()).indexOf(mCurrentItem);
        // Channel rows are contiguous, so the block keeps its start position
        int firstPosition = mRowsAdapter.indexOf(channelRows.get(0));

        channelRows.remove(row);
        channelRows.add(toIndex, row);
        mRowsAdapter.remove(row);
        mRowsAdapter.add(firstPosition + toIndex, row);
        mRowsFragment.setSelectedPosition(firstPosition + toIndex, false, new ListRowPresenter.SelectItemViewHolderTask(itemIndex));

        List<String> tags = new ArrayList<>();
        for (ListRow channelRow : channelRows) tags.add(channelRow.getHeaderItem().getName());
        BrowseViewFragmentHelperKt.saveChannelRowOrder(this, tags);
    }
}
