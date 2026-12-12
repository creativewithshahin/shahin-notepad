package com.shahin.notepad;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Gemini access with the user's own API key.
 * The key is entered by the user in the app, encrypted with an
 * AndroidKeyStore AES-GCM key, and stored only in app-private storage.
 * It is never hard-coded and never leaves the phone except in the
 * x-goog-api-key header to Google's Gemini endpoint.
 */
public final class Gemini {
    public static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";
    /** Models offered in the settings dropdown (exact API model IDs). */
    public static final String[] KNOWN_MODELS = {
            "gemini-3.5-flash-lite",
            "gemini-3.8-flash",
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
    };
    private static final String PREF_KEY_ENC = "gemini_key_enc";
    private static final String PREF_MODEL = "gemini_model";
    private static final String KEY_ALIAS = "shahin_notepad_gemini_key";

    private Gemini() {}

    public static class GeminiException extends Exception {
        public GeminiException(String message) { super(message); }
    }

    // ------------------------------------------------------------ key store
    public static boolean hasKey(Context c) {
        String k = apiKey(c);
        return k != null && !k.trim().isEmpty();
    }

    /**
     * Normalise anything the user types/pastes into an exact Gemini model ID:
     * "Gemini 3.5 Flash Lite" -> "gemini-3.5-flash-lite",
     * "models/Gemini_3.8_Flash" -> "gemini-3.8-flash".
     */
    public static String normalizeModel(String raw) {
        if (raw == null) return DEFAULT_MODEL;
        String m = raw.trim().toLowerCase(java.util.Locale.ROOT);
        if (m.startsWith("models/")) m = m.substring("models/".length()).trim();
        if (m.endsWith(":generatecontent")) {
            m = m.substring(0, m.length() - ":generatecontent".length()).trim();
        }
        m = m.replace('_', '-').replace(' ', '-').replace('\t', '-');
        m = m.replaceAll("[^a-z0-9.-]", "");
        m = m.replaceAll("-+", "-").replaceAll("^-+|-+$", "");
        return m.isEmpty() ? DEFAULT_MODEL : m;
    }

    /** Current model ID; migrates a saved display name automatically. */
    public static String model(Context c) {
        String saved = Prefs.get(c).getString(PREF_MODEL, DEFAULT_MODEL);
        String normalized = normalizeModel(saved);
        if (saved == null || !normalized.equals(saved)) {
            Prefs.get(c).edit().putString(PREF_MODEL, normalized).apply();
        }
        return normalized;
    }

    public static void saveModel(Context c, String model) {
        Prefs.get(c).edit().putString(PREF_MODEL, normalizeModel(model)).apply();
    }

