package ir.pxcommunity.scaniadtc;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import androidx.core.content.FileProvider;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

@CapacitorPlugin(name = "ScaniaDevice")
public class ScaniaDevice extends Plugin {
    private static final String KEY = "scaniadtc.session.v1";
    private static final String RELEASE_ROOT = "https://github.com/ImSoheilPx/scaniadtc-app/releases/download/";
    private static final int APK_LIMIT = 120 * 1024 * 1024;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean updating = new AtomicBoolean(false);

    private SharedPreferences storage() {
        return getContext().getSharedPreferences("private_session", Context.MODE_PRIVATE);
    }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey existing = (SecretKey) store.getKey(KEY, null);
        if (existing != null) return existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build());
        return generator.generateKey();
    }

    @PluginMethod
    public void saveSession(PluginCall call) {
        String value = call.getString("value", "");
        if (value.length() > 8192) {
            call.reject("Session too large");
            return;
        }
        try {
            SharedPreferences.Editor editor = storage().edit();
            if (value.isEmpty()) {
                editor.remove("session");
            } else {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, key());
                byte[] encrypted = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
                editor.putString("session", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)
                    + "." + Base64.encodeToString(encrypted, Base64.NO_WRAP));
            }
            if (!editor.commit()) throw new IllegalStateException("Session write failed");
            call.resolve();
        } catch (Exception error) {
            call.reject("Could not save session", error);
        }
    }

    @PluginMethod
    public void readSession(PluginCall call) {
        String saved = storage().getString("session", "");
        String value = "";
        try {
            if (!saved.isEmpty()) {
                String[] parts = saved.split("\\.", 2);
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128,
                    Base64.decode(parts[0], Base64.NO_WRAP)));
                value = new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
            }
        } catch (Exception error) {
            storage().edit().remove("session").apply();
        }
        JSObject result = new JSObject();
        result.put("value", value);
        call.resolve(result);
    }

    private long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? info.getLongVersionCode() : info.versionCode;
    }

    @PluginMethod
    public void appInfo(PluginCall call) {
        try {
            PackageInfo app = getContext().getPackageManager().getPackageInfo(getContext().getPackageName(), 0);
            JSObject result = new JSObject();
            result.put("versionName", app.versionName);
            result.put("versionCode", versionCode(app));
            call.resolve(result);
        } catch (PackageManager.NameNotFoundException error) {
            call.reject("Could not read app version", error);
        }
    }

    @PluginMethod
    public void installUpdate(PluginCall call) {
        String url = call.getString("url", "");
        String sha = call.getString("sha", "");
        String version = call.getString("version", "");
        Integer targetCode = call.getInt("versionCode");
        Integer size = call.getInt("size");
        if (!version.matches("v[0-9]+\\.[0-9]+\\.[0-9]+")
            || !url.equals(RELEASE_ROOT + version + "/scaniadtc-" + version + ".apk")
            || !sha.matches("[a-f0-9]{64}") || size == null || size < 1 || size > APK_LIMIT
            || targetCode == null || targetCode <= 0) {
            call.reject("Invalid release metadata");
            return;
        }
        if (!getContext().getPackageManager().canRequestPackageInstalls()) {
            getActivity().runOnUiThread(() -> {
                try {
                    Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getContext().getPackageName()));
                    getActivity().startActivity(settings);
                    result(call, "permission");
                } catch (Exception error) {
                    call.reject("Could not open installer settings", error);
                }
            });
            return;
        }
        if (!updating.compareAndSet(false, true)) {
            call.reject("An update is in progress");
            return;
        }
        worker.submit(() -> {
            File directory = new File(getContext().getCacheDir(), "updates");
            File apk = new File(directory, "scaniadtc.apk");
            try {
                if (!directory.exists() && !directory.mkdirs()) throw new IllegalStateException("Could not create update directory");
                download(new URL(url), apk, sha, size);
                verifyPackage(apk, targetCode);
                getActivity().runOnUiThread(() -> {
                    try {
                        Uri content = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", apk);
                        Intent install = new Intent(Intent.ACTION_VIEW);
                        install.setDataAndType(content, "application/vnd.android.package-archive");
                        install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        getActivity().startActivity(install);
                        result(call, "installer");
                    } catch (Exception error) {
                        call.reject("Could not open installer", error);
                    } finally {
                        updating.set(false);
                    }
                });
            } catch (Exception error) {
                apk.delete();
                updating.set(false);
                call.reject("Could not verify or install update", error);
            }
        });
    }

    private void result(PluginCall call, String state) {
        JSObject response = new JSObject();
        response.put("state", state);
        call.resolve(response);
    }

    private boolean trustedDownload(URL url) {
        String host = url.getHost().toLowerCase(Locale.ROOT);
        if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null
            || (url.getPort() != -1 && url.getPort() != 443)) return false;
        return host.equals("github.com") || host.equals("release-assets.githubusercontent.com")
            || host.equals("objects.githubusercontent.com");
    }

    private void download(URL start, File apk, String sha, int size) throws Exception {
        URL url = start;
        for (int attempt = 0; attempt < 6; attempt++) {
            if (!trustedDownload(url)) throw new IllegalArgumentException("Untrusted update host");
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            try {
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("Accept-Encoding", "identity");
                int status = connection.getResponseCode();
                if (status >= 300 && status < 400) {
                    String location = connection.getHeaderField("Location");
                    if (location == null) throw new IllegalStateException("Missing download redirect");
                    url = new URL(url, location);
                    continue;
                }
                if (status != 200) throw new IllegalStateException("Download returned " + status);
                long declared = connection.getContentLengthLong();
                if (declared != -1 && declared != size) throw new IllegalStateException("Unexpected file size");
                copyAndCheck(connection, apk, sha, size);
                return;
            } finally {
                connection.disconnect();
            }
        }
        throw new IllegalStateException("Too many download redirects");
    }

    private void copyAndCheck(HttpURLConnection connection, File apk, String sha, int size) throws Exception {
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        long count = 0;
        int previous = -1;
        try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(apk)) {
            byte[] buffer = new byte[32768];
            long deadline = android.os.SystemClock.elapsedRealtime() + 300000L;
            for (int length; (length = input.read(buffer)) != -1;) {
                count += length;
                if (count > size || android.os.SystemClock.elapsedRealtime() > deadline) {
                    throw new IllegalStateException("Download limit exceeded");
                }
                hash.update(buffer, 0, length);
                output.write(buffer, 0, length);
                int progress = (int) (count * 100L / size);
                if (previous != progress) {
                    JSObject event = new JSObject();
                    event.put("percent", progress);
                    notifyListeners("apkProgress", event);
                    previous = progress;
                }
            }
        }
        StringBuilder actual = new StringBuilder(64);
        for (byte value : hash.digest()) actual.append(String.format(Locale.ROOT, "%02x", value & 0xff));
        if (count != size || !sha.contentEquals(actual)) throw new IllegalStateException("Update integrity check failed");
    }

    private Signature[] signatures(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners();
        }
        return info.signatures;
    }

    private void verifyPackage(File apk, int targetCode) throws Exception {
        PackageManager manager = getContext().getPackageManager();
        String packageName = getContext().getPackageName();
        int flags = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
            ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageInfo installed = manager.getPackageInfo(packageName, flags);
        PackageInfo candidate = manager.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        if (candidate == null || !packageName.equals(candidate.packageName)
            || versionCode(candidate) != targetCode || versionCode(candidate) <= versionCode(installed)) {
            throw new IllegalArgumentException("Update package does not match");
        }
        Signature[] expected = signatures(installed);
        Signature[] found = signatures(candidate);
        if (expected == null || expected.length == 0 || !Arrays.equals(expected, found)) {
            throw new IllegalArgumentException("Update signing certificate does not match");
        }
    }
}
