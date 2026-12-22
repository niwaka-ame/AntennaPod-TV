package de.danoeh.antennapod.ui.screen.tv;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;
import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.common.util.concurrent.ListenableFuture;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.databinding.TvPlayerActionsBinding;
import de.danoeh.antennapod.databinding.TvPlayerBinding;
import de.danoeh.antennapod.event.StreamingConfirmationEvent;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedMedia;
import de.danoeh.antennapod.playback.base.MediaItemAdapter;
import de.danoeh.antennapod.playback.service.Media3PlaybackService;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.preferences.PlaybackPreferences;
import de.danoeh.antennapod.storage.preferences.UserPreferences;
import de.danoeh.antennapod.ui.common.Converter;
import de.danoeh.antennapod.ui.episodes.PlaybackSpeedUtils;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.disposables.SerialDisposable;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.text.DecimalFormat;
import java.util.concurrent.ExecutionException;

public class TvPlayerActivity extends AppCompatActivity implements Player.Listener {
    private static final String MEDIA_ID = "media_id";
    private static final float[] SPEEDS = {1f, 1.25f, 1.5f, 1.75f, 2f};
    private int videoTimeout;
    private final DecimalFormat speedFormat = new DecimalFormat("0.##");
    private final SerialDisposable favoriteRequest = new SerialDisposable();
    private FeedItem episode;
    private long previewId = PlaybackPreferences.NO_MEDIA_PLAYING;
    private TvPlayerBinding binding;
    private ListenableFuture<MediaController> connection;
    private MediaController controller;
    private final Runnable tick = this::updateProgress;

