package de.test.antennapod.ui;

import android.content.Intent;
import android.view.KeyEvent;
import androidx.test.espresso.Espresso;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.model.feed.Feed;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.preferences.PlaybackPreferences;
import de.danoeh.antennapod.storage.preferences.UserPreferences;
import de.danoeh.antennapod.ui.screen.tv.TvLibraryActivity;
import de.test.antennapod.EspressoTestUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.pressKey;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.ViewMatchers.hasFocus;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static de.test.antennapod.EspressoTestUtils.waitForViewGlobally;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.Assert.assertEquals;

@RunWith(AndroidJUnit4.class)
public class TvNavigationTest {
    private static final long TIMEOUT_MS = 30_000;

    @Rule
    public ActivityTestRule<TvLibraryActivity> rule = new ActivityTestRule<>(TvLibraryActivity.class, false, false);

    private UITestUtils fixtures;

    @Before
    public void setup() throws IOException {
        EspressoTestUtils.clearPreferences();
        EspressoTestUtils.clearDatabase();
        fixtures = new UITestUtils(InstrumentationRegistry.getInstrumentation().getTargetContext());
        fixtures.setup();
    }

    @After
    public void tearDown() throws Exception {
        fixtures.tearDown();
        EspressoTestUtils.clearDatabase();
    }

    private void press(int id, int key) {
        waitForViewGlobally(allOf(withId(id), hasFocus()), TIMEOUT_MS);
        onView(allOf(withId(id), hasFocus())).perform(pressKey(key));
    }

    private void loadLibrary() throws Exception {
        fixtures.addHostedFeedData();
        fixtures.hostedFeeds.forEach(feed -> feed.getItems().forEach(item -> {
            item.getMedia().setId(0);
            item.setDescriptionIfLonger("<p>Show notes &amp; links</p>");
        }));
        fixtures.addLocalFeedData(true);
    }

