package com.example.enchantwall;

import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import android.view.View;
import android.view.View.MeasureSpec;
import android.webkit.WebSettings;
import android.webkit.WebView;

/**
 * Live wallpaper: nhúng một WebView chạy index.html, mỗi khung hình vẽ WebView
 * lên Surface của hình nền.
 */
public class WebWallpaperService extends WallpaperService {

    private static final int FPS = 60;   // giảm xuống 30 nếu muốn đỡ tốn pin
    private static final long FRAME_MS = 1000L / FPS;
    private static final String PAGE = "file:///android_asset/index.html";

    @Override
    public Engine onCreateEngine() {
        return new WebEngine();
    }

    private class WebEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private WebView webView;
        private boolean visible = false;
        private int width = 0;
        private int height = 0;

        private long nextFrameAt = 0;

        // Vẽ theo nhịp cố định: thời gian vẽ mỗi khung được trừ vào thời gian chờ,
        // nên máy nhanh thì đạt đúng FPS, máy chậm thì vẽ liên tục hết mức có thể
        private final Runnable drawLoop = new Runnable() {
            @Override
            public void run() {
                drawFrame();
                if (visible) {
                    nextFrameAt += FRAME_MS;
                    long now = SystemClock.uptimeMillis();
                    if (nextFrameAt < now) nextFrameAt = now;
                    handler.postAtTime(this, nextFrameAt);
                }
            }
        };

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(false);

            webView = new WebView(getApplicationContext());
            WebSettings s = webView.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            webView.setBackgroundColor(Color.BLACK);
            webView.setVerticalScrollBarEnabled(false);
            webView.setHorizontalScrollBarEnabled(false);
            webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
            // WebView không nằm trong cửa sổ thật, nên báo cho nó biết là "đang hiển thị"
            webView.dispatchWindowVisibilityChanged(View.VISIBLE);
            webView.loadUrl(PAGE);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            super.onSurfaceChanged(holder, format, w, h);
            width = w;
            height = h;
            layoutWebView();
            drawFrame();
        }

        private void layoutWebView() {
            if (webView == null || width <= 0 || height <= 0) return;
            webView.measure(
                    MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
            webView.layout(0, 0, width, height);
        }

        @Override
        public void onVisibilityChanged(boolean isVisible) {
            visible = isVisible;
            if (webView == null) return;
            handler.removeCallbacks(drawLoop);
            if (isVisible) {
                webView.onResume();
                webView.resumeTimers();
                webView.dispatchWindowVisibilityChanged(View.VISIBLE);
                nextFrameAt = SystemClock.uptimeMillis();
                handler.post(drawLoop);
            } else {
                // Tắt màn hình / mở app khác thì dừng hẳn cho đỡ tốn pin
                webView.onPause();
                webView.pauseTimers();
            }
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            handler.removeCallbacks(drawLoop);
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onDestroy() {
            visible = false;
            handler.removeCallbacks(drawLoop);
            if (webView != null) {
                webView.destroy();
                webView = null;
            }
            super.onDestroy();
        }

        private void drawFrame() {
            if (webView == null) return;
            SurfaceHolder holder = getSurfaceHolder();
            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas != null) {
                    canvas.drawColor(Color.BLACK);
                    webView.draw(canvas);
                }
            } catch (Exception ignored) {
                // surface có thể vừa bị huỷ, bỏ qua khung này
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas);
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }
}
