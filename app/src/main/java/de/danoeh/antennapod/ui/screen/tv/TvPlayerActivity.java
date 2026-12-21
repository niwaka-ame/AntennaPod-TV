package de.danoeh.antennapod.ui.screen.tv;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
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
import com.bumptech.glide.Glide;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.common.util.concurrent.ListenableFuture;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.databinding.TvPlayerBinding;
import de.danoeh.antennapod.event.StreamingConfirmationEvent;
import de.danoeh.antennapod.playback.base.MediaItemAdapter;
import de.danoeh.antennapod.playback.service.Media3PlaybackService;
import de.danoeh.antennapod.storage.preferences.PlaybackPreferences;
import de.danoeh.antennapod.storage.preferences.UserPreferences;
import de.danoeh.antennapod.ui.common.Converter;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.concurrent.ExecutionException;

public class TvPlayerActivity extends AppCompatActivity implements Player.Listener {
    private static final String MEDIA_ID = "media_id";
    private TvPlayerBinding binding;
    private ListenableFuture<MediaController> connection;
    private MediaController controller;
    private final Runnable tick = this::updateProgress;

    public static void play(Context context, long mediaId) {
        context.startActivity(new Intent(context, TvPlayerActivity.class).putExtra(MEDIA_ID, mediaId));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = TvPlayerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.playPause.requestFocus();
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
        boolean autoplay = getIntent().hasExtra(MEDIA_ID);
        long id = getIntent().getLongExtra(MEDIA_ID, PlaybackPreferences.getCurrentlyPlayingFeedMediaId());
        getIntent().removeExtra(MEDIA_ID);
        MediaItem current = controller.getCurrentMediaItem();
        if (current == null && id == PlaybackPreferences.NO_MEDIA_PLAYING) {
            Toast.makeText(this, R.string.no_media_playing_label, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (current == null || (autoplay && !Long.toString(id).equals(current.mediaId))) {
            controller.setMediaItem(MediaItemAdapter.fromMediaIdStub(id));
        }
        if (autoplay) {
            startPlayback();
        }
        updateMetadata();
        updateControls();
    }

    private boolean showsPause() {
        return controller.getPlayWhenReady() && controller.getPlaybackState() != Player.STATE_ENDED
                && controller.getPlaybackState() != Player.STATE_IDLE;
    }

    private void startPlayback() {
        if (controller.getPlaybackState() == Player.STATE_ENDED) {
            controller.seekToDefaultPosition();
        }
        if (controller.getPlaybackState() == Player.STATE_IDLE) {
            controller.prepare();
        }
        controller.play();
    }

    @Override
    public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
        if (controller == null) {
            return;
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
        boolean video = controller.getCurrentTracks().isTypeSelected(C.TRACK_TYPE_VIDEO);
        if (video != (binding.video.getVisibility() == View.VISIBLE)) {
            binding.audio.setVisibility(video ? View.GONE : View.VISIBLE);
            binding.video.setVisibility(video ? View.VISIBLE : View.GONE);
            (video ? binding.video : binding.playPause).requestFocus();
        }
        if (video && binding.video.getPlayer() != controller) {
            binding.video.setPlayer(controller);
        } else if (!video && binding.video.getPlayer() != null) {
            binding.video.setPlayer(null);
        }
        binding.playPause.setImageResource(showsPause() ? R.drawable.ic_pause : R.drawable.ic_play_48dp);
        binding.playPause.setContentDescription(getString(showsPause() ? R.string.pause_label : R.string.play_label));
        updateProgress();
    }

    private void updateProgress() {
        binding.progress.removeCallbacks(tick);
        if (controller == null || binding.video.getVisibility() == View.VISIBLE) {
            return;
        }
        long position = Math.max(0, controller.getCurrentPosition());
        long duration = controller.getDuration();
        binding.elapsed.setText(Converter.getDurationStringLong((int) position));
        binding.duration.setText(duration > 0 ? Converter.getDurationStringLong((int) duration) : "");
        binding.progress.setIndeterminate(controller.getPlaybackState() == Player.STATE_BUFFERING);
        binding.progress.setProgress(duration > 0 ? (int) (position * 1000 / duration) : 0);
        if (controller.isPlaying()) {
            binding.progress.postDelayed(tick, 500);
        }
    }

    @Override
    public void onPlayerError(@NonNull PlaybackException error) {
        Toast.makeText(this, R.string.tv_play_error, Toast.LENGTH_LONG).show();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onStreamingConfirmation(StreamingConfirmationEvent event) {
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
