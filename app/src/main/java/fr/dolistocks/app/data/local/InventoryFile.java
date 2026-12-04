package fr.dolistocks.app.data.local;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** File privée d'un compte. AtomicFile restaure la dernière écriture complète après interruption. */
public final class InventoryFile {
    private final AtomicFile file;

    public InventoryFile(Context context, String account) {
        String id = UUID.nameUUIDFromBytes(account.getBytes(StandardCharsets.UTF_8)).toString();
        file = new AtomicFile(new File(context.getFilesDir(), "inventaires-" + id + ".json"));
    }

    public String read() {
        try {
            return new String(file.readFully(), StandardCharsets.UTF_8);
        } catch (FileNotFoundException missing) {
            return null;
        } catch (IOException failure) {
            throw new IllegalStateException("Lecture des inventaires impossible", failure);
        }
    }

    public void write(String json) {
        FileOutputStream stream = null;
        try {
            stream = file.startWrite();
            stream.write(json.getBytes(StandardCharsets.UTF_8));
            file.finishWrite(stream);
        } catch (IOException failure) {
            file.failWrite(stream);
            throw new IllegalStateException("Écriture des inventaires impossible", failure);
        }
    }
}