    public static void open(Context context, long mediaId) {
        context.startActivity(new Intent(context, TvPlayerActivity.class).putExtra(MEDIA_ID, mediaId));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = TvPlayerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.playPause.requestFocus();
        binding.playPause.setNextFocusDownId(R.id.speed);
        binding.audioActions.speed.setNextFocusUpId(R.id.playPause);
        setupActions(binding.audioActions);
        setupActions(binding.videoActions);
        videoTimeout = binding.video.getControllerShowTimeoutMs();
        binding.video.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener) visibility ->
                binding.videoActions.getRoot().setVisibility(binding.video.isShown() ? visibility : View.GONE));
        binding.rewind.setText(getString(R.string.tv_seek_seconds, UserPreferences.getRewindSecs()));
        binding.forward.setText(getString(R.string.tv_seek_seconds, UserPreferences.getFastForwardSecs()));
        binding.rewind.setOnClickListener(v -> {
            if (controller != null) {
                controller.seekBack();
            }
        });
        binding.forward.setOnClickListener(v -> {
            if (controller != null) {
                controller.seekForward();
            }
        });
        binding.playPause.setOnClickListener(v -> {
            if (controller == null) {
                return;
            }
            if (showsPause()) {
                controller.pause();
            } else {
                startPlayback();
            }
        });
    }

    private void setupActions(TvPlayerActionsBinding actions) {
        actions.info.setOnClickListener(v -> {
            if (episode != null) {
                TvEpisodeInfoDialog.forEpisode(episode.getMedia().getId()).show(getSupportFragmentManager(), "info");
            }
        });
        actions.speed.setOnClickListener(v -> chooseSpeed());
        actions.favorite.setOnClickListener(v -> toggleFavorite());
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (binding.video.isShown() && event.getAction() == KeyEvent.ACTION_DOWN) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP && binding.video.hasFocus()) {
                binding.video.setControllerShowTimeoutMs(0);
                binding.video.showController();
                binding.videoActions.getRoot().setVisibility(View.VISIBLE);
                binding.videoActions.speed.requestFocus();
                return true;
            }
            if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN && binding.videoActions.getRoot().hasFocus()) {
                binding.video.setControllerShowTimeoutMs(videoTimeout);
                binding.video.requestFocus();
                binding.video.showController();
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private String speedLabel(float speed) {
        return getString(R.string.tv_rate, speedFormat.format(speed));
    }

    private boolean isPreview() {
        return previewId != PlaybackPreferences.NO_MEDIA_PLAYING;
    }

    private float getSpeed() {
        if (isPreview()) {
            return episode == null ? UserPreferences.getPlaybackSpeed()
                    : PlaybackSpeedUtils.getCurrentPlaybackSpeed(episode.getMedia());
        }
        return controller.getPlaybackParameters().speed;
    }

    private void chooseSpeed() {
        if (controller == null || !controller.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH)) {
            return;
        }
        float current = getSpeed();
        int selected = -1;
        String[] labels = new String[SPEEDS.length];
        for (int i = 0; i < SPEEDS.length; i++) {
            labels[i] = speedLabel(SPEEDS[i]);
            if (SPEEDS[i] == current) {
                selected = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.playback_speed)
                .setSingleChoiceItems(labels, selected, (dialog, index) -> {
                    if (controller != null && controller.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH)) {
                        UserPreferences.setPlaybackSpeed(SPEEDS[index]);
                        if (!isPreview()) {
                            controller.setPlaybackSpeed(SPEEDS[index]);
                        } else {
                            if (previewId == PlaybackPreferences.getCurrentlyPlayingFeedMediaId()) {
                                PlaybackPreferences.setCurrentlyPlayingTemporaryPlaybackSpeed(SPEEDS[index]);
                            }
                            updateControls();
                        }
                    }
                    dialog.dismiss();
                }).show();
    }

    private void loadEpisode() {
        favoriteRequest.set(null);
        episode = null;
        updateFavorite();
        MediaItem current = controller.getCurrentMediaItem();
        if (!isPreview() && (current == null || MediaItemAdapter.MEDIA_ID_CONFIRM_STREAMING.equals(current.mediaId))) {
            return;
        }
        String id = isPreview() ? Long.toString(previewId) : current.mediaId;
        favoriteRequest.set(Maybe.fromCallable(() -> DBReader.getFeedMedia(Long.parseLong(id)))
                .subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                .map(FeedMedia::getItem).subscribe(item -> {
                    episode = item;
                    updateFavorite();
                    if (isPreview()) {
                        binding.title.setText(item.getMedia().getEpisodeTitle());
                        binding.podcast.setText(item.getMedia().getFeedTitle());
                        Glide.with(this).load(item.getImageLocation()).placeholder(R.mipmap.ic_launcher)
                                .into(binding.cover);
                        updateControls();
                    }
                }, error -> episodeUnavailable(), this::episodeUnavailable));
    }

    private void episodeUnavailable() {
        Toast.makeText(this, R.string.error_label, Toast.LENGTH_SHORT).show();
        if (isPreview()) {
            finish();
        }
    }

    private void toggleFavorite() {
        if (episode == null) {
            return;
        }
        favoriteRequest.set(TvFavorites.toggle(episode).subscribe(this::updateFavorite, error -> {
            Toast.makeText(this, R.string.tv_favorite_error, Toast.LENGTH_SHORT).show();
            loadEpisode();
        }));
    }

    private void updateFavorite() {
        boolean saved = episode != null && episode.isTagged(FeedItem.TAG_FAVORITE);
        showFavorite(binding.audioActions, saved);
        showFavorite(binding.videoActions, saved);
    }

    private void showFavorite(TvPlayerActionsBinding actions, boolean saved) {
        actions.info.setEnabled(episode != null);
        actions.favorite.setEnabled(episode != null);
        actions.favorite.setAlpha(episode == null ? 0.55f : 1f);
        actions.favorite.setText(saved ? R.string.tv_saved : R.string.tv_save);
        actions.favorite.setContentDescription(getString(saved
                ? R.string.remove_from_favorite_label : R.string.add_to_favorite_label));
        actions.favorite.setCompoundDrawablesRelativeWithIntrinsicBounds(
                saved ? R.drawable.ic_star : R.drawable.ic_star_border, 0, 0, 0);
    }

    @Override
    protected void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
        SessionToken token = new SessionToken(this, new ComponentName(this, Media3PlaybackService.class));
        ListenableFuture<MediaController> future = new MediaController.Builder(this, token).buildAsync();
        connection = future;
        future.addListener(() -> {
            if (connection != future || future.isCancelled()) {
                return;
            }
            try {
                controller = future.get();
                controller.addListener(this);
                connectPlayer();
            } catch (ExecutionException | InterruptedException e) {
                Toast.makeText(this, R.string.tv_play_error, Toast.LENGTH_LONG).show();
                finish();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void connectPlayer() {
        long id = getIntent().getLongExtra(MEDIA_ID, PlaybackPreferences.getCurrentlyPlayingFeedMediaId());
        MediaItem current = controller.getCurrentMediaItem();
        if (current == null && id == PlaybackPreferences.NO_MEDIA_PLAYING) {
            Toast.makeText(this, R.string.no_media_playing_label, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (current == null || (getIntent().hasExtra(MEDIA_ID) && !Long.toString(id).equals(current.mediaId))) {
            previewId = id;
        } else {
            previewId = PlaybackPreferences.NO_MEDIA_PLAYING;
            getIntent().removeExtra(MEDIA_ID);
            updateMetadata();
        }
        loadEpisode();
        updateControls();
    }

    private boolean showsPause() {
        return !isPreview() && controller.getPlayWhenReady() && controller.getPlaybackState() != Player.STATE_ENDED
                && controller.getPlaybackState() != Player.STATE_IDLE;
    }

    private void startPlayback() {
        if (isPreview()) {
            long id = previewId;
            previewId = PlaybackPreferences.NO_MEDIA_PLAYING;
            getIntent().removeExtra(MEDIA_ID);
            controller.setMediaItem(MediaItemAdapter.fromMediaIdStub(id));
        } else if (controller.getPlaybackState() == Player.STATE_ENDED) {
            controller.seekToDefaultPosition();
        }
        if (controller.getPlaybackState() == Player.STATE_IDLE) {
            controller.prepare();
        }
        controller.play();
    }

    @Override
    public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
        if (controller == null || isPreview()) {
            return;
        }
        if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
            loadEpisode();
        }
        if (events.contains(Player.EVENT_MEDIA_METADATA_CHANGED)
                || events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
            updateMetadata();
        }
        updateControls();
    }

    private void updateMetadata() {
        MediaMetadata metadata = controller.getMediaMetadata();
        binding.title.setText(metadata.title);
        binding.podcast.setText(metadata.artist);
        Glide.with(this).load(metadata.artworkUri != null ? metadata.artworkUri : metadata.artworkData)
                .placeholder(R.mipmap.ic_launcher).into(binding.cover);
    }

    private void updateControls() {
        boolean video = !isPreview() && controller.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_VIDEO);
        if (video != (binding.video.getVisibility() == View.VISIBLE)) {
            binding.videoActions.getRoot().setVisibility(View.GONE);
            binding.video.setControllerShowTimeoutMs(videoTimeout);
            binding.audio.setVisibility(video ? View.GONE : View.VISIBLE);
            binding.video.setVisibility(video ? View.VISIBLE : View.GONE);
            (video ? binding.video : binding.playPause).requestFocus();
        }
        if (video && binding.video.getPlayer() != controller) {
            binding.video.setPlayer(controller);
        } else if (!video && binding.video.getPlayer() != null) {
            binding.video.setPlayer(null);
        }
        binding.rewind.setEnabled(!isPreview());
        binding.forward.setEnabled(!isPreview());
        binding.rewind.setAlpha(isPreview() ? 0.45f : 1f);
        binding.forward.setAlpha(isPreview() ? 0.45f : 1f);
        String speed = getString(R.string.tv_speed, speedLabel(getSpeed()));
        binding.audioActions.speed.setText(speed);
        binding.videoActions.speed.setText(speed);
        boolean canChangeSpeed = controller.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH);
        binding.audioActions.speed.setEnabled(canChangeSpeed);
        binding.videoActions.speed.setEnabled(canChangeSpeed);
        binding.playPause.setImageResource(showsPause() ? R.drawable.ic_pause : R.drawable.ic_play_48dp);
        binding.playPause.setContentDescription(getString(showsPause() ? R.string.pause_label : R.string.play_label));
        updateProgress();
    }

    private void updateProgress() {
        binding.progress.removeCallbacks(tick);
        if (controller == null || binding.video.getVisibility() == View.VISIBLE || (isPreview() && episode == null)) {
            return;
        }
        long position = Math.max(0, isPreview() ? episode.getMedia().getPosition() : controller.getCurrentPosition());
        long duration = isPreview() ? episode.getMedia().getDuration() : controller.getDuration();
        binding.elapsed.setText(Converter.getDurationStringLong((int) position));
        binding.duration.setText(duration > 0 ? Converter.getDurationStringLong((int) duration) : "");
        binding.progress.setIndeterminate(!isPreview() && controller.getPlaybackState() == Player.STATE_BUFFERING);
        binding.progress.setProgress(duration > 0 ? (int) (position * 1000 / duration) : 0);
        if (!isPreview() && controller.isPlaying()) {
            binding.progress.postDelayed(tick, 500);
        }
    }

    @Override
    public void onPlayerError(@NonNull PlaybackException error) {
        if (!isPreview()) {
            Toast.makeText(this, R.string.tv_play_error, Toast.LENGTH_LONG).show();
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onStreamingConfirmation(StreamingConfirmationEvent event) {
        if (isPreview()) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.stream_label)
                .setMessage(R.string.confirm_mobile_streaming_notification_message)
                .setPositiveButton(R.string.confirm_mobile_streaming_button_once, (dialog, which) -> {
                    if (controller != null) {
                        controller.play();
                    }
                })
                .setNegativeButton(R.string.cancel_label, null)
                .show();
    }

    @Override
    protected void onStop() {
        favoriteRequest.set(null);
        binding.progress.removeCallbacks(tick);
        binding.video.setPlayer(null);
        if (controller != null) {
            controller.removeListener(this);
            controller = null;
        }
        MediaController.releaseFuture(connection);
        connection = null;
        EventBus.getDefault().unregister(this);
        super.onStop();
    }
}
