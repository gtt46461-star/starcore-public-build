package org.starcore.testreader;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import org.json.JSONObject;

/** Emulator-only receiver: exercise the URI permission granted to an unrelated application UID. */
public final class ReadReport extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        final Intent intent = getIntent();
        new Thread(() -> {
            try {
                Uri uri = null;
                if (Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())) {
                    java.util.ArrayList<Uri> streams = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                    if (streams != null && streams.size() == 1) uri = streams.get(0);
                } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
                    uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                }
                if (uri == null
                        || !"com.starcore.research.r13.diagnostic.reports".equals(uri.getAuthority())) {
                    throw new IllegalArgumentException("Expected STARCORE shared report");
                }
                MessageDigest hash = MessageDigest.getInstance("SHA-256");
                long size = 0;
                try (InputStream input = getContentResolver().openInputStream(uri)) {
                    byte[] block = new byte[65536];
                    int read;
                    while ((read = input.read(block)) != -1) {
                        size += read;
                        hash.update(block, 0, read);
                    }
                }
                StringBuilder hex = new StringBuilder();
                for (byte b : hash.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", b));
                JSONObject result = new JSONObject().put("uri", uri.toString()).put("bytes", size)
                        .put("action", intent.getAction()).put("sha256", hex.toString()).put("uid", android.os.Process.myUid());
                AtomicFile file = new AtomicFile(new File(getFilesDir(),"readback.json"));
                FileOutputStream out = file.startWrite();
                try {
                    out.write(result.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    file.finishWrite(out);
                } catch (Exception error) {
                    file.failWrite(out);
                    throw error;
                }
            } catch (Exception error) {
                android.util.Log.e("StarcoreTestReader", "Shared stream read failed", error);
            } finally {
                runOnUiThread(this::finish);
            }
        }, "read-shared-zip").start();
    }
}
