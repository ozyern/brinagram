package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.os.Process;
import android.os.storage.StorageManager;
import android.view.View;

import androidx.annotation.RequiresApi;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.Theme;

/** How the space this app takes is shared between the app, its data and its cache. */
public final class StorageShareView extends View {

    private static final int[] COLORS = {0xFF0080FF, 0xFFFF7700, 0xFFFFB200};
    private static final float BAR_DP = 6f, GAP_DP = 1.5f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final long[] parts = new long[COLORS.length];
    private final Theme.ResourcesProvider resourcesProvider;
    private long total;

    public StorageShareView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
    }

    public void load(Utilities.Callback<String> onTotal) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        final Context context = getContext().getApplicationContext();
        Utilities.globalQueue.postRunnable(() -> {
            final long[] found = measure(context);
            if (found != null) {
                AndroidUtilities.runOnUIThread(() -> {
                    System.arraycopy(found, 0, parts, 0, parts.length);
                    total = parts[0] + parts[1] + parts[2];
                    onTotal.run(AndroidUtilities.formatFileSize(total));
                    invalidate();
                });
            }
        });
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private static long[] measure(Context context) {
        try {
            final StorageStatsManager manager = (StorageStatsManager) context.getSystemService(Context.STORAGE_STATS_SERVICE);
            final StorageStats stats = manager.queryStatsForPackage(StorageManager.UUID_DEFAULT, context.getPackageName(), Process.myUserHandle());
            return new long[] {stats.getAppBytes(), Math.max(0, stats.getDataBytes() - stats.getCacheBytes()), stats.getCacheBytes()};
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        final float top = (h - dpf2(BAR_DP)) / 2f;
        clip.rewind();
        clip.addRoundRect(getPaddingLeft(), top, w - getPaddingRight(), top + dpf2(BAR_DP), dpf2(BAR_DP) / 2f, dpf2(BAR_DP) / 2f, Path.Direction.CW);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.clipPath(clip);
        canvas.drawColor(Theme.multAlpha(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider), 0.12f));
        if (total > 0) {
            final float width = getWidth() - getPaddingLeft() - getPaddingRight(), direction = LocaleController.isRTL ? -1f : 1f;
            float x = LocaleController.isRTL ? getWidth() - getPaddingRight() : getPaddingLeft();
            for (int i = 0; i < parts.length; i++) {
                final float to = x + direction * width * parts[i] / total;
                paint.setColor(COLORS[i]);
                canvas.drawRect(Math.min(x, to), 0, Math.max(x, to) - dpf2(GAP_DP), getHeight(), paint);
                x = to;
            }
        }
        canvas.restore();
    }
}
