package de.danoeh.antennapod.ui.screen.tv;

import android.content.Intent;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.event.FeedListUpdateEvent;
import de.danoeh.antennapod.event.MessageEvent;
import de.danoeh.antennapod.net.download.service.feed.FeedUpdateManagerImpl;
import de.danoeh.antennapod.storage.preferences.PlaybackPreferences;
import io.reactivex.rxjava3.disposables.SerialDisposable;
import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

public abstract class TvBrowseActivity extends AppCompatActivity {
    protected final SerialDisposable request = new SerialDisposable();

    protected void setupHeader(View nowPlaying, View refresh) {
        nowPlaying.setOnClickListener(v -> startActivity(new Intent(this, TvPlayerActivity.class)));
        WorkManager.getInstance(this).getWorkInfosByTagLiveData(FeedUpdateManagerImpl.WORK_TAG_FEED_UPDATE)
                .observe(this, work -> {
                    boolean running = false;
                    for (WorkInfo info : work) {
                        running |= !info.getState().isFinished();
                    }
                    refresh.setAlpha(running ? 0.6f : 1f);
                });
    }

    @Override
    protected void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
        findViewById(R.id.nowPlaying).setVisibility(
                PlaybackPreferences.getCurrentlyPlayingFeedMediaId() == PlaybackPreferences.NO_MEDIA_PLAYING
                        ? View.GONE : View.VISIBLE);
        reload();
    }

    @Override
    protected void onStop() {
        EventBus.getDefault().unregister(this);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        request.dispose();
        super.onDestroy();
    }

    protected abstract void reload();

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onFeedChanged(FeedListUpdateEvent event) {
        reload();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onMessage(MessageEvent event) {
        Toast.makeText(this, event.message, Toast.LENGTH_LONG).show();
    }
}
