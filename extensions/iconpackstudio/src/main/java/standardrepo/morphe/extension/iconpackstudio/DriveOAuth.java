package standardrepo.morphe.extension.iconpackstudio;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * Browser OAuth replacement for IPS' Google Play Services AuthorizationClient call.
 *
 * The stock flow asks GMS for a drive.appdata token, which validates the calling package's
 * signing certificate against the OAuth client registered in the app's Cloud project. A patched,
 * re-signed APK therefore returns no access token even after an account is picked: the selection
 * window closes and Cloud Sync stays off (gdrive_access_token never written).
 *
 * This helper performs RFC 8252 loopback OAuth directly instead of trusting GMS:
 *   - cached unexpired access token -> success immediately
 *   - expired token + refresh token -> silent HTTPS refresh
 *   - otherwise open Google sign-in in the system browser, catch the redirect on a localhost
 *     ServerSocket, exchange the code at oauth2.googleapis.com/token.
 * It reuses rclone's public installed-app client (verified for drive.appdata), so no extra app is
 * required. Results are delivered to the app's obfuscated callback via reflection:
 * s31(token) = success, q31(message, exception) = failure.
 */
public final class DriveOAuth {
    private static final String TAG = "IPSDriveOAuth";

    // Callbacks waiting on the single active browser flow; a second tap must not open two tabs.
    private static final java.util.List<Object> PENDING =
            java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    // Keys shared with the app; gdrive_access_token/DRIVE_SYNC_EMAIL are its own preference names.
    private static final String PREF_TOKEN = "gdrive_access_token";
    private static final String PREF_REFRESH = "ips_oauth_refresh";
    private static final String PREF_EXPIRY = "ips_oauth_expiry_ms";
    private static final String PREF_EMAIL = "DRIVE_SYNC_EMAIL";

    private static final String CLIENT_ID = "202264815644.apps.googleusercontent.com";
    private static final String CLIENT_SECRET = "X4Z3ca8xfWDb1Voo-F9a7ZxJ";
    private static final String SCOPE =
            "openid https://www.googleapis.com/auth/userinfo.email "
                    + "https://www.googleapis.com/auth/drive.appdata";
    private static final String AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private static final String USERINFO_ENDPOINT = "https://www.googleapis.com/oauth2/v2/userinfo";

    private static final int LOOPBACK_TIMEOUT_MS = 300_000;
    private static final long EXPIRY_SKEW_MS = 60_000L;

    private DriveOAuth() {}

    /** Entry point injected over drive.a.j(Lgo1;Landroid/content/Context;)V. */
    public static void authorize(Object callback, Context context) {
        SharedPreferences prefs = prefs(context);
        String token = prefs.getString(PREF_TOKEN, null);
        long expiry = prefs.getLong(PREF_EXPIRY, 0L);
        Log.i(TAG, "authorize cb=" + (callback == null ? "null" : callback.getClass().getName())
                + " ctx=" + context.getClass().getSimpleName()
                + " cachedToken=" + (token != null && !token.isEmpty())
                + " expired=" + (System.currentTimeMillis() >= expiry - EXPIRY_SKEW_MS));

        if (token != null && !token.isEmpty()
                && System.currentTimeMillis() < expiry - EXPIRY_SKEW_MS) {
            Log.i(TAG, "cache hit, delivering token");
            writeAppToken(context, token);
            refreshUi(context);
            deliverSuccess(callback, context, token);
            return;
        }

        // Only honour a stored refresh token while an access token is still present: the app's
        // sign-out path deletes gdrive_access_token but knows nothing about our extra keys.
        String refresh = prefs.getString(PREF_REFRESH, null);
        if (token != null && !token.isEmpty() && refresh != null && !refresh.isEmpty()) {
            Log.i(TAG, "silent refresh start");
            register(callback);
            Thread worker = new Thread(() -> silentRefresh(prefs, context, refresh),
                    "ips-drive-refresh");
            worker.setDaemon(true);
            worker.start();
            return;
        }

        Activity activity = findActivity(context);
        if (activity == null) {
            // Startup auto-auth runs with the Application context; never pop a browser there.
            Log.w(TAG, "no activity for sign-in, reporting failure");
            deliverFailure(new Object[]{callback}, "Sign in required", null);
            return;
        }
        Log.i(TAG, "starting loopback browser OAuth");
        runOnMain(() -> {
            boolean first = register(callback);
            if (!first) {
                Log.i(TAG, "browser flow already open, callback queued");
                return;
            }
            startBrowserFlow(activity, prefs);
        });
    }

