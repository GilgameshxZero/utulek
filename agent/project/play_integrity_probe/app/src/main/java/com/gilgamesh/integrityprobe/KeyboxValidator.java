package com.gilgamesh.integrityprobe;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class KeyboxValidator {
    private static final String STATUS_URL = "https://android.googleapis.com/attestation/status";

    private static final Pattern CERT_PATTERN =
            Pattern.compile("(?s)<Certificate\\b[^>]*>(.*?)</Certificate>");
    private static final Pattern KEY_PATTERN =
            Pattern.compile("(?s)<PrivateKey\\b[^>]*>(.*?)</PrivateKey>");

    public static String validate(File keyboxFile) {
        try {
            String xml = readFile(keyboxFile);
            if (xml.isEmpty()) return error("keybox file is empty");

            Matcher keyMatcher = KEY_PATTERN.matcher(xml);
            if (!keyMatcher.find()) return error("no PrivateKey element");
            String keyText = keyMatcher.group(1);
            if (!keyText.contains("BEGIN EC PRIVATE KEY") && !keyText.contains("BEGIN PRIVATE KEY")) {
                return error("PrivateKey is not a PEM EC/private key");
            }

            List<String> pemCerts = new ArrayList<>();
            Matcher m = CERT_PATTERN.matcher(xml);
            while (m.find()) {
                String body = m.group(1).trim();
                if (body.contains("BEGIN CERTIFICATE")) pemCerts.add(body);
            }
            if (pemCerts.size() < 3) return error("expected at least 3 certificates, found " + pemCerts.size());

            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            List<X509Certificate> certs = new ArrayList<>();
            for (String pem : pemCerts) {
                String normalized = normalizePem(pem);
                try (InputStream is = new ByteArrayInputStream(normalized.getBytes(StandardCharsets.US_ASCII))) {
                    certs.add((X509Certificate) cf.generateCertificate(is));
                }
            }

            for (int i = 0; i < certs.size() - 1; i++) {
                try {
                    certs.get(i).verify(certs.get(i + 1).getPublicKey());
                } catch (Exception e) {
                    return error("certificate chain signature mismatch at index " + i + ": " + e.getMessage());
                }
            }
            try {
                X509Certificate root = certs.get(certs.size() - 1);
                root.verify(root.getPublicKey());
                String rootSubject = root.getSubjectX500Principal().getName();
                if (!rootSubject.contains("Google") || !rootSubject.contains("Key Attestation")) {
                    return error("unexpected root subject: " + rootSubject);
                }
            } catch (Exception e) {
                return error("root certificate self-signature check failed: " + e.getMessage());
            }

            long now = System.currentTimeMillis();
            long minDaysLeft = Long.MAX_VALUE;
            for (int i = 0; i < certs.size(); i++) {
                X509Certificate c = certs.get(i);
                c.checkValidity(new Date(now));
                long daysLeft = (c.getNotAfter().getTime() - now) / 86400000L;
                if (daysLeft < minDaysLeft) minDaysLeft = daysLeft;
            }

            JSONObject statusJson = fetchJsonWithRetry(STATUS_URL, 3);
            JSONObject entries = statusJson.optJSONObject("entries");
            boolean revoked = false;
            for (X509Certificate c : certs) {
                String serial = c.getSerialNumber().toString(16).toUpperCase(Locale.US);
                String stripped = serial.replaceFirst("^0+", "");
                if (entries != null && (entries.has(serial) || entries.has(stripped)
                        || entries.has(serial.toLowerCase(Locale.US)))) {
                    revoked = true;
                }
            }
            if (revoked) return error("keybox certificate is revoked/suspended by Google");

            JSONObject out = new JSONObject();
            out.put("ok", true);
            out.put("cert_count", certs.size());
            out.put("min_days_left", minDaysLeft);
            out.put("leaf_serial", certs.get(0).getSerialNumber().toString(16).toUpperCase(Locale.US));
            out.put("checked_at", now);
            return out.toString();
        } catch (Throwable t) {
            return error(t.getClass().getSimpleName() + ": " + t.getMessage());
        }
    }

    private static JSONObject fetchJsonWithRetry(String url, int attempts) throws Exception {
        Exception last = null;
        for (int i = 0; i < attempts; i++) {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                conn.setRequestMethod("GET");
                int code = conn.getResponseCode();
                InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                StringBuilder sb = new StringBuilder();
                if (is != null) {
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                    }
                }
                conn.disconnect();
                if (code < 200 || code >= 300) throw new Exception("status HTTP " + code);
                return new JSONObject(sb.toString());
            } catch (Exception e) {
                last = e;
                Thread.sleep(2000);
            }
        }
        throw last != null ? last : new Exception("status fetch failed");
    }

    private static String normalizePem(String pem) {
        String[] lines = pem.trim().split("\\r?\\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line.trim()).append('\n');
        }
        return sb.toString();
    }

    private static String readFile(File f) throws Exception {
        if (!f.exists()) return "";
        StringBuilder sb = new StringBuilder();
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    private static String error(String message) {
        try {
            JSONObject out = new JSONObject();
            out.put("ok", false);
            out.put("error", message);
            return out.toString();
        } catch (Exception e) {
            return "{\"ok\":false,\"error\":\"internal error\"}";
        }
    }
}
