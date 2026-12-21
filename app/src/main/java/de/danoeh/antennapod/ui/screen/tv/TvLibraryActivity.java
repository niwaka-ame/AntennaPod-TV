package de.danoeh.antennapod.ui.screen.tv;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import androidx.annotation.NonNull;
import com.bumptech.glide.Glide;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.databinding.TvLibraryBinding;
import de.danoeh.antennapod.databinding.TvPodcastBinding;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.net.common.UrlChecker;
import de.danoeh.antennapod.net.discovery.CombinedSearcher;
import de.danoeh.antennapod.net.discovery.PodcastSearchResult;
import de.danoeh.antennapod.net.download.serviceinterface.FeedUpdateManager;
import de.danoeh.antennapod.net.sync.serviceinterface.SynchronizationQueue;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.databasemaintenanceservice.DatabaseMaintenanceWorker;
import de.danoeh.antennapod.storage.importexport.AutomaticDatabaseExportWorker;
import de.danoeh.antennapod.ui.appstartintent.OnlineFeedviewActivityStarter;
import de.danoeh.antennapod.ui.common.Keyboard;
import de.danoeh.antennapod.ui.screen.preferences.PreferenceActivity;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TvLibraryActivity extends TvBrowseActivity {
    private static final String SEARCH = "search";
    private TvLibraryBinding binding;
    private final List<Podcast> podcasts = new ArrayList<>();
    private final PodcastAdapter adapter = new PodcastAdapter();
    private boolean searching;
    private boolean firstLoad = true;

    private record Podcast(long id, String title, String image, String url) { }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = TvLibraryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        searching = getIntent().getBooleanExtra(SEARCH, false);
        binding.grid.setAdapter(adapter);
        binding.grid.setOnItemClickListener((parent, view, position, id) -> {
            Podcast podcast = podcasts.get(position);
            if (searching) {
                preview(podcast.url(), false);
            } else {
                TvFeedActivity.open(this, podcast.id());
            }
        });
        if (searching) {
            setupSearch();
            if (state != null && state.containsKey(SEARCH)) {
                search(state.getString(SEARCH));
            }
            return;
        }

        setupHeader(binding.nowPlaying, binding.refresh);
        binding.favorites.setOnClickListener(v -> TvFeedActivity.openFavorites(this));
        binding.addPodcast.setOnClickListener(v ->
                startActivity(new Intent(this, TvLibraryActivity.class).putExtra(SEARCH, true)));
        binding.refresh.setOnClickListener(v -> FeedUpdateManager.getInstance().runOnceOrAsk(this));
        binding.settings.setOnClickListener(v -> startActivity(new Intent(this, PreferenceActivity.class)));
        binding.addPodcast.requestFocus();
        FeedUpdateManager.getInstance().restartUpdateAlarm(this, false);
        SynchronizationQueue.getInstance().syncIfNotSyncedRecently();
        AutomaticDatabaseExportWorker.enqueueIfNeeded(this, false);
        DatabaseMaintenanceWorker.enqueueIfNeeded(this);
    }

    private void setupSearch() {
        binding.libraryHeader.setVisibility(View.GONE);
        binding.searchHeader.setVisibility(View.VISIBLE);
        binding.loading.setVisibility(View.GONE);
        binding.help.setVisibility(View.GONE);
        binding.query.requestFocus();
        binding.query.setOnKeyListener((view, keyCode, key) -> {
            if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN && key.getAction() == KeyEvent.ACTION_DOWN) {
                return binding.search.requestFocus();
            }
            return false;
        });
        binding.query.setOnEditorActionListener((view, action, key) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH || (key != null && key.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && key.getAction() == KeyEvent.ACTION_DOWN)) {
                binding.search.performClick();
                return true;
            }
            return false;
        });
        binding.search.setOnClickListener(v -> {
            String query = binding.query.getText().toString().trim();
            if (query.isEmpty()) {
                binding.query.requestFocus();
                Keyboard.show(this, binding.query);
                return;
            }
            Keyboard.hide(this);
            binding.search.requestFocus();
            if (UrlChecker.isValidUrl(query)) {
                preview(query, true);
            } else {
                search(query);
            }
        });
    }

    private void preview(String url, boolean manual) {
        OnlineFeedviewActivityStarter starter = new OnlineFeedviewActivityStarter(this, url);
        if (manual) {
            starter.withManualUrl();
        }
        startActivity(starter.getIntent().putExtra(TvFeedActivity.EXTRA_TV_PREVIEW, true));
    }

    private void search(String query) {
        binding.loading.setVisibility(View.VISIBLE);
        binding.empty.setVisibility(View.GONE);
        binding.grid.setVisibility(View.GONE);
        request.set(new CombinedSearcher().search(query).observeOn(AndroidSchedulers.mainThread())
                .subscribe(results -> {
                    List<Podcast> shows = new ArrayList<>();
                    for (PodcastSearchResult result : results) {
                        if (!TextUtils.isEmpty(result.feedUrl)) {
                            shows.add(new Podcast(0, result.title, result.imageUrl, result.feedUrl));
                        }
                    }
                    show(shows, R.string.search_status_no_results);
                }, error -> show(new ArrayList<>(), R.string.tv_search_error)));
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (searching && !podcasts.isEmpty()) {
            String query = binding.query.getText().toString().trim();
            if (!query.isEmpty() && !UrlChecker.isValidUrl(query)) {
                outState.putString(SEARCH, query);
            }
        }
    }

    @Override
    protected void reload() {
        if (searching) {
            return;
        }
        request.set(Single.fromCallable(() -> {
            List<Podcast> shows = new ArrayList<>();
            for (Feed feed : DBReader.getFeedList()) {
                if (feed.getState() == Feed.STATE_SUBSCRIBED) {
                    shows.add(new Podcast(feed.getId(), feed.getTitle(), feed.getImageUrl(), null));
                }
            }
            Collections.sort(shows, (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(
                    String.valueOf(a.title()), String.valueOf(b.title())));
            return shows;
        }).subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                .subscribe(shows -> show(shows, R.string.no_subscriptions_head_label),
                        error -> show(new ArrayList<>(), R.string.error_label)));
    }

    private void show(List<Podcast> shows, int message) {
        podcasts.clear();
        podcasts.addAll(shows);
        adapter.notifyDataSetChanged();
        binding.loading.setVisibility(View.GONE);
        binding.message.setText(message);
        binding.empty.setVisibility(shows.isEmpty() ? View.VISIBLE : View.GONE);
        binding.grid.setVisibility(shows.isEmpty() ? View.GONE : View.VISIBLE);
        if (!shows.isEmpty() && (firstLoad || searching)) {
            binding.grid.requestFocus();
            binding.grid.setSelection(0);
        } else if (shows.isEmpty()) {
            (searching ? binding.query : binding.addPodcast).requestFocus();
        }
        firstLoad = false;
    }

    private class PodcastAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return podcasts.size();
        }

        @Override
        public Podcast getItem(int position) {
            return podcasts.get(position);
        }

        @Override
        public long getItemId(int position) {
            return searching ? position : getItem(position).id();
        }

        @Override
        public boolean hasStableIds() {
            return !searching;
        }

        @Override
        public View getView(int position, View row, ViewGroup parent) {
            TvPodcastBinding card = row == null ? TvPodcastBinding.inflate(getLayoutInflater(), parent, false)
                    : TvPodcastBinding.bind(row);
            Podcast podcast = getItem(position);
            card.title.setText(podcast.title());
            Glide.with(card.cover).load(podcast.image()).placeholder(R.mipmap.ic_launcher).into(card.cover);
            return card.getRoot();
        }
    }
}
