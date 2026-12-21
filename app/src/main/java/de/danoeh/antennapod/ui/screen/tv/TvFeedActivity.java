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
import com.bumptech.glide.Glide;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.databinding.TvEpisodeBinding;
import de.danoeh.antennapod.databinding.TvFeedBinding;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.model.feed.FeedMedia;
import de.danoeh.antennapod.net.download.serviceinterface.FeedUpdateManager;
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
    private static final int PAGE_SIZE = 100;
    private int limit = PAGE_SIZE;
    private TvFeedBinding binding;
    private Feed feed;
    private final EpisodeAdapter adapter = new EpisodeAdapter();
    private Disposable subscription;

    public static void open(Context context, long id) {
        context.startActivity(new Intent(context, TvFeedActivity.class).putExtra(FEED_ID, id));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = TvFeedBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setupHeader(binding.nowPlaying, binding.refresh);
        binding.episodes.setAdapter(adapter);
        binding.episodes.setOnItemClickListener((parent, row, position, id) ->
                TvPlayerActivity.play(this, adapter.getItem(position).getMedia().getId()));
        binding.episodes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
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
        binding.subscribe.setOnClickListener(v -> subscribe());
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
        request.set(Single.fromCallable(() -> {
            Feed result = DBReader.getFeed(id, false, 0, 0);
            if (result != null) {
                DBReader.getFeedItemList(result, new FeedItemFilter(FeedItemFilter.HAS_MEDIA),
                        result.getSortOrder(), 0, count);
            }
            return result;
        }).subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                .subscribe(this::showFeed, error -> {
                    binding.loading.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.error_label, Toast.LENGTH_LONG).show();
                    binding.refresh.requestFocus();
                }));
    }

    private void showFeed(Feed result) {
        boolean initial = feed == null;
        boolean wasOnSubscribe = binding.subscribe.hasFocus();
        feed = result;
        binding.loading.setVisibility(View.GONE);
        binding.title.setText(feed.getTitle());
        binding.author.setText(feed.getAuthor());
        Glide.with(this).load(feed.getImageUrl()).placeholder(R.mipmap.ic_launcher).into(binding.cover);
        boolean preview = feed.getState() != Feed.STATE_SUBSCRIBED;
        binding.subscribe.setVisibility(preview ? View.VISIBLE : View.GONE);
        adapter.notifyDataSetChanged();
        binding.empty.setVisibility(adapter.isEmpty() ? View.VISIBLE : View.GONE);
        binding.episodes.setVisibility(adapter.isEmpty() ? View.GONE : View.VISIBLE);
        if (initial && preview) {
            binding.subscribe.requestFocus();
        } else if (initial || (wasOnSubscribe && !preview)) {
            focusEpisodes();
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

    private void subscribe() {
        if (subscription != null && !subscription.isDisposed()) {
            return;
        }
        long id = feed.getId();
        subscription = Single.fromCallable(() -> DBReader.getFeed(id, false, 0, 0))
                .map(target -> {
                    DBWriter.setFeedState(this, target, Feed.STATE_SUBSCRIBED).get();
                    return target.getTitle();
                }).subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread()).subscribe(title -> {
                    Toast.makeText(this, getString(R.string.tv_subscribed, title), Toast.LENGTH_SHORT).show();
                    reload();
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
            return feed == null ? 0 : feed.getItems().size();
        }

        @Override
        public FeedItem getItem(int position) {
            return feed.getItems().get(position);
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
            List<String> details = new ArrayList<>();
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
