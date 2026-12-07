package standardrepo.morphe.extension.wsj;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Fetches a short-lived guest JWT from the paywall decision endpoint for a permanently-free
 * WSJ article and caches it in memory. The gateway only enforces JWT/content-id scoping on
 * Apollo auto-persisted-query GETs; with APQ disabled (POST document bodies) any valid temp
 * token unlocks every ArticleContent response.
 */
public final class CpToken {
    private static final long TTL_MS = 180000L;
    private static final long RETRY_MS = 15000L;
    private static String sJwt;
    private static long sAt;

    private CpToken() {}

    /** Header-count summary for the interceptor's debug log; never prints values. */
    public static String dump(java.util.List<?> headers) {
        return "n=" + (headers == null ? 0 : headers.size());
    }

    public static synchronized String get() {
        long now = System.currentTimeMillis();
        if (sJwt != null && !sJwt.isEmpty() && now - sAt < TTL_MS) return sJwt;

        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(
                    "https://pub-clientprod-content-access.vir.onservo.com/client/mobile/paywall").openConnection();
            c.setConnectTimeout(2500);
            c.setReadTimeout(3500);
            c.setDoOutput(true);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("User-Agent", "WSJ/15.14.0.44975 Android/36");

            String body = "{\"url\":\"https://www.wsj.com/opinion/santas-got-a-brand-new-labubu-65a31794\","
                    + "\"content\":{\"id\":\"SB12235076071078073574604593606383028878110\",\"idType\":\"ARTICLE\"},"
                    + "\"jwt\":\"\",\"appHints\":{\"isFormerSub\":false}}";
            byte[] req = body.getBytes("UTF-8");
            c.setFixedLengthStreamingMode(req.length);
            OutputStream os = c.getOutputStream();
            os.write(req);
            os.close();

            if (c.getResponseCode() == 200) {
                BufferedReader br = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                for (String line; (line = br.readLine()) != null; ) sb.append(line);
                br.close();
                String jwt = new JSONObject(sb.toString()).optString("jwt", "").trim();
                if (!jwt.isEmpty()) {
                    sJwt = jwt;
                    sAt = now;
                    return jwt;
                }
            }
        } catch (Throwable ignored) {
            // Fall through to the anonymous request rather than failing the article load.
        } finally {
            if (c != null) c.disconnect();
        }

        sJwt = "";
        sAt = System.currentTimeMillis() - TTL_MS + RETRY_MS;  // negative-cache failures briefly
        return "";
    }
}
