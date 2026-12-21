package de.danoeh.antennapod.ui.screen.tv;

import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedItemFilter;
import de.danoeh.antennapod.model.feed.SortOrder;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.storage.database.DBWriter;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.schedulers.Schedulers;

import java.util.List;

final class TvFavorites {
    private static final FeedItemFilter FILTER = new FeedItemFilter(FeedItemFilter.IS_FAVORITE,
            FeedItemFilter.HAS_MEDIA, FeedItemFilter.INCLUDE_ALL_FEED_STATES);

    private TvFavorites() {
    }

    static List<FeedItem> load(int limit) {
        return DBReader.getEpisodes(0, limit, FILTER, SortOrder.DATE_NEW_OLD);
    }

    static Completable toggle(FeedItem item) {
        return Completable.fromFuture(DBWriter.toggleFavoriteItem(item))
                .subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread());
    }
}
