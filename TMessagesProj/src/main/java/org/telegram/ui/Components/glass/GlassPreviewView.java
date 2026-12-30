package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.AndroidUtilities.dpf2;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.content.ContextCompat;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.utils.RenderNodeEffects;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.LiquidGlassEffect;

public class GlassPreviewView extends View {

    private static final int[] ICONS = {R.drawable.filled_open_message, R.drawable.brina_tab_contacts, R.drawable.msg_calls, R.drawable.brina_tab_settings};
    private static final int[] TITLES = {R.string.MainTabsChats, R.string.MainTabsContacts, R.string.MainTabsCalls, R.string.Settings};

    private final Paint gradient = new Paint();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final TextPaint label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final Path panePath = new Path();
    private final RectF pill = new RectF(), circle = new RectF();
    private final RectF picture = new RectF();
    private final Rect crop = new Rect();
    private final Drawable[] icons = new Drawable[ICONS.length];
    private final Drawable search;
    private Bitmap wallpaper;
    private float pan, lastX;

    public GlassPreviewView(Context context) {
        super(context);
        for (int i = 0; i < icons.length; i++) {
            icons[i] = ContextCompat.getDrawable(context, ICONS[i]).mutate();
        }
        search = ContextCompat.getDrawable(context, R.drawable.outline_header_search).mutate();
        label.setTextSize(dp(10));
        label.setTextAlign(Paint.Align.CENTER);
        final Drawable background = Theme.getCachedWallpaperNonBlocking();
        if (background instanceof BitmapDrawable) {
            wallpaper = ((BitmapDrawable) background).getBitmap();
        }
    }

    private int heightDp = 190;

