package org.telegram.ui.Components.glass;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SharedConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;

/** Large title that scrolls with a page, and the blur the page dissolves into under its bar. */
public class CollapsingHeader extends View implements ViewTreeObserver.OnPreDrawListener {

    private static final int TITLE_BLOCK_DP = 60;
    private static final int TITLE_SIZE_DP = 34;
    private static final int TITLE_MIN_SIZE_DP = 24;
    private static final int TITLE_INSET_DP = 24;
    private static final int FADE_DP = 30;
    private static final float CAPTURE_SCALE = 0.25f;

    private static Typeface titleTypeface;

    private final ActionBar bar;
    private final FrameLayout page;
    private final RecyclerListView list;
    private final boolean largeTitle;

    private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private @Nullable StaticLayout titleLayout;
    private CharSequence titleText;

    private final Paint fadePaint = new Paint();
    private @Nullable Object blur;
    private int barHeight;
    private int pageColor;
    private boolean searching;
    private float scrolled = -1;
    private float titleProgress;

    private final RecyclerView.ItemDecoration titleDecoration = new RecyclerView.ItemDecoration() {
        @Override
        public void onDraw(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
            drawLargeTitle(canvas);
        }
    };

    /** Returns null when the page has no plain full-height list to scroll under the bar. */
    public static @Nullable CollapsingHeader attach(ActionBar bar, RecyclerView list, @Nullable View fragmentView, boolean largeTitle) {
        if (!(list instanceof RecyclerListView) || !(fragmentView instanceof FrameLayout)
            || list.getParent() != fragmentView || bar.getParent() == null || fragmentView.getParent() != bar.getParent()
            || fragmentView.getFitsSystemWindows() || fragmentView.getPaddingTop() != 0
            || ((FrameLayout.LayoutParams) list.getLayoutParams()).topMargin != 0) {
            return null;
        }
        return new CollapsingHeader(bar, (RecyclerListView) list, (FrameLayout) fragmentView, largeTitle);
    }

