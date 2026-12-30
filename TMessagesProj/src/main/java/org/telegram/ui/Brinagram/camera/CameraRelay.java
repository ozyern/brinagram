package org.telegram.ui.Brinagram.camera;

import android.util.Size;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.view.Surface;

import org.telegram.messenger.FileLog;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * Hands one camera stream to the finder, upright, and to the encoder, as the sensor saw it. The encoder can come, go and be swapped
 * without touching the camera session, and a high speed stream can be thinned for sensors that have no steady mode in between.
 * Lives on the camera's thread.
 */
final class CameraRelay implements SurfaceTexture.OnFrameAvailableListener {

    private static final int EGL_RECORDABLE = 0x3142, CONNECT_TRIES = 12;
    private static final long CONNECT_RETRY_MS = 40;
    private static final String VERTEX = "attribute vec4 p; uniform mat4 m; varying vec2 t; void main() { gl_Position = p; t = (m * vec4(p.xy * 0.5 + 0.5, 0.0, 1.0)).xy; }";
    private static final String FRAGMENT = "#extension GL_OES_EGL_image_external : require\nprecision mediump float; varying vec2 t; uniform samplerExternalOES s; void main() { gl_FragColor = texture2D(s, t); }";
    private static final float[] AS_STORED = {1, 0, 0, 0, 0, -1, 0, 0, 0, 0, 1, 0, 0, 1, 0, 1};

    final Surface input;
    private final Handler handler;
    private final SurfaceTexture stream;
    private final EGLDisplay display;
    private final EGLContext context;
    private final EGLConfig config;
    private final EGLSurface nowhere;
    private final int program, texture, matrixSlot;
    private final float[] upright = new float[16];
    private final long stepNs;
    private final int width, height, finderWidth, finderHeight;
    private final Surface finder;
    private EGLSurface toFinder, toEncoder;
    private final Runnable fed;
    private boolean awaitingFeed;
    private int tries;
    private long nextNs;
    private boolean released;

    CameraRelay(Handler handler, Surface finder, int finderWidth, int finderHeight, Size capture, int width, int height, int captureFps, int fps, Runnable fed) {
        this.handler = handler;
        this.finder = finder;
        this.finderWidth = finderWidth;
        this.finderHeight = finderHeight;
        this.width = width;
        this.height = height;
        this.fed = fed;
        stepNs = captureFps > fps ? 1_000_000_000L / fps : 0;
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        final int[] version = new int[2];
        EGL14.eglInitialize(display, version, 0, version, 1);
        final EGLConfig[] configs = new EGLConfig[1];
        final int[] count = new int[1];
        EGL14.eglChooseConfig(display, new int[] {
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT | EGL14.EGL_PBUFFER_BIT,
            EGL_RECORDABLE, 1, EGL14.EGL_NONE}, 0, configs, 0, 1, count, 0);
        config = configs[0];
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        nowhere = EGL14.eglCreatePbufferSurface(display, config, new int[] {EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0);
        if (!EGL14.eglMakeCurrent(display, nowhere, nowhere, context)) {
            throw new IllegalStateException("no graphics context " + EGL14.eglGetError());
        }

        program = GLES20.glCreateProgram();
        attach(GLES20.GL_VERTEX_SHADER, VERTEX);
        attach(GLES20.GL_FRAGMENT_SHADER, FRAGMENT);
        GLES20.glLinkProgram(program);
        GLES20.glUseProgram(program);
        matrixSlot = GLES20.glGetUniformLocation(program, "m");
        final int corner = GLES20.glGetAttribLocation(program, "p");
        final FloatBuffer corners = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
        corners.put(new float[] {-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
        GLES20.glEnableVertexAttribArray(corner);
        GLES20.glVertexAttribPointer(corner, 2, GLES20.GL_FLOAT, false, 0, corners);

        final int[] names = new int[1];
        GLES20.glGenTextures(1, names, 0);
        texture = names[0];
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture);
        for (int key : new int[] {GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER}) {
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, key, GLES20.GL_LINEAR);
        }
        for (int key : new int[] {GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T}) {
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, key, GLES20.GL_CLAMP_TO_EDGE);
        }
        stream = new SurfaceTexture(texture);
        stream.setDefaultBufferSize(capture.getWidth(), capture.getHeight());
        stream.setOnFrameAvailableListener(this, handler);
        input = new Surface(stream);
        connectFinder();
    }

    private void attach(int type, String source) {
        final int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        GLES20.glAttachShader(program, shader);
        GLES20.glDeleteShader(shader);
    }

    private EGLSurface window(Surface surface) {
        try {
            final EGLSurface made = EGL14.eglCreateWindowSurface(display, config, surface, new int[] {EGL14.EGL_NONE}, 0);
            return made == EGL14.EGL_NO_SURFACE ? null : made;
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    /** The camera's previous session may still hold the finder for a moment after it was closed. */
    private void connectFinder() {
        if (released) {
            return;
        }
        toFinder = window(finder);
        if (toFinder == null && ++tries < CONNECT_TRIES) {
            handler.postDelayed(this::connectFinder, CONNECT_RETRY_MS);
        } else if (toFinder != null) {
            EGL14.eglMakeCurrent(display, toFinder, toFinder, context);
            EGL14.eglSwapInterval(display, 0);
        }
    }

    void setEncoder(Surface surface) {
        if (toEncoder != null) {
            EGL14.eglMakeCurrent(display, nowhere, nowhere, context);
            EGL14.eglDestroySurface(display, toEncoder);
            toEncoder = null;
        }
        if (surface != null && surface.isValid()) {
            toEncoder = window(surface);
            awaitingFeed = toEncoder != null;
            if (toEncoder != null) {
                EGL14.eglMakeCurrent(display, toEncoder, toEncoder, context);
                EGL14.eglSwapInterval(display, 0);
            }
        }
    }

    @Override
    public void onFrameAvailable(SurfaceTexture from) {
        if (released) {
            return;
        }
        stream.updateTexImage();
        final long time = stream.getTimestamp();
        if (stepNs > 0) {
            if (time < nextNs - stepNs / 4) {
                return;
            }
            nextNs = time > nextNs + stepNs ? time + stepNs : nextNs + stepNs;
        }
        if (toEncoder != null) {
            draw(toEncoder, width, height, AS_STORED);
            EGLExt.eglPresentationTimeANDROID(display, toEncoder, time);
            EGL14.eglSwapBuffers(display, toEncoder);
            if (awaitingFeed) {
                awaitingFeed = false;
                fed.run();
            }
        }
        if (toFinder != null) {
            stream.getTransformMatrix(upright);
            draw(toFinder, finderWidth, finderHeight, upright);
            EGL14.eglSwapBuffers(display, toFinder);
        }
    }

    private void draw(EGLSurface to, int w, int h, float[] matrix) {
        EGL14.eglMakeCurrent(display, to, to, context);
        GLES20.glViewport(0, 0, w, h);
        GLES20.glUniformMatrix4fv(matrixSlot, 1, false, matrix, 0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    }

    void release() {
        if (released) {
            return;
        }
        released = true;
        stream.setOnFrameAvailableListener(null);
        setEncoder(null);
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        if (toFinder != null) {
            EGL14.eglDestroySurface(display, toFinder);
        }
        EGL14.eglDestroySurface(display, nowhere);
        EGL14.eglDestroyContext(display, context);
        EGL14.eglReleaseThread();
    }

    /** Separate from {@link #release}: the camera goes on writing here for a moment after its session is closed, and may give up when it cannot. */
    void releaseInput() {
        input.release();
        stream.release();
    }
}
