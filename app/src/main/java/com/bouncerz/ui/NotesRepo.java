package com.bouncerz.ui;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Notes kept in one small JSON file in the app's own storage: no account, no network. */
public final class NotesRepo {

    private static final String TAG = "EpicNotes";
    private static final String FILE_NAME = "notes.json";

    /** One note: a title, a message and when it last changed. */
    public static final class Note {
        public String id;
        public String title;
        public String body;
        public long updated;

        public Note(String id, String title, String body, long updated) {
            this.id = id;
            this.title = title == null ? "" : title;
            this.body = body == null ? "" : body;
            this.updated = updated;
        }

        /** Title for the list, falling back to the first line of the message. */
        public String displayTitle() {
            if (title != null && !title.trim().isEmpty()) {
                return title.trim();
            }
            String text = body == null ? "" : body.trim();
            int cut = text.indexOf('\n');
            if (cut > 0) {
                text = text.substring(0, cut);
            }
            text = text.trim();
            if (text.isEmpty()) {
                return "";
            }
            return text.length() > 48 ? text.substring(0, 48).trim() : text;
        }

        /** The rest of the message, without the part used as the title. */
        public String snippet() {
            String text = body == null ? "" : body.trim();
            if (text.isEmpty()) {
                return "";
            }
            if (title == null || title.trim().isEmpty()) {
                int cut = text.indexOf('\n');
                if (cut < 0) {
                    return "";
                }
                text = text.substring(cut + 1).trim();
            }
            text = text.replace('\n', ' ').trim();
            return text.length() > 120 ? text.substring(0, 120) + "\u2026" : text;
        }
    }

    private final Context context;
    private final List<Note> notes = new ArrayList<>();

    public NotesRepo(Context context) {
        this.context = context.getApplicationContext();
    }

    public List<Note> all() {
        return notes;
    }

    public Note find(String id) {
        if (id == null) {
            return null;
        }
        for (Note note : notes) {
            if (id.equals(note.id)) {
                return note;
            }
        }
        return null;
    }

    /** A fresh, unsaved note; {@link #upsert} is what actually stores it. */
    public Note create() {
        Note note = new Note(UUID.randomUUID().toString(), "", "", System.currentTimeMillis());
        notes.add(0, note);
        return note;
    }

    public void upsert(Note note) {
        note.updated = System.currentTimeMillis();
        if (find(note.id) == null) {
            notes.add(note);
        }
        sort();
        save();
    }

    public boolean delete(String id) {
        Note note = find(id);
        if (note == null) {
            return false;
        }
        notes.remove(note);
        save();
        return true;
    }

    public void load() {
        notes.clear();
        File file = new File(context.getFilesDir(), FILE_NAME);
        if (!file.exists()) {
            return;
        }
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
            StringBuilder text = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line).append('\n');
            }
            JSONArray array = new JSONArray(text.toString());
            for (int i = 0; i < array.length(); i++) {
                JSONObject json = array.optJSONObject(i);
                if (json == null) {
                    continue;
                }
                notes.add(new Note(json.optString("id"), json.optString("title"),
                        json.optString("body"), json.optLong("updated")));
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not read notes", t);
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Throwable ignored) {
                    // best effort
                }
            }
        }
        sort();
    }

    private void sort() {
        Collections.sort(notes, new Comparator<Note>() {
            @Override
            public int compare(Note a, Note b) {
                return Long.compare(b.updated, a.updated);
            }
        });
    }

    private void save() {
        JSONArray array = new JSONArray();
        for (Note note : notes) {
            JSONObject json = new JSONObject();
            try {
                json.put("id", note.id);
                json.put("title", note.title);
                json.put("body", note.body);
                json.put("updated", note.updated);
                array.put(json);
            } catch (Throwable t) {
                Log.w(TAG, "Could not encode note", t);
            }
        }
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(new File(context.getFilesDir(), FILE_NAME));
            out.write(array.toString().getBytes("UTF-8"));
            out.flush();
        } catch (Throwable t) {
            Log.w(TAG, "Could not write notes", t);
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable ignored) {
                    // best effort
                }
            }
        }
    }
}
