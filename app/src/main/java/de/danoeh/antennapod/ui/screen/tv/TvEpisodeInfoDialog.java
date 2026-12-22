package de.danoeh.antennapod.ui.screen.tv;

import android.app.Dialog;
import android.os.Bundle;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import androidx.core.text.HtmlCompat;
import androidx.fragment.app.DialogFragment;
import de.danoeh.antennapod.R;
import de.danoeh.antennapod.databinding.TvEpisodeInfoBinding;
import de.danoeh.antennapod.model.feed.FeedItem;
import de.danoeh.antennapod.model.feed.FeedMedia;
import de.danoeh.antennapod.storage.database.DBReader;
import de.danoeh.antennapod.ui.common.Converter;
import de.danoeh.antennapod.ui.common.DateFormatter;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;

import java.util.ArrayList;
import java.util.List;

public class TvEpisodeInfoDialog extends DialogFragment {
    private static final String MEDIA_ID = "media_id";
    private Disposable request;

    static TvEpisodeInfoDialog forEpisode(long id) {
        TvEpisodeInfoDialog dialog = new TvEpisodeInfoDialog();
        Bundle args = new Bundle();
        args.putLong(MEDIA_ID, id);
        dialog.setArguments(args);
        return dialog;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle state) {
        Dialog dialog = new Dialog(requireContext(), R.style.Theme_AntennaPod_Dark_NoTitle);
        TvEpisodeInfoBinding binding = TvEpisodeInfoBinding.inflate(dialog.getLayoutInflater());
        dialog.setContentView(binding.getRoot());
        binding.scroll.requestFocus();
        long mediaId = requireArguments().getLong(MEDIA_ID);
        request = Single.fromCallable(() -> DBReader.getFeedMedia(mediaId))
                .map(media -> {
                    DBReader.loadDescriptionOfFeedItem(media.getItem());
                    return new Info(media, formatNotes(media.getItem().getDescription()));
                }).subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread()).subscribe(info -> {
                    FeedMedia media = info.media();
                    FeedItem item = media.getItem();
                    binding.title.setText(media.getEpisodeTitle());
                    List<String> details = new ArrayList<>();
                    details.add(media.getFeedTitle());
                    if (item.getPubDate() != null) {
                        details.add(DateFormatter.formatAbbrev(requireContext(), item.getPubDate()));
                    }
                    if (media.getDuration() > 0) {
                        details.add(Converter.getDurationStringLong(media.getDuration()));
                    }
                    binding.details.setText(TextUtils.join("  ·  ", details));
                    binding.notes.setText(TextUtils.isEmpty(info.notes())
                            ? getString(R.string.no_shownotes_label) : info.notes());
                }, error -> binding.notes.setText(R.string.error_label));
        return dialog;
    }

    private record Info(FeedMedia media, CharSequence notes) { }

    private static CharSequence formatNotes(String description) {
        if (TextUtils.isEmpty(description)) {
            return "";
        }
        Document document = Jsoup.parseBodyFragment(description);
        if (document.body().childrenSize() == 0) {
            return document.body().wholeText().trim();
        }
        String html = Jsoup.clean(description, "", Safelist.simpleText().addTags("p", "br", "div", "li", "ul", "ol"),
                document.outputSettings().prettyPrint(false));
        return HtmlCompat.fromHtml(html.trim(), HtmlCompat.FROM_HTML_MODE_LEGACY);
    }

    @Override
    public void onDestroyView() {
        request.dispose();
        super.onDestroyView();
    }
}
