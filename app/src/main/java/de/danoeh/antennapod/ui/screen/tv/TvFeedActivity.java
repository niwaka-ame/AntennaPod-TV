package de.danoeh.antennapod.ui.screen.tv;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.databinding.TvEpisodeBinding;
import de.danoeh.antennapod.databinding.TvFeedBinding;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.model.feed.FeedMedia;
import de.danoeh.antennapod.net.download.serviceinterface.FeedUpdateManager;
import de.danoeh.antennapod.net.sync.serviceinterface.SynchronizationQueue;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import de.danoeh.antennapod.ui.common.Converter;
import de.danoeh.antennapod.ui.common.DateFormatter;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;

import java.util.ArrayList;
import java.util.List;

public class TvFeedActivity extends TvBrowseActivity {
    public static final String EXTRA_TV_PREVIEW = "tv_preview";
    private static final String FEED_ID = "feed_id";
    private static final String FAVORITES = "favorites";
    private static final int PAGE_SIZE = 100;
    private int limit = PAGE_SIZE;
    private TvFeedBinding binding;
    private boolean favorites;
    private Feed feed;
    private List<FeedItem> episodes;
    private final EpisodeAdapter adapter = new EpisodeAdapter();
    private Disposable subscription;

    public static void open(Context context, long id) {
        context.startActivity(new Intent(context, TvFeedActivity.class).putExtra(FEED_ID, id));
    }

    static void openFavorites(Context context) {
        context.startActivity(new Intent(context, TvFeedActivity.class).putExtra(FAVORITES, true));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = TvFeedBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setupHeader(binding.nowPlaying, binding.refresh);
        favorites = getIntent().getBooleanExtra(FAVORITES, false);
        if (favorites) {
            binding.heading.setText(R.string.favorite_episodes_label);
            binding.empty.setText(R.string.tv_favorites_empty);
        }
        binding.episodes.setAdapter(adapter);
        binding.episodes.setOnItemClickListener((parent, row, position, id) ->
                TvPlayerActivity.open(this, adapter.getItem(position).getMedia().getId()));
        binding.episodes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                showSelection(position);
                if (adapter.getCount() == limit && position >= limit - 8) {
                    limit += PAGE_SIZE;
                    reload();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        binding.subscribe.setOnKeyListener((v, code, key) -> {
            if (code == KeyEvent.KEYCODE_DPAD_RIGHT && key.getAction() == KeyEvent.ACTION_DOWN
                    && !adapter.isEmpty()) {
                focusEpisodes();
                return true;
            }
            return false;
        });
        binding.subscribe.setOnClickListener(v -> {
            if (feed.getState() == Feed.STATE_SUBSCRIBED) {
                confirmUnsubscribe();
            } else {
                changeSubscription(true);
            }
        });
        binding.refresh.setOnClickListener(v -> {
            if (feed == null) {
                reload();
            } else {
                FeedUpdateManager.getInstance().runOnceOrAsk(this, feed);
            }
        });
    }

    @Override
    protected void reload() {
        long id = getIntent().getLongExtra(FEED_ID, -1);
        int count = limit;
        if (favorites) {
            request.set(Single.fromCallable(() -> TvFavorites.load(count))
                    .subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                    .subscribe(items -> showEpisodes(null, items), this::onLoadError));
            return;
        }
        request.set(Single.fromCallable(() -> {
            Feed result = DBReader.getFeed(id, false, 0, 0);
            if (result != null) {
                DBReader.getFeedItemList(result, new FeedItemFilter(FeedItemFilter.HAS_MEDIA),
                        result.getSortOrder(), 0, count);
            }
            return result;
        }).subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                .subscribe(result -> showEpisodes(result, result.getItems()), this::onLoadError));
    }

    private void onLoadError(Throwable error) {
        binding.loading.setVisibility(View.GONE);
        Toast.makeText(this, R.string.error_label, Toast.LENGTH_LONG).show();
        binding.refresh.requestFocus();
    }

    private void showEpisodes(Feed result, List<FeedItem> items) {
        boolean initial = episodes == null;
        boolean wasOnSubscribe = binding.subscribe.hasFocus() && feed != null
                && feed.getState() != Feed.STATE_SUBSCRIBED;
        feed = result;
        episodes = items;
        binding.loading.setVisibility(View.GONE);
        if (feed != null) {
            showPodcast(feed);
        } else if (episodes.isEmpty()) {
            Glide.with(this).clear(binding.cover);
            binding.cover.setImageResource(R.mipmap.ic_launcher);
            binding.title.setText(R.string.no_fav_episodes_head_label);
            binding.author.setText(null);
        }
        boolean preview = feed != null && feed.getState() != Feed.STATE_SUBSCRIBED;
        binding.subscribe.setVisibility(feed != null ? View.VISIBLE : View.GONE);
        binding.subscribe.setText(preview ? R.string.subscribe_label : R.string.remove_feed_label);
        adapter.notifyDataSetChanged();
        binding.empty.setVisibility(adapter.isEmpty() ? View.VISIBLE : View.GONE);
        binding.episodes.setVisibility(adapter.isEmpty() ? View.GONE : View.VISIBLE);
        if (initial && (preview || (feed != null && adapter.isEmpty()))) {
            binding.subscribe.requestFocus();
        } else if (initial || (wasOnSubscribe && !preview) || (favorites && adapter.isEmpty())) {
            focusEpisodes();
        }
        if (!adapter.isEmpty()) {
            showSelection(Math.min(adapter.getCount() - 1, Math.max(0, binding.episodes.getSelectedItemPosition())));
        }
    }

    private void showPodcast(Feed podcast) {
        binding.title.setText(podcast.getTitle());
        binding.author.setText(podcast.getAuthor());
        Glide.with(this).load(podcast.getImageUrl()).placeholder(R.mipmap.ic_launcher).into(binding.cover);
    }

    private void showSelection(int position) {
        if (position < 0 || position >= adapter.getCount()) {
            return;
        }
        FeedItem item = adapter.getItem(position);
        if (favorites) {
            showPodcast(item.getFeed());
        }
    }

    private void focusEpisodes() {
        if (adapter.isEmpty()) {
            binding.refresh.requestFocus();
        } else {
            int position = Math.max(0, binding.episodes.getSelectedItemPosition());
            binding.episodes.requestFocus();
            binding.episodes.setSelection(position);
        }
    }

    private void confirmUnsubscribe() {
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.remove_feed_label)
                .setMessage(getString(R.string.tv_unsubscribe_confirm, feed.getTitle()))
                .setNegativeButton(R.string.cancel_label, null)
                .setPositiveButton(R.string.remove_feed_label, (d, which) -> changeSubscription(false))
                .show();
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void changeSubscription(boolean subscribe) {
        if (subscription != null && !subscription.isDisposed()) {
            return;
        }
        long id = feed.getId();
        subscription = Single.fromCallable(() -> DBReader.getFeed(id, false, 0, 0))
                .map(target -> {
                    if (subscribe) {
                        DBWriter.setFeedState(this, target, Feed.STATE_SUBSCRIBED).get();
                    } else {
                        DBWriter.setFeedState(this, target, Feed.STATE_NOT_SUBSCRIBED).get();
                        target.getPreferences().setKeepUpdated(false);
                        DBWriter.setFeedPreferences(target.getPreferences()).get();
                        if (!target.isLocalFeed()) {
                            SynchronizationQueue.getInstance().enqueueFeedRemoved(target.getDownloadUrl());
                        }
                    }
                    return target.getTitle();
                }).subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread()).subscribe(title -> {
                    if (subscribe) {
                        Toast.makeText(this, getString(R.string.tv_subscribed, title), Toast.LENGTH_SHORT).show();
                        reload();
                    } else {
                        finish();
                    }
                }, error -> Toast.makeText(this, R.string.error_label, Toast.LENGTH_LONG).show());
    }