    private CollapsingHeader(ActionBar bar, RecyclerListView list, FrameLayout page, boolean largeTitle) {
        super(bar.getContext());
        this.bar = bar;
        this.list = list;
        this.page = page;
        this.largeTitle = largeTitle;
        titlePaint.setTypeface(titleTypeface());
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        page.setClipToPadding(false);
        list.setClipToPadding(false);
        if (largeTitle) {
            list.addItemDecoration(titleDecoration);
        }
        page.addView(this, page.indexOfChild(list) + 1, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, 0));
        setBarHeight(ActionBar.getCurrentActionBarHeight() + (bar.getOccupyStatusBar() ? AndroidUtilities.statusBarHeight : 0));
    }

    public static Typeface titleTypeface() {
        if (titleTypeface == null) {
            titleTypeface = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? Typeface.create(null, 600, false) : AndroidUtilities.bold();
        }
        return titleTypeface;
    }

    public void detach() {
        list.removeItemDecoration(titleDecoration);
        list.setHeaderInset(0);
        setTopMargin(list, 0);
        page.setPadding(page.getPaddingLeft(), 0, page.getPaddingRight(), page.getPaddingBottom());
        page.removeView(this);
    }

    public void setBarHeight(int height) {
        if (barHeight == height) {
            return;
        }
        barHeight = height;
        page.setPadding(page.getPaddingLeft(), height, page.getPaddingRight(), page.getPaddingBottom());
        setTopMargin(list, -height);
        getLayoutParams().height = height + dp(FADE_DP);
        setTopMargin(this, -height);
        updateInset();
    }

    public void setSearching(boolean searching) {
        this.searching = searching;
        updateInset();
        list.invalidate();
    }

    public void setPageColor(int color) {
        if (pageColor != color) {
            pageColor = color;
            fadePaint.setShader(null);
            blur = null;
            invalidate();
        }
        list.invalidate();
    }

    public void onTitleChanged() {
        list.invalidate();
    }

    public float getTitleProgress() {
        return titleProgress;
    }

    private static void setTopMargin(View view, int margin) {
        final FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) view.getLayoutParams();
        lp.topMargin = margin;
        view.setLayoutParams(lp);
    }

    private boolean hasLargeTitle() {
        return largeTitle && !searching && !TextUtils.isEmpty(bar.getOwnTitle());
    }

    private void updateInset() {
        list.setHeaderInset(barHeight + (hasLargeTitle() ? dp(TITLE_BLOCK_DP) : 0));
    }

    private float findScrolled() {
        if (list.getVisibility() != VISIBLE) {
            return Float.MAX_VALUE;
        }
        final RecyclerView.LayoutManager manager = list.getLayoutManager();
        if (manager == null || list.getChildCount() == 0) {
            return 0;
        }
        for (int i = 0; i < list.getChildCount(); i++) {
            final View child = list.getChildAt(i);
            if (list.getChildAdapterPosition(child) == 0) {
                return Math.max(0, list.getPaddingTop() - manager.getDecoratedTop(child));
            }
        }
        return Float.MAX_VALUE;
    }

    private void drawLargeTitle(Canvas canvas) {
        if (!hasLargeTitle() || scrolled > dp(TITLE_BLOCK_DP) + barHeight) {
            return;
        }
        final CharSequence text = bar.getOwnTitle();
        final int width = list.getWidth() - 2 * dp(TITLE_INSET_DP);
        if (width <= 0) {
            return;
        }
        if (titleLayout == null || !TextUtils.equals(titleText, text) || titleLayout.getWidth() != width) {
            titleText = text;
            titlePaint.setTextSize(dp(TITLE_SIZE_DP));
            final float textWidth = Layout.getDesiredWidth(text, titlePaint);
            if (textWidth > width) {
                titlePaint.setTextSize(Math.max(dp(TITLE_MIN_SIZE_DP), dp(TITLE_SIZE_DP) * width / textWidth - 1));
            }
            titleLayout = new StaticLayout(TextUtils.ellipsize(text, titlePaint, width, TextUtils.TruncateAt.END), titlePaint, width, Layout.Alignment.ALIGN_NORMAL, 1f, 0, false);
        }
        titlePaint.setColor(bar.getTitleColor());
        canvas.save();
        canvas.translate(dp(TITLE_INSET_DP), list.getPaddingTop() - Math.max(0, scrolled) - dp(TITLE_BLOCK_DP) + (dp(TITLE_BLOCK_DP) - titleLayout.getHeight()) / 2f);
        titleLayout.draw(canvas);
        canvas.restore();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return false;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        getViewTreeObserver().removeOnPreDrawListener(this);
    }

    @Override
    public boolean onPreDraw() {
        final float now = findScrolled();
        final boolean moved = now != scrolled;
        if (moved) {
            scrolled = now;
            if (hasLargeTitle()) {
                list.invalidate();
            }
            final float start = dp(hasLargeTitle() ? TITLE_BLOCK_DP / 2f : 0);
            final float progress = largeTitle && !hasLargeTitle() ? 1f : Math.max(0f, Math.min(1f, (now - start) / dp(TITLE_BLOCK_DP / 2f)));
            if (titleProgress != progress) {
                titleProgress = progress;
                bar.invalidate();
            }
        }
        if (moved || scrolled > 0 && list.isDirty()) {
            invalidate();
        }
        return true;
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        if (scrolled <= 0 || list.getVisibility() != VISIBLE) {
            return;
        }
        final float strength = Math.min(1f, scrolled / dp(16));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && canvas.isHardwareAccelerated() && SharedConfig.chatBlurEnabled()) {
            if (blur == null) {
                blur = new Blur();
            }
            ((Blur) blur).draw(canvas, strength);
            return;
        }
        if (fadePaint.getShader() == null) {
            fadePaint.setShader(new LinearGradient(0, 0, 0, getHeight(),
                new int[] {pageColor, Theme.multAlpha(pageColor, 0.94f), Theme.multAlpha(pageColor, 0f)},
                new float[] {0f, barHeight / (float) getHeight(), 1f}, Shader.TileMode.CLAMP));
        }
        fadePaint.setAlpha((int) (255 * strength));
        canvas.drawRect(0, 0, getWidth(), getHeight(), fadePaint);
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private class Blur {
        private static final String FADE_SHADER =
            "uniform shader content;" +
            "uniform float height;" +
            "uniform float solid;" +
            "layout(color) uniform half4 page;" +
            "half4 main(float2 c) {" +
            "  float t = c.y / height;" +
            "  float u = clamp((t - solid) / (1.0 - solid), 0.0, 1.0);" +
            "  float mask = 1.0 - u * u * (3.0 - 2.0 * u);" +
            "  half4 color = mix(content.eval(c), page, half(0.86 * mask));" +
            "  float noise = fract(52.9829189 * fract(dot(c, float2(0.06711056, 0.00583715))));" +
            "  color.rgb += half((noise - 0.5) / 255.0);" +
            "  return half4(color.rgb, 1.0) * half(mask);" +
            "}";

        private final RenderNode node = new RenderNode("header");
        private final RuntimeShader shader = new RuntimeShader(FADE_SHADER);
        private int width, height;

        void draw(Canvas canvas, float strength) {
            final int w = Math.max(1, Math.round(getWidth() * CAPTURE_SCALE));
            final int h = Math.max(1, Math.round(getHeight() * CAPTURE_SCALE));
            if (width != w || height != h) {
                width = w;
                height = h;
                node.setPosition(0, 0, w, h);
                shader.setFloatUniform("height", h);
                shader.setFloatUniform("solid", barHeight / (float) getHeight());
                shader.setColorUniform("page", pageColor);
                final float radius = dp(16) * CAPTURE_SCALE;
                node.setRenderEffect(RenderEffect.createChainEffect(
                    RenderEffect.createRuntimeShaderEffect(shader, "content"),
                    RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)));
            }
            final RecordingCanvas c = node.beginRecording(w, h);
            try {
                c.drawColor(pageColor);
                c.scale(CAPTURE_SCALE, CAPTURE_SCALE);
                c.translate(list.getX() - getX(), list.getY() - getY());
                list.drawSectionsBackgrounds(c);
                if (largeTitle) {
                    drawLargeTitle(c);
                }
                final long time = getDrawingTime();
                for (int i = 0; i < list.getChildCount(); i++) {
                    final View child = list.getChildAt(i);
                    if (child.getVisibility() == VISIBLE && child.getY() < getHeight() && child.getY() + child.getHeight() > 0) {
                        list.drawChild(c, child, time);
                    }
                }
            } finally {
                node.endRecording();
            }
            node.setAlpha(strength);
            canvas.save();
            canvas.scale(getWidth() / (float) w, getHeight() / (float) h);
            canvas.drawRenderNode(node);
            canvas.restore();
        }
    }
}