    /** Adds a waiter; returns true when it is the only one (i.e. the caller must open the tab). */
    private static boolean register(Object callback) {
        synchronized (PENDING) {
            for (Object pending : PENDING) {
                if (pending == callback) return false;
            }
            PENDING.add(callback);
            return PENDING.size() == 1;
        }
    }

    private static void clearPending() {
        synchronized (PENDING) { PENDING.clear(); }
    }

    private static Object[] takeWaiters() {
        synchronized (PENDING) {
            Object[] copy = PENDING.toArray();
            PENDING.clear();
            return copy;
        }
    }

    private static void startBrowserFlow(Activity activity, SharedPreferences prefs) {
        ServerSocket server;
        try {
            server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        } catch (IOException e) {
            deliverFailure(takeWaiters(), "Cannot open loopback socket", e);
            return;
        }
        int port = server.getLocalPort();
        String redirectUri = "http://127.0.0.1:" + port + "/";
        String state = randomToken(16);
        String verifier = randomToken(32);
        String challenge = sha256Base64Url(verifier);

        Thread listener = new Thread(
                () -> awaitRedirect(server, redirectUri, state, verifier, prefs,
                        activity.getApplicationContext()),
                "ips-drive-oauth");
        listener.setDaemon(true);
        listener.start();

        String url = AUTH_ENDPOINT
                + "?client_id=" + enc(CLIENT_ID)
                + "&redirect_uri=" + enc(redirectUri)
                + "&response_type=code"
                + "&scope=" + enc(SCOPE)
                + "&access_type=offline"
                + "&prompt=consent"
                + "&include_granted_scopes=true"
                + "&state=" + enc(state)
                + "&code_challenge=" + enc(challenge)
                + "&code_challenge_method=S256";

        Log.i(TAG, "loopback port=" + port + " state=" + state);
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            activity.startActivity(intent);
        } catch (Throwable t) {
            closeQuietly(server);
            deliverFailure(takeWaiters(), "No browser available for Google sign-in", asException(t));
        }
    }

    private static void awaitRedirect(ServerSocket server, String redirectUri, String state,
                                      String verifier, SharedPreferences prefs,
                                      Context appContext) {
        try {
            server.setSoTimeout(LOOPBACK_TIMEOUT_MS);
            Socket socket = server.accept();
            socket.setSoTimeout(15_000);
            InputStream in = socket.getInputStream();
            String requestLine = readRequestLine(in);
            Uri uri = Uri.parse("http://localhost" + pathOf(requestLine));
            String code = uri.getQueryParameter("code");
            String gotState = uri.getQueryParameter("state");

            if (gotState != null && !gotState.equals(state)) {
                respond(socket, "Sign-in state mismatch. Return to the app and try again.");
                deliverFailure(takeWaiters(), "OAuth state mismatch", null);
                return;
            }
            if (code == null || code.isEmpty()) {
                respond(socket, "No authorization code received. Return to the app and retry.");
                deliverFailure(takeWaiters(), "Authorization cancelled", null);
                return;
            }

            String token;
            try {
                token = exchangeCode(code, redirectUri, verifier, prefs);
            } catch (Throwable t) {
                Log.w(TAG, "Code exchange failed: " + t);
                respond(socket, "<h2>Sign-in failed</h2><p>" + htmlEscape(String.valueOf(
                        t.getMessage())) + "</p><p>Return to Icon Pack Studio and retry.</p>");
                deliverFailure(takeWaiters(), "Authorization failed: " + t.getMessage(),
                        asException(t));
                return;
            }
            respond(socket, "<h2>Signed in</h2><p>You can close this tab and return to "
                    + "Icon Pack Studio.</p>");
            refreshUi(appContext);
            deliverSuccess(takeWaiters(), appContext, token);
        } catch (SocketTimeoutException e) {
            deliverFailure(takeWaiters(), "Google sign-in timed out", e);
        } catch (Throwable t) {
            Log.w(TAG, "Loopback OAuth failed: " + t);
            deliverFailure(takeWaiters(), "Authorization failed: " + t.getMessage(),
                    asException(t));
        } finally {
            closeQuietly(server);
        }
    }

    private static String exchangeCode(String code, String redirectUri, String verifier,
                                       SharedPreferences prefs) throws IOException {
        JSONObject json = postForm(TOKEN_ENDPOINT,
                "client_id=" + enc(CLIENT_ID)
                        + "&client_secret=" + enc(CLIENT_SECRET)
                        + "&code=" + enc(code)
                        + "&grant_type=authorization_code"
                        + "&redirect_uri=" + enc(redirectUri)
                        + "&code_verifier=" + enc(verifier));
        storeToken(prefs, json);
        String token = prefs.getString(PREF_TOKEN, null);
        fetchEmail(prefs, token);
        return token;
    }

    private static void silentRefresh(SharedPreferences prefs, Context context, String refresh) {
        try {
            JSONObject json = postForm(TOKEN_ENDPOINT,
                    "client_id=" + enc(CLIENT_ID)
                            + "&client_secret=" + enc(CLIENT_SECRET)
                            + "&refresh_token=" + enc(refresh)
                            + "&grant_type=refresh_token");
            storeToken(prefs, json);
            String token = prefs.getString(PREF_TOKEN, null);
            if (token == null || token.isEmpty()) {
                throw new IOException("Refresh returned no access token");
            }
            refreshUi(context);
            deliverSuccess(takeWaiters(), context, token);
        } catch (Throwable t) {
            Log.w(TAG, "Silent refresh failed: " + t);
            boolean revoked = isInvalidGrant(t);
            if (revoked) {
                // Dead grant: force a fresh consent instead of retrying the same refresh token.
                prefs.edit().remove(PREF_TOKEN).apply();
                Activity activity = findActivity(context);
                if (activity != null) {
                    runOnMain(() -> startBrowserFlow(activity, prefs));
                    return;
                }
            }
            deliverFailure(takeWaiters(), "Google sign-in expired", asException(t));
        }
    }

    private static void storeToken(SharedPreferences prefs, JSONObject json)
            throws IOException {
        String access = json.optString("access_token", "");
        if (access.isEmpty()) {
            throw new IOException(json.optString("error_description",
                    json.optString("error", "No access token")));
        }
        long expiresIn = json.optLong("expires_in", 3600L);
        SharedPreferences.Editor editor = prefs.edit()
                .putString(PREF_TOKEN, access)
                .putLong(PREF_EXPIRY, System.currentTimeMillis() + expiresIn * 1000L);
        String refresh = json.optString("refresh_token", "");
        if (!refresh.isEmpty()) {
            // Refresh grants usually omit the token; keep the stored one in that case.
            editor.putString(PREF_REFRESH, refresh);
        }
        editor.commit();
    }

    private static void fetchEmail(SharedPreferences prefs, String accessToken) {
        if (accessToken == null || accessToken.isEmpty()) return;
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(USERINFO_ENDPOINT).openConnection();
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(15_000);
            conn.setRequestProperty("Authorization", "Bearer " + accessToken);
            if (conn.getResponseCode() != 200) return;
            JSONObject json = new JSONObject(readAll(conn.getInputStream()));
            String email = json.optString("email", "");
            if (!email.isEmpty()) {
                prefs.edit().putString(PREF_EMAIL, email).commit();
            }
        } catch (Throwable t) {
            Log.w(TAG, "userinfo lookup failed: " + t);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static JSONObject postForm(String endpoint, String body)
            throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setConnectTimeout(15_000);
            conn.setReadTimeout(25_000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type",
                    "application/x-www-form-urlencoded; charset=UTF-8");
            byte[] bytes = body.getBytes("UTF-8");
            conn.setFixedLengthStreamingMode(bytes.length);
            OutputStream out = conn.getOutputStream();
            try {
                out.write(bytes);
            } finally {
                out.close();
            }
            int status = conn.getResponseCode();
            InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = readAll(stream);
            JSONObject json = new JSONObject(text.isEmpty() ? "{}" : text);
            if (status != 200 || !json.has("access_token")) {
                throw new OAuthException(status, json.optString("error", ""),
                        json.optString("error_description", text));
            }
            return json;
        } catch (org.json.JSONException e) {
            throw new IOException("Bad token response: " + e.getMessage(), e);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static boolean isInvalidGrant(Throwable t) {
        Throwable cur = t;
        while (cur != null) {
            if (cur instanceof OAuthException && "invalid_grant".equals(((OAuthException) cur).code)) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    // ---- result delivery into the app's obfuscated callback types -------------------------

    private static void deliverSuccess(Object callback, Context context, String token) {
        deliverSuccess(new Object[]{callback}, context, token);
    }

    private static void deliverSuccess(Object[] callbacks, Context context, String token) {
        runOnMain(() -> {
            try {
                Object result = Class.forName("s31")
                        .getConstructor(String.class)
                        .newInstance(token);
                Log.i(TAG, "deliver success s31 len=" + (token == null ? 0 : token.length())
                        + " waiters=" + callbacks.length);
                for (Object callback : callbacks) invokeCallback(callback, result);
            } catch (Throwable t) {
                Log.w(TAG, "Could not construct s31: " + t);
            }
            if (context != null) refreshUi(context);
        });
    }

    private static void deliverFailure(Object[] callbacks, String message, Exception exception) {
        runOnMain(() -> {
            try {
                Object result = Class.forName("q31")
                        .getConstructor(String.class, Exception.class)
                        .newInstance(message, exception == null ? new RuntimeException(message) : exception);
                Log.i(TAG, "deliver failure q31: " + message + " waiters=" + callbacks.length);
                for (Object callback : callbacks) invokeCallback(callback, result);
            } catch (Throwable t) {
                Log.w(TAG, "Could not construct q31: " + t);
            }
        });
    }

    private static void invokeCallback(Object callback, Object result) {
        if (callback == null) {
            Log.w(TAG, "no callback to invoke");
            return;
        }
        for (Method method : callback.getClass().getDeclaredMethods()) {
            if (!"invoke".equals(method.getName()) || method.getParameterTypes().length != 1) {
                continue;
            }
            try {
                method.setAccessible(true);
                method.invoke(callback, result);
                Log.i(TAG, "callback invoked on " + callback.getClass().getName());
                return;
            } catch (Throwable t) {
                Log.w(TAG, "Callback invoke failed: " + t);
            }
        }
        Log.w(TAG, "no invoke(Object) found on " + callback.getClass().getName()
                + " methods=" + java.util.Arrays.toString(callback.getClass().getDeclaredMethods()));
    }

    /** drive.a.k(context,token) writes the app's own gdrive_access_token preference. */
    private static void writeAppToken(Context context, String token) {
        try {
            Class.forName("ginlemon.flower.googleDriveSdk.drive.a")
                    .getMethod("k", Context.class, String.class)
                    .invoke(null, context, token);
        } catch (Throwable t) {
            Log.w(TAG, "writeAppToken failed: " + t);
        }
    }

    /** drive.a.h(context) recomputes the Cloud Sync flow; call it after writing prefs. */
    private static void refreshUi(Context context) {
        try {
            Class.forName("ginlemon.flower.googleDriveSdk.drive.a")
                    .getMethod("h", Context.class)
                    .invoke(null, context);
        } catch (Throwable t) {
            Log.w(TAG, "refreshUi failed: " + t);
        }
    }

    // ---- helpers --------------------------------------------------------------------------

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(context.getPackageName(), Context.MODE_PRIVATE);
    }

    private static Activity findActivity(Context context) {
        Context cur = context;
        for (int i = 0; i < 20 && cur != null; i++) {
            if (cur instanceof Activity) return (Activity) cur;
            if (!(cur instanceof ContextWrapper)) break;
            cur = ((ContextWrapper) cur).getBaseContext();
        }
        return null;
    }

    private static void runOnMain(Runnable action) {
        Handler handler = new Handler(Looper.getMainLooper());
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            handler.post(action);
        }
    }

    private static String readRequestLine(InputStream in) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        String line = reader.readLine();
        return line == null ? "" : line;
    }

    private static String pathOf(String requestLine) {
        // GET /?code=...&state=... HTTP/1.1
        int firstSpace = requestLine.indexOf(' ');
        if (firstSpace < 0) return "/";
        int secondSpace = requestLine.indexOf(' ', firstSpace + 1);
        return secondSpace > firstSpace
                ? requestLine.substring(firstSpace + 1, secondSpace)
                : requestLine.substring(firstSpace + 1);
    }

    private static void respond(Socket socket, String message) {
        try {
            OutputStream out = socket.getOutputStream();
            byte[] body = ("<html><head><meta name='viewport' content='width=device-width'>"
                    + "<style>body{font-family:sans-serif;padding:2em;text-align:center}"
                    + "</style></head><body>" + message + "</body></html>").getBytes("UTF-8");
            String head = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n"
                    + "Content-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
            out.write(head.getBytes("UTF-8"));
            out.write(body);
            out.flush();
        } catch (Throwable t) {
            Log.w(TAG, "respond failed: " + t);
        }
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        StringBuilder sb = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        char[] buf = new char[4096];
        int n;
        while ((n = reader.read(buf)) > 0) sb.append(buf, 0, n);
        return sb.toString();
    }

    private static String enc(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String htmlEscape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String randomToken(int bytes) {
        byte[] data = new byte[bytes];
        new SecureRandom().nextBytes(data);
        return Base64.encodeToString(data,
                Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    private static String sha256Base64Url(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes("UTF-8"));
            return Base64.encodeToString(hash,
                    Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    private static Exception asException(Throwable t) {
        return t instanceof Exception ? (Exception) t : new RuntimeException(t);
    }

    private static void closeQuietly(ServerSocket server) {
        try { server.close(); } catch (IOException ignored) {}
    }

    private static final class OAuthException extends IOException {
        final int status;
        final String code;

        OAuthException(int status, String code, String description) {
            super(status + " " + code + ": " + description);
            this.status = status;
            this.code = code;
        }
    }
}
