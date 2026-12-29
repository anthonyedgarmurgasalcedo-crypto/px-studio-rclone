package tv.murga.app;

import android.view.ViewGroup;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import java.util.Collections;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import androidx.media3.ui.PlayerView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** End-to-end Media3 smoke tests on Android 9 emulator using public test media. */
@RunWith(AndroidJUnit4.class)
public class MediaPlaybackSmokeTest {
    @Test public void playsPublicLiveHlsChannelAndRendersAFrame() throws Exception {
        assertPlayback("https://demo.unified-streaming.com/k8s/live/stable/live.isml/.m3u8", "HLS en vivo");
    }

    @Test public void playsPublicDashVideoAndRendersAFrame() throws Exception {
        assertPlayback("https://storage.googleapis.com/wvmedia/clear/h264/tears/tears.mpd", "DASH");
    }

    @Test public void playsProgressiveMp4AndRendersAFrame() throws Exception {
        assertPlayback("https://storage.googleapis.com/exoplayer-test-media-1/gen-3/screens/dash-vod-single-segment/video-avc-baseline-480.mp4", "MP4");
    }

    private void assertPlayback(String url, String label) throws Exception {
        CountDownLatch firstFrame = new CountDownLatch(1);
        AtomicReference<String> error = new AtomicReference<>();
        AtomicReference<ExoPlayer> playerRef = new AtomicReference<>();

        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                PlayerView view = new PlayerView(activity);
                view.setUseController(false);
                activity.setContentView(view);
                ExoPlayer player = MediaPlayerFactory.create(activity, Collections.emptyMap());
                playerRef.set(player);
                view.setPlayer(player);
                player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                        .setMaxVideoSize(640, 360).build());
                player.addAnalyticsListener(new AnalyticsListener() {
                    @Override public void onRenderedFirstFrame(EventTime eventTime, Object output, long renderTimeMs) {
                        firstFrame.countDown();
                    }
                });
                player.addListener(new Player.Listener() {
                    @Override public void onPlayerError(PlaybackException exception) {
                        error.set(exception.getErrorCodeName() + ": " + exception.getMessage());
                        firstFrame.countDown();
                    }
                });
                player.setMediaItem(MediaItem.fromUri(url));
                player.prepare();
                player.play();
            });

            try {
                boolean rendered = firstFrame.await(55, TimeUnit.SECONDS);
                assertTrue(label + " no consiguió renderizar un primer fotograma. Error: " + error.get(), rendered);
                assertNull(label + " devolvió error de reproducción: " + error.get(), error.get());
            } finally {
                scenario.onActivity(activity -> scenarioRelease(playerRef));
            }
        }
    }

    private void scenarioRelease(AtomicReference<ExoPlayer> playerRef) {
        ExoPlayer player = playerRef.getAndSet(null);
        if (player != null) player.release();
    }
}