    public GlassPreviewView setHeightDp(int value) {
        heightDp = value;
        requestLayout();
        return this;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(dp(heightDp), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        gradient.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFFFF2D55, 0xFF5856D6, 0xFF32ADE6, 0xFF34C759}, null, Shader.TileMode.CLAMP));
        clip.rewind();
        clip.addRoundRect(0, 0, w, h, dp(20), dp(20), Path.Direction.CW);
        final float height = dp(54), row = w * 0.85f, left = (w - row) / 2f, bottom = h - dp(16);
        circle.set(left + row - height, bottom - height, left + row, bottom);
        pill.set(left, bottom - height, circle.left - dp(8), bottom);
        pan = (w - pictureWidth()) / 2f;
    }

    private float pictureWidth() {
        return wallpaper == null ? getWidth() : getWidth() * 1.8f;
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (wallpaper == null) {
            return false;
        }
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE) {
            pan = Math.max(getWidth() - pictureWidth(), Math.min(0, pan + event.getX() - lastX));
            invalidate();
        }
        lastX = event.getX();
        return true;
    }

    private void drawPage(Canvas canvas) {
        if (wallpaper == null || wallpaper.isRecycled()) {
            canvas.drawRect(0, 0, getWidth(), getHeight(), gradient);
            return;
        }
        picture.set(pan, 0, pan + pictureWidth(), getHeight());
        final float scale = Math.max(picture.width() / wallpaper.getWidth(), picture.height() / wallpaper.getHeight());
        final int w = Math.round(picture.width() / scale), h = Math.round(picture.height() / scale);
        final int x = (wallpaper.getWidth() - w) / 2, y = (wallpaper.getHeight() - h) / 2;
        crop.set(x, y, x + w, y + h);
        canvas.drawBitmap(wallpaper, crop, picture, bitmapPaint);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        final boolean dark = Theme.isCurrentThemeDark();
        canvas.save();
        canvas.clipPath(clip);
        drawPage(canvas);
        if (GlassConfig.shaders() && canvas.isHardwareAccelerated() && GlassConfig.style != GlassConfig.STYLE_TRANSPARENT) {
            recordPage();
            drawGlass(canvas, pill, 0, dark);
            drawGlass(canvas, circle, 1, dark);
        } else {
            fill.setColor(GlassConfig.barTint(dark));
            canvas.drawRoundRect(pill, pill.height() / 2f, pill.height() / 2f, fill);
            canvas.drawOval(circle, fill);
        }
        drawContent(canvas);
        canvas.restore();
    }

    private void drawContent(Canvas canvas) {
        final int ink = GlassConfig.nearlySolid() && !Theme.isCurrentThemeDark() ? 0xFF1A1A1A : 0xFFFFFFFF;
        final int selected = GlassConfig.content(ink, true);
        final float tab = (pill.width() - dp(8)) / icons.length;
        fill.setColor(GlassConfig.puckFill(true));
        final RectF slot = new RectF(pill.left + dp(4), pill.top + dp(4), pill.left + dp(4) + tab, pill.bottom - dp(4));
        canvas.drawRoundRect(slot, slot.height() / 2f, slot.height() / 2f, fill);
        for (int i = 0; i < icons.length; i++) {
            final int color = i == 0 ? selected : ink;
            final float cx = pill.left + dp(4) + tab * (i + 0.5f);
            drawIcon(canvas, icons[i], cx, pill.top + dp(20), dp(26), color);
            label.setColor(color);
            canvas.drawText(TextUtils.ellipsize(LocaleController.getString(TITLES[i]), label, tab - dp(4), TextUtils.TruncateAt.END).toString(), cx, pill.bottom - dp(9), label);
        }
        drawIcon(canvas, search, circle.centerX(), circle.centerY(), dp(26), selected);
    }

    private static void drawIcon(Canvas canvas, Drawable icon, float cx, float cy, int size, int color) {
        icon.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        icon.setBounds((int) (cx - size / 2f), (int) (cy - size / 2f), (int) (cx + size / 2f), (int) (cy + size / 2f));
        icon.draw(canvas);
    }

    private RenderNode page;
    private final RenderNode[] panes = new RenderNode[2];
    private final LiquidGlassEffect[] effects = new LiquidGlassEffect[2];

    @RequiresApi(api = 33)
    private void recordPage() {
        if (page == null) {
            page = new RenderNode("glassPreview");
        }
        page.setPosition(0, 0, getWidth(), getHeight());
        final RecordingCanvas c = page.beginRecording();
        drawPage(c);
        page.endRecording();
        final RenderEffect vibrancy = RenderNodeEffects.createSaturationXRenderEffect(GlassConfig.saturation());
        final float frost = dpf2(GlassConfig.frostDp());
        page.setRenderEffect(frost < 0.5f ? vibrancy : RenderEffect.createBlurEffect(frost, frost, vibrancy, Shader.TileMode.CLAMP));
    }

    @RequiresApi(api = 33)
    private void drawGlass(Canvas canvas, RectF rect, int index, boolean dark) {
        if (panes[index] == null) {
            panes[index] = new RenderNode("glassPreviewPane");
            effects[index] = new LiquidGlassEffect(panes[index]);
        }
        final int left = Math.round(rect.left), top = Math.round(rect.top);
        final int width = Math.round(rect.width()), height = Math.round(rect.height());
        final RenderNode node = panes[index];
        node.setPosition(0, 0, width, height);
        final RecordingCanvas c = node.beginRecording();
        c.translate(-left, -top);
        c.drawRenderNode(page);
        node.endRecording();
        final float r = height / 2f;
        final LiquidGlassEffect.Optics optics = LiquidGlassEffect.Optics.forBar(width, height, dark);
        if (GlassConfig.style != GlassConfig.STYLE_LIQUID) {
            optics.lensAmount = 0f;
            optics.rim = 0;
        }
        effects[index].update(width, height, r, r, r, r, optics);
        canvas.save();
        panePath.rewind();
        panePath.addRoundRect(rect, r, r, Path.Direction.CW);
        canvas.clipPath(panePath);
        canvas.translate(left, top);
        canvas.drawRenderNode(node);
        canvas.restore();
    }
}
