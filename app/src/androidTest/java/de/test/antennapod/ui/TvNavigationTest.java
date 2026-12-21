package de.test.antennapod.ui;

import android.content.Intent;
import android.view.KeyEvent;
import androidx.test.espresso.Espresso;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.ActivityTestRule;
import de.danoeh.antennapod.R;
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
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static de.test.antennapod.EspressoTestUtils.waitForViewGlobally;
import static org.hamcrest.Matchers.allOf;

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
        onView(withId(id)).perform(pressKey(key));
    }

    @Test
    public void navigateLibraryAndEpisodes() throws Exception {
        fixtures.addHostedFeedData();
        fixtures.hostedFeeds.forEach(feed -> feed.getItems().forEach(item -> item.getMedia().setId(0)));
        fixtures.addLocalFeedData(true);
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
    public void subscribeFromEmptyLibrary() throws Exception {
        fixtures.addHostedFeedData();
        rule.launchActivity(new Intent());
        press(R.id.addPodcast, KeyEvent.KEYCODE_DPAD_CENTER);
        onView(withId(R.id.query)).perform(replaceText(fixtures.hostedFeeds.get(0).getDownloadUrl()));
        Espresso.closeSoftKeyboard();
        press(R.id.query, KeyEvent.KEYCODE_DPAD_DOWN);
        press(R.id.search, KeyEvent.KEYCODE_DPAD_CENTER);
        press(R.id.subscribe, KeyEvent.KEYCODE_DPAD_RIGHT);
        press(R.id.episodes, KeyEvent.KEYCODE_DPAD_LEFT);
        press(R.id.subscribe, KeyEvent.KEYCODE_DPAD_CENTER);
        waitForViewGlobally(allOf(withId(R.id.episodes), hasFocus()), TIMEOUT_MS);
        Espresso.pressBack();
        Espresso.pressBack();
        waitForViewGlobally(withId(R.id.grid), TIMEOUT_MS);
    }
}
