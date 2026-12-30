package org.telegram.ui.Brinagram.calls;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AvatarDrawable;
import org.telegram.ui.Components.BackupImageView;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalRecyclerView;

public class CallRecordingCell extends FrameLayout {

    private final int account;
    private final AvatarDrawable placeholder = new AvatarDrawable();
    private final BackupImageView avatar;
    private final TextView name, details;
    private final ImageView wave;

    CallRecordingCell(Context context, int account, Theme.ResourcesProvider resources) {
        super(context);
        this.account = account;
        avatar = new BackupImageView(context);
        avatar.setRoundRadius(dp(22));
        addView(avatar, LayoutHelper.createFrame(44, 44, Gravity.LEFT | Gravity.CENTER_VERTICAL, 16, 0, 0, 0));
        name = line(context, 16, Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resources));
        name.setTypeface(AndroidUtilities.semibold());
        details = line(context, 14, Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, resources));
        details.setFontFeatureSettings("tnum");
        addView(name, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 74, 11, 60, 0));
        addView(details, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.TOP, 74, 35, 60, 0));
        wave = new ImageView(context);
        wave.setScaleType(ImageView.ScaleType.CENTER);
        wave.setImageResource(R.drawable.brina_input_waveform);
        wave.setColorFilter(new PorterDuffColorFilter(Theme.getColor(Theme.key_featuredStickers_addButton, resources), PorterDuff.Mode.SRC_IN));
        addView(wave, LayoutHelper.createFrame(48, 48, Gravity.RIGHT | Gravity.CENTER_VERTICAL, 0, 0, 8, 0));
    }

    private static TextView line(Context context, int size, int color) {
        final TextView line = new TextView(context);
        line.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        line.setTextColor(color);
        line.setSingleLine(true);
        line.setEllipsize(TextUtils.TruncateAt.END);
        return line;
    }

    void set(CallRecording recording) {
        final TLRPC.User user = recording.peerId == 0 ? null : MessagesController.getInstance(account).getUser(recording.peerId);
        if (user != null) {
            placeholder.setInfo(account, user);
            avatar.setForUserOrChat(user, placeholder);
        } else {
            placeholder.setInfo(recording.peerId, recording.peerName, "");
            avatar.setImageDrawable(placeholder);
        }
        name.setText(recording.name());
        details.setText(describe(recording));
        setContentDescription(recording.name() + ", " + details.getText());
    }

    static String describe(CallRecording recording) {
        return LocaleController.getInstance().getFormatterDay().format(recording.startedAt())
            + "  \u00B7  " + AndroidUtilities.formatLongDuration((int) (recording.durationMs / 1000))
            + "  \u00B7  " + getString(recording.outgoing ? R.string.BrinaRecordOutgoing : R.string.BrinaRecordIncoming);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(dp(66), MeasureSpec.EXACTLY));
    }

    public static final class Factory extends UItem.UItemFactory<CallRecordingCell> {
        static { setup(new Factory()); }

        @Override
        public CallRecordingCell createView(Context context, RecyclerListView listView, int currentAccount, int classGuid, Theme.ResourcesProvider resourcesProvider) {
            return new CallRecordingCell(context, currentAccount, resourcesProvider);
        }

        @Override
        public void bindView(View view, UItem item, boolean divider, UniversalAdapter adapter, UniversalRecyclerView listView) {
            ((CallRecordingCell) view).set((CallRecording) item.object);
        }

        public static UItem of(CallRecording recording) {
            final UItem item = UItem.ofFactory(Factory.class);
            item.object = recording;
            item.text = recording.name();
            return item;
        }
    }
}