    @Test
    public void navigateLibraryAndEpisodes() throws Exception {
        loadLibrary();
        rule.launchActivity(new Intent());
        press(R.id.grid, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(R.id.grid, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_DOWN);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_UP);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_UP);
        press(R.id.refresh, KeyEvent.KEYCODE_DPAD_DOWN);
        waitForViewGlobally(allOf(withId(R.id.episodes), hasFocus()), TIMEOUT_MS);
        Espresso.pressBack();
        waitForViewGlobally(allOf(withId(R.id.grid), hasFocus()), TIMEOUT_MS);
    }

    @Test
    public void saveAndRemoveWithoutPlaying() throws Exception {
        loadLibrary();
        int queueSize = DBReader.getQueueIDList().size();
        rule.launchActivity(new Intent());
        press(R.id.grid, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.playPause, KeyEvent.KEYCODE_DPAD_DOWN);
        press(R.id.speed, KeyEvent.KEYCODE_DPAD_LEFT);
        press(R.id.info, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(withText(containsString("Show notes & links")), TIMEOUT_MS);
        Espresso.pressBack();
        press(R.id.info, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(R.id.speed, KeyEvent.KEYCODE_DPAD_RIGHT);
        waitForViewGlobally(allOf(withText(R.string.tv_save), hasFocus()), TIMEOUT_MS);
        press(R.id.favorite, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(allOf(withText(R.string.tv_saved), hasFocus()), TIMEOUT_MS);
        Espresso.pressBack();
        Espresso.pressBack();
        press(R.id.grid, KeyEvent.KEYCODE_DPAD_UP);
        press(R.id.favorites, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.playPause, KeyEvent.KEYCODE_DPAD_DOWN);
        press(R.id.speed, KeyEvent.KEYCODE_DPAD_RIGHT);
        waitForViewGlobally(allOf(withText(R.string.tv_saved), hasFocus()), TIMEOUT_MS);
        press(R.id.favorite, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(allOf(withText(R.string.tv_save), hasFocus()), TIMEOUT_MS);
        Espresso.pressBack();
        waitForViewGlobally(withText(R.string.tv_favorites_empty), TIMEOUT_MS);
        assertEquals(queueSize, DBReader.getQueueIDList().size());
        assertEquals(PlaybackPreferences.NO_MEDIA_PLAYING, PlaybackPreferences.getCurrentlyPlayingFeedMediaId());
    }

    @Test
    public void changeSpeedAndSaveFromPlayer() throws Exception {
        loadLibrary();
        PlaybackPreferences.writeMediaPlaying(fixtures.hostedFeeds.get(0).getItems().get(0).getMedia());
        rule.launchActivity(new Intent());
        press(R.id.grid, KeyEvent.KEYCODE_DPAD_UP);
        press(R.id.nowPlaying, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.playPause, KeyEvent.KEYCODE_DPAD_DOWN);
        for (float speed : new float[] {1.25f, 1.5f, 1.75f, 2f}) {
            press(R.id.speed, KeyEvent.KEYCODE_DPAD_CENTER);
            waitForViewGlobally(withText(R.string.playback_speed), TIMEOUT_MS);
            onView(isRoot()).perform(pressKey(KeyEvent.KEYCODE_DPAD_DOWN), pressKey(KeyEvent.KEYCODE_DPAD_CENTER));
            waitForViewGlobally(allOf(withId(R.id.speed), hasFocus()), TIMEOUT_MS);
            assertEquals(speed, UserPreferences.getPlaybackSpeed(), 0.001f);
        }
        press(R.id.speed, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(R.id.favorite, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(allOf(withText(R.string.tv_saved), hasFocus()), TIMEOUT_MS);
        Espresso.pressBack();
        press(R.id.nowPlaying, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(R.id.favorites, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(allOf(withId(R.id.star), isDisplayed()), TIMEOUT_MS);
    }

    @Test
    public void unsubscribeKeepsFavorites() throws Exception {
        loadLibrary();
        long feedId = fixtures.hostedFeeds.get(0).getId();
        rule.launchActivity(new Intent());
        press(R.id.grid, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.playPause, KeyEvent.KEYCODE_DPAD_DOWN);
        press(R.id.speed, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(R.id.favorite, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(allOf(withText(R.string.tv_saved), hasFocus()), TIMEOUT_MS);
        Espresso.pressBack();
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_LEFT);
        press(R.id.subscribe, KeyEvent.KEYCODE_DPAD_CENTER);
        press(android.R.id.button2, KeyEvent.KEYCODE_DPAD_CENTER);
        assertEquals(Feed.STATE_SUBSCRIBED, DBReader.getFeed(feedId, false, 0, 0).getState());
        press(R.id.subscribe, KeyEvent.KEYCODE_DPAD_CENTER);
        press(android.R.id.button2, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(android.R.id.button1, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.grid, KeyEvent.KEYCODE_DPAD_UP);
        assertEquals(Feed.STATE_NOT_SUBSCRIBED, DBReader.getFeed(feedId, false, 0, 0).getState());
        press(R.id.favorites, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(allOf(withId(R.id.star), isDisplayed()), TIMEOUT_MS);
        assertEquals(PlaybackPreferences.NO_MEDIA_PLAYING, PlaybackPreferences.getCurrentlyPlayingFeedMediaId());
    }

    @Test
    public void subscribeFromEmptyLibrary() throws Exception {
        fixtures.addHostedFeedData();
        rule.launchActivity(new Intent());
        press(R.id.addPodcast, KeyEvent.KEYCODE_DPAD_CENTER);
        onView(withId(R.id.query)).perform(replaceText(fixtures.hostedFeeds.get(0).getDownloadUrl()));
        Espresso.closeSoftKeyboard();
        press(R.id.query, KeyEvent.KEYCODE_DPAD_DOWN);
        press(R.id.search, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.subscribe, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.playPause, KeyEvent.KEYCODE_DPAD_DOWN);
        press(R.id.speed, KeyEvent.KEYCODE_DPAD_LEFT);
        press(R.id.info, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(withText(R.string.no_shownotes_label), TIMEOUT_MS);
        Espresso.pressBack();
        Espresso.pressBack();
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_LEFT);
        press(R.id.subscribe, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(allOf(withId(R.id.episodes), hasFocus()), TIMEOUT_MS);
        Espresso.pressBack();
        Espresso.pressBack();
        waitForViewGlobally(withId(R.id.grid), TIMEOUT_MS);
    }
}
