package app.slayter.study;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.window.OnBackInvokedDispatcher;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Locale;

/** Shows the app that is packed inside the APK. There is no internet permission. */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final int PICK = 1, SAVE = 2;

    private FrameLayout root;
    private WebView web;
    private View fullscreen;
    private WebChromeClient.CustomViewCallback fullscreenDone;
    private ValueCallback<Uri[]> picking;

    /* a file the page wants to save: collected here, then written where the person chooses */
    private File pending;
    private OutputStream pendingOut;
    private boolean pendingBroken;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        keepClearOfSystemBars();
        paint(false);

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        web.addJavascriptInterface(new Saver(), "SlayterFiles");
        web.setWebViewClient(new Pages());
        web.setWebChromeClient(new Chrome());
        web.loadUrl("https://" + HOST + "/index.html");

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        }
    }

    /* Android 15 draws apps under the system bars; pad the page so nothing is hidden */
    @SuppressWarnings("deprecation")
    private void keepClearOfSystemBars() {
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(i.left, i.top, i.right, i.bottom);
                return WindowInsets.CONSUMED;
            }
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
    }

    @SuppressWarnings("deprecation")
    private void paint(boolean dark) {
        int color = dark ? 0xFF151B31 : 0xFFF5F9FF;
        Window window = getWindow();
        root.setBackgroundColor(color);
        if (Build.VERSION.SDK_INT < 35) {
            window.setStatusBarColor(color);
            window.setNavigationBarColor(color);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = window.getInsetsController();
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (controller != null) controller.setSystemBarsAppearance(dark ? 0 : light, light);
        } else {
            window.getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    private static String typeOf(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".js") || path.endsWith(".mjs")) return "text/javascript";
        if (path.endsWith(".wasm")) return "application/wasm";
        if (path.endsWith(".ttf")) return "font/ttf";
        if (path.endsWith(".woff")) return "font/woff";
        if (path.endsWith(".woff2")) return "font/woff2";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".txt")) return "text/plain";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    /** Serves the packed files and nothing else. */
    private class Pages extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            String scheme = url.getScheme();
            if (!"http".equals(scheme) && !"https".equals(scheme)) return null;
            if (HOST.equals(url.getHost()) && url.getPath() != null) {
                String path = url.getPath().length() > 1 ? url.getPath().substring(1) : "index.html";
                try {
                    InputStream in = getAssets().open(path);
                    String type = typeOf(path);
                    return new WebResourceResponse(type, type.startsWith("text/") ? "UTF-8" : null, in);
                } catch (IOException e) {
                    /* falls through to "not found" */
                }
            }
            return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", new HashMap<>(), new ByteArrayInputStream(new byte[0]));
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (HOST.equals(request.getUrl().getHost())) return false;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl()));
            } catch (ActivityNotFoundException e) {
                /* no browser installed */
            }
            return true;
        }
    }

    private class Chrome extends WebChromeClient {
        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            if (picking != null) picking.onReceiveValue(null);
            picking = callback;
            String[] accept = params.getAcceptTypes();
            boolean onlyImages = accept.length == 1 && "image/*".equals(accept[0]);
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(onlyImages ? "image/*" : "*/*")
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
            try {
                startActivityForResult(intent, PICK);
            } catch (ActivityNotFoundException e) {
                picking = null;
                return false;
            }
            return true;
        }

        /* full screen for reading and the slideshow */
        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            if (fullscreen != null) {
                callback.onCustomViewHidden();
                return;
            }
            fullscreen = view;
            fullscreenDone = callback;
            view.setBackgroundColor(0xFF000000);
            root.addView(view, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            web.setVisibility(View.INVISIBLE);
        }

        @Override
        public void onHideCustomView() {
            if (fullscreen == null) return;
            root.removeView(fullscreen);
            fullscreen = null;
            web.setVisibility(View.VISIBLE);
            fullscreenDone.onCustomViewHidden();
        }
    }

    /** Called by the page (window.SlayterFiles). */
    private class Saver {
        private String name, type;

        @JavascriptInterface
        public void start(String fileName, String mimeType) {
            name = fileName;
            type = mimeType;
            pending = new File(getCacheDir(), "export.tmp");
            pendingBroken = false;
            try {
                pendingOut = new FileOutputStream(pending);
            } catch (IOException e) {
                pendingBroken = true;
            }
        }

        @JavascriptInterface
        public void add(String chunk) {
            try {
                if (!pendingBroken) pendingOut.write(Base64.decode(chunk, Base64.DEFAULT));
            } catch (IOException e) {
                pendingBroken = true;
            }
        }

        @JavascriptInterface
        public void finish() {
            try {
                if (pendingOut != null) pendingOut.close();
            } catch (IOException e) {
                pendingBroken = true;
            }
            runOnUiThread(() -> {
                if (pendingBroken) {
                    saved(false);
                    return;
                }
                /* a type that matches the name keeps the picker from adding ".zip" or another ending */
                String known = MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT));
                if (known != null && ("application/zip".equals(type) || "application/octet-stream".equals(type))) type = known;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(type)
                        .putExtra(Intent.EXTRA_TITLE, name);
                try {
                    startActivityForResult(intent, SAVE);
                } catch (ActivityNotFoundException e) {
                    saved(false);
                }
            });
        }

        /* pictures go straight into Pictures/Slayter of the gallery; no permission is needed from Android 10 on */
        private Uri galleryUri;
        private OutputStream galleryOut;
        private boolean galleryBroken;

        @JavascriptInterface
        public boolean canGallery() {
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
        }

        @JavascriptInterface
        public void galleryStart(String fileName, String mimeType) {
            galleryUri = null;
            galleryOut = null;
            galleryBroken = true;
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
            try {
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Slayter");
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                galleryUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (galleryUri != null) {
                    galleryOut = getContentResolver().openOutputStream(galleryUri);
                    galleryBroken = galleryOut == null;
                }
            } catch (Exception e) {
                galleryBroken = true;
            }
        }

        @JavascriptInterface
        public void galleryAdd(String chunk) {
            try {
                if (!galleryBroken && galleryOut != null) galleryOut.write(Base64.decode(chunk, Base64.DEFAULT));
            } catch (IOException e) {
                galleryBroken = true;
            }
        }

        @JavascriptInterface
        public boolean galleryFinish() {
            try {
                if (galleryOut != null) galleryOut.close();
            } catch (IOException e) {
                galleryBroken = true;
            }
            galleryOut = null;
            if (galleryUri == null) return false;
            try {
                if (galleryBroken) {
                    getContentResolver().delete(galleryUri, null, null);
                } else {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    getContentResolver().update(galleryUri, values, null, null);
                }
            } catch (Exception e) {
                galleryBroken = true;
            }
            galleryUri = null;
            return !galleryBroken;
        }

        @JavascriptInterface
        public void theme(boolean dark) {
            runOnUiThread(() -> paint(dark));
        }
    }

    private void saved(boolean ok) {
        if (pending != null) pending.delete();
        web.evaluateJavascript("window.__slayterSaved && window.__slayterSaved(" + ok + ")", null);
    }

    private void copyTo(Uri target) {
        new Thread(() -> {
            boolean ok = false;
            try (InputStream in = new FileInputStream(pending);
                 OutputStream out = getContentResolver().openOutputStream(target, "wt")) {
                byte[] buffer = new byte[65536];
                for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
                ok = true;
            } catch (IOException | RuntimeException e) {
                ok = false;
            }
            boolean done = ok;
            runOnUiThread(() -> saved(done));
        }).start();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request == PICK && picking != null) {
            Uri[] picked = null;
            if (result == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    picked = new Uri[data.getClipData().getItemCount()];
                    for (int i = 0; i < picked.length; i++) picked[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    picked = new Uri[]{data.getData()};
                }
            }
            picking.onReceiveValue(picked);
            picking = null;
        } else if (request == SAVE) {
            if (result == RESULT_OK && data != null && data.getData() != null && pending != null) copyTo(data.getData());
            else saved(false);
        }
    }

    /* the page closes its dialog or goes one screen up; on the home screen the app closes */
    private void goBack() {
        if (fullscreen != null) {
            web.evaluateJavascript("document.exitFullscreen && document.exitFullscreen()", null);
            return;
        }
        web.evaluateJavascript("!!(window.slayterBack && window.slayterBack())", handled -> {
            if (!"true".equals(handled)) finish();
        });
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        goBack();
    }
}