    @Override
    protected void onDestroy() {
        if (subscription != null) {
            subscription.dispose();
        }
        super.onDestroy();
    }

    private class EpisodeAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return episodes == null ? 0 : episodes.size();
        }

        @Override
        public FeedItem getItem(int position) {
            return episodes.get(position);
        }

        @Override
        public long getItemId(int position) {
            return getItem(position).getId();
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }

        @Override
        public View getView(int position, View row, ViewGroup parent) {
            TvEpisodeBinding episode = row == null ? TvEpisodeBinding.inflate(getLayoutInflater(), parent, false)
                    : TvEpisodeBinding.bind(row);
            FeedItem item = getItem(position);
            FeedMedia media = item.getMedia();
            episode.title.setText(item.getTitle());
            episode.star.setVisibility(item.isTagged(FeedItem.TAG_FAVORITE) ? View.VISIBLE : View.GONE);
            List<String> details = new ArrayList<>();
            if (favorites) {
                details.add(item.getFeed().getTitle());
            }
            if (item.getPubDate() != null) {
                details.add(DateFormatter.formatAbbrev(TvFeedActivity.this, item.getPubDate()));
            }
            if (media.getDuration() > 0) {
                details.add(Converter.getDurationStringLong(media.getDuration()));
            }
            if (item.isInProgress()) {
                details.add(getString(R.string.hide_paused_episodes_label));
            } else if (item.isPlayed()) {
                details.add(getString(R.string.hide_played_episodes_label));
            }
            episode.details.setText(TextUtils.join("  ·  ", details));
            return episode.getRoot();
        }
    }
}
