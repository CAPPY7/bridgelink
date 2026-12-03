package app.bridgelink.android;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.gson.JsonObject;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.bridgelink.android.PhoneFive.Out;

/** The shared-folder index the phone sends. The 30 s tree poll calls this same pushIndex. */
@RunWith(AndroidJUnit4.class)
public class FolderIndexEmulatorTest {
    @Test(timeout = 35_000)
    public void folderIndexWithTheNewFileLeavesWithin35Seconds() throws Exception {
        long start = System.currentTimeMillis();
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Prefs.open(context).edit().clear().commit();
        File dir = FolderPlace.defaultDir(context);
        File note = new File(dir, "round20-sync.txt");
        if (note.exists()) note.delete();
        List<String> bodies = Collections.synchronizedList(new ArrayList<>());
        Out out = new Out() {
            @Override
            public void frame(String type, JsonObject payload) {
                if ("folder_index".equals(type) && payload.has("body")) {
                    bodies.add(payload.get("body").getAsString());
                }
            }

            @Override
            public void status(String line) {
            }
        };
        PhoneFolder folder = new PhoneFolder(context, out, new PhoneFolder.Host() {
            @Override
            public boolean flag(String name) {
                return "folder".equals(name);
            }

            @Override
            public void setFlag(String name, boolean on) {
            }
        });
        folder.onLinked();
        Files.write(note.toPath(), "hello from the phone".getBytes(StandardCharsets.UTF_8));
        boolean found = false;
        while (System.currentTimeMillis() - start < 35_000) {
            synchronized (bodies) {
                for (String body : bodies) {
                    if (body.contains("round20-sync.txt")) found = true;
                }
            }
            if (found) break;
            Thread.sleep(200);
        }
        double seconds = (System.currentTimeMillis() - start) / 1000.0;
        android.util.Log.i("BridgeLink", "FOLDER_INDEX_SECONDS " + seconds);
        System.out.println("FOLDER_INDEX_SECONDS " + seconds);
        Assert.assertTrue("folder_index did not name the new file", found);
        Assert.assertTrue(System.currentTimeMillis() - start < 35_000);
        note.delete();
    }
}