    public static void saveKey(Context c, String plain) throws Exception {
        if (plain == null || plain.trim().isEmpty()) { clearKey(c); return; }
        SecretKey key = keystoreKey();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] iv = cipher.getIV();
        byte[] enc = cipher.doFinal(plain.trim().getBytes(StandardCharsets.UTF_8));
        String stored = Base64.encodeToString(iv, Base64.NO_WRAP) + ":"
                + Base64.encodeToString(enc, Base64.NO_WRAP);
        Prefs.get(c).edit().putString(PREF_KEY_ENC, stored).apply();
    }

    public static void clearKey(Context c) {
        Prefs.get(c).edit().remove(PREF_KEY_ENC).apply();
    }

    public static String apiKey(Context c) {
        SharedPreferences p = Prefs.get(c);
        String stored = p.getString(PREF_KEY_ENC, null);
        if (stored == null || !stored.contains(":")) return null;
        try {
            String[] parts = stored.split(":", 2);
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] enc = Base64.decode(parts[1], Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, keystoreKey(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(enc), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private static SecretKey keystoreKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            return ((KeyStore.SecretKeyEntry) ks.getEntry(KEY_ALIAS, null)).getSecretKey();
        }
        KeyGenerator gen = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return gen.generateKey();
    }

    // -------------------------------------------------------------- prompts
    public static final String PROMPT_BANGLA =
            "তুমি একজন বাংলা ডিকটেশন সহকারী। এই অডিওতে বাংলায় বলা কথাগুলো হুবহু, সম্পূর্ণভাবে লিখে দাও। "
            + "বানান ঠিক করো, স্বাভাবিকভাবে দাঁড়ি, কমা ও প্রশ্নবোধক চিহ্ন বসাও, দরকার হলে অনুচ্ছেদ ভাগ করো। "
            + "নাম ও English শব্দ যেভাবে বলা হয়েছে সেভাবেই রাখো। সংক্ষেপ করো না, কিছু বাদ দিও না, "
            + "নিজের কোনো মন্তব্য যোগ করো না। শুধু চূড়ান্ত বাংলা লেখাটাই দাও।";

    public static final String PROMPT_TRANSLATE =
            "Listen to this Bangla speech and output only a complete, natural English translation "
            + "of everything said, with proper punctuation and paragraph breaks where natural. "
            + "Do not summarise, do not shorten, do not add explanations or notes. "
            + "Keep names as spoken. Output only the English text.";

    // ---------------------------------------------------------------- calls
    /** Tiny request used by the settings "test key" button. */
    public static String testKey(Context c) throws GeminiException {
        return generate(c, "Reply with exactly: OK", null);
    }

    public static String generateText(Context c, String prompt) throws GeminiException {
        return generate(c, prompt, null);
    }

    public static String generateAudio(Context c, File wav, String prompt)
            throws GeminiException {
        return generateAudio(c, wav, prompt, "audio/wav");
    }

    public static String generateAudio(Context c, File wav, String prompt, String mime)
            throws GeminiException {
        byte[] bytes;
        try (InputStream in = new FileInputStream(wav)) {
            bytes = readAll(in);
        } catch (Exception e) {
            throw new GeminiException("রেকর্ডিং ফাইল পড়া গেল না। আবার রেকর্ড করুন।");
        }
        return generate(c, prompt, Base64.encodeToString(bytes, Base64.NO_WRAP), mime);
    }

    private static String generate(Context c, String prompt, String audioBase64)
            throws GeminiException {
        return generate(c, prompt, audioBase64, "audio/wav");
    }

    private static String generate(Context c, String prompt, String audioBase64, String mime)
            throws GeminiException {
        String key = apiKey(c);
        if (key == null || key.trim().isEmpty()) {
            throw new GeminiException("Gemini API key দেওয়া নেই। Settings-এ গিয়ে key বসান।");
        }
        String model = model(c);
        HttpURLConnection conn = null;
        try {
            JSONObject part = new JSONObject().put("text", prompt);
            JSONArray parts = new JSONArray().put(part);
            if (audioBase64 != null) {
                JSONObject inline = new JSONObject()
                        .put("mimeType", mime)
                        .put("data", audioBase64);
                parts.put(new JSONObject().put("inlineData", inline));
            }
            JSONObject body = new JSONObject()
                    .put("contents", new JSONArray().put(
                            new JSONObject().put("parts", parts)))
                    .put("generationConfig", new JSONObject()
                            .put("temperature", 0.2));

            URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/"
                    + model + ":generateContent");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(180000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("x-goog-api-key", key.trim());
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = conn.getOutputStream()) {
                out.write(payload);
            }
            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? conn.getInputStream() : conn.getErrorStream();
            String response = stream == null ? "" : new String(readAll(stream),
                    StandardCharsets.UTF_8);
            if (code < 200 || code >= 300) {
                throw new GeminiException(errorMessage(code, response, model, key));
            }
            JSONObject json = new JSONObject(response);
            JSONArray candidates = json.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                throw new GeminiException("Gemini কোনো লেখা ফেরত দেয়নি। আবার চেষ্টা করুন।");
            }
            JSONObject content = candidates.getJSONObject(0).optJSONObject("content");
            JSONArray outParts = content == null ? null : content.optJSONArray("parts");
            if (outParts == null) {
                throw new GeminiException("Gemini-র উত্তর পড়া গেল না। আবার চেষ্টা করুন।");
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < outParts.length(); i++) {
                sb.append(outParts.getJSONObject(i).optString("text", ""));
            }
            String text = sb.toString().trim();
            if (text.isEmpty()) {
                throw new GeminiException("Gemini খালি উত্তর দিয়েছে। আবার চেষ্টা করুন।");
            }
            return text;
        } catch (GeminiException e) {
            throw e;
        } catch (UnknownHostException e) {
            throw new GeminiException("ইন্টারনেট সংযোগ নেই। সংযোগ ঠিক করে আবার চেষ্টা করুন।");
        } catch (SocketTimeoutException e) {
            throw new GeminiException("Gemini সাড়া দিতে দেরি করছে। আবার চেষ্টা করুন।");
        } catch (Exception e) {
            throw new GeminiException("Gemini-তে পাঠাতে সমস্যা হয়েছে: " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String errorMessage(int code, String response, String model,
                                       String apiKey) {
        String detail = "";
        String status = "";
        try {
            JSONObject err = new JSONObject(response).optJSONObject("error");
            if (err != null) {
                detail = err.optString("message", "");
                status = err.optString("status", "");
            }
        } catch (Exception ignored) {}
        if (detail.isEmpty() && response != null && !response.trim().isEmpty()) {
            // Google did not return the usual JSON shape; show a sanitised
            // snippet so the problem is diagnosable from a screenshot.
            detail = response.trim();
        }
        detail = sanitise(detail, apiKey);
        status = sanitise(status, apiKey);
        StringBuilder google = new StringBuilder();
        google.append("\nGoogle: HTTP ").append(code);
        if (!status.isEmpty()) google.append(" ").append(status);
        google.append(" (model: ").append(model).append(")");
        if (!detail.isEmpty()) google.append("\n").append(detail);
        switch (code) {
            case 400:
                return "Gemini অনুরোধটি নেয়নি (400)। API key বা model ঠিক আছে কিনা দেখুন।"
                        + google;
            case 401:
            case 403:
                return "Gemini API key ঠিক নয় বা অনুমতি নেই (" + code
                        + ")। Settings-এ গিয়ে সঠিক key বসান।" + google;
            case 404:
                return "Model পাওয়া যায়নি: " + model
                        + "। Settings-এ model ঠিক করুন।" + google;
            case 429:
                return "Gemini-র ফ্রি কোটা শেষ বা বেশি অনুরোধ হয়েছে (429)। "
                        + "কিছুক্ষণ পরে আবার চেষ্টা করুন।" + google;
            default:
                if (code >= 500) {
                    return "Gemini সার্ভারে সমস্যা (" + code + ")। পরে আবার চেষ্টা করুন।"
                            + google;
                }
                return "Gemini error " + code + "।" + google;
        }
    }

    /** Strip the API key and control characters; cap length for display. */
    private static String sanitise(String text, String apiKey) {
        if (text == null) return "";
        String out = text;
        if (apiKey != null && !apiKey.trim().isEmpty()) {
            out = out.replace(apiKey.trim(), "[key hidden]");
        }
        out = out.replaceAll("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]", " ");
        out = out.trim();
        if (out.length() > 600) out = out.substring(0, 600) + "…";
        return out;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return out.toByteArray();
    }
}
