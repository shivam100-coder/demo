package com.shivam.tasknova;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Offline SQLite storage for TaskNova. No internet, no account — data phone par hi rehta hai. */
public class TaskStore extends SQLiteOpenHelper {

    public static final String[] CATEGORIES = {
            "Personal", "Work", "Study", "Health", "Shopping", "Finance", "Other"
    };
    public static final String[] PRIORITIES = {"Low", "Medium", "High", "Urgent"};
    public static final String[] REPEATS = {"None", "Daily", "Weekly", "Monthly"};

    public static class Task {
        public long id;
        public String title = "";
        public String notes = "";
        public String category = "Personal";
        public String subtasks = "";   // ek line me ek subtask, done = "[x] kaam"
        public String repeat = "None";
        public int priority = 1;       // 0 Low, 1 Medium, 2 High, 3 Urgent
        public long dueAt = 0;         // 0 = koi due date nahi
        public long createdAt = System.currentTimeMillis();
        public long completedAt = 0;
        public boolean done = false;
        public boolean pinned = false;

        public Task copy() {
            Task t = new Task();
            t.id = id;
            t.title = title;
            t.notes = notes;
            t.category = category;
            t.subtasks = subtasks;
            t.repeat = repeat;
            t.priority = priority;
            t.dueAt = dueAt;
            t.createdAt = createdAt;
            t.completedAt = completedAt;
            t.done = done;
            t.pinned = pinned;
            return t;
        }
    }

    public TaskStore(Context context) {
        super(context, "tasknova.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tasks (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "title TEXT NOT NULL," +
                "notes TEXT DEFAULT ''," +
                "category TEXT DEFAULT 'Personal'," +
                "subtasks TEXT DEFAULT ''," +
                "repeat TEXT DEFAULT 'None'," +
                "priority INTEGER DEFAULT 1," +
                "due_at INTEGER DEFAULT 0," +
                "created_at INTEGER DEFAULT 0," +
                "completed_at INTEGER DEFAULT 0," +
                "done INTEGER DEFAULT 0," +
                "pinned INTEGER DEFAULT 0)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Future versions ke liye migration yahan aayega.
    }

    private ContentValues values(Task t) {
        ContentValues v = new ContentValues();
        v.put("title", t.title);
        v.put("notes", t.notes);
        v.put("category", t.category);
        v.put("subtasks", t.subtasks);
        v.put("repeat", t.repeat);
        v.put("priority", t.priority);
        v.put("due_at", t.dueAt);
        v.put("created_at", t.createdAt);
        v.put("completed_at", t.completedAt);
        v.put("done", t.done ? 1 : 0);
        v.put("pinned", t.pinned ? 1 : 0);
        return v;
    }

    public long add(Task t) {
        SQLiteDatabase db = getWritableDatabase();
        t.id = db.insert("tasks", null, values(t));
        return t.id;
    }

    public void update(Task t) {
        getWritableDatabase().update("tasks", values(t), "id=?",
                new String[]{String.valueOf(t.id)});
    }

    public void delete(long id) {
        getWritableDatabase().delete("tasks", "id=?", new String[]{String.valueOf(id)});
    }

    public int count() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM tasks", null);
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }

    public List<Task> getAll() {
        List<Task> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("tasks", null, null, null, null, null,
                "pinned DESC, done ASC, created_at DESC");
        while (c.moveToNext()) {
            Task t = new Task();
            t.id = c.getLong(c.getColumnIndexOrThrow("id"));
            t.title = c.getString(c.getColumnIndexOrThrow("title"));
            t.notes = c.getString(c.getColumnIndexOrThrow("notes"));
            t.category = c.getString(c.getColumnIndexOrThrow("category"));
            t.subtasks = c.getString(c.getColumnIndexOrThrow("subtasks"));
            t.repeat = c.getString(c.getColumnIndexOrThrow("repeat"));
            t.priority = c.getInt(c.getColumnIndexOrThrow("priority"));
            t.dueAt = c.getLong(c.getColumnIndexOrThrow("due_at"));
            t.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
            t.completedAt = c.getLong(c.getColumnIndexOrThrow("completed_at"));
            t.done = c.getInt(c.getColumnIndexOrThrow("done")) == 1;
            t.pinned = c.getInt(c.getColumnIndexOrThrow("pinned")) == 1;
            if (t.notes == null) t.notes = "";
            if (t.category == null) t.category = "Personal";
            if (t.subtasks == null) t.subtasks = "";
            if (t.repeat == null) t.repeat = "None";
            out.add(t);
        }
        c.close();
        return out;
    }

    /** Poora backup ek JSON string me — share/copy karke kahin bhi save kar sakte ho. */
    public String exportJson() {
        try {
            JSONArray arr = new JSONArray();
            for (Task t : getAll()) {
                JSONObject o = new JSONObject();
                o.put("title", t.title);
                o.put("notes", t.notes);
                o.put("category", t.category);
                o.put("subtasks", t.subtasks);
                o.put("repeat", t.repeat);
                o.put("priority", t.priority);
                o.put("dueAt", t.dueAt);
                o.put("createdAt", t.createdAt);
                o.put("completedAt", t.completedAt);
                o.put("done", t.done);
                o.put("pinned", t.pinned);
                arr.put(o);
            }
            JSONObject root = new JSONObject();
            root.put("app", "TaskNova");
            root.put("version", 1);
            root.put("tasks", arr);
            return root.toString(2);
        } catch (JSONException e) {
            return "{}";
        }
    }

    /** Backup JSON se tasks wapas lao. Kitne tasks import hue, wo return hota hai. */
    public int importJson(String json) throws JSONException {
        JSONObject root = new JSONObject(json.trim());
        JSONArray arr = root.optJSONArray("tasks");
        if (arr == null) arr = new JSONArray(json.trim());
        int imported = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String title = o.optString("title", "").trim();
            if (title.isEmpty()) continue;
            Task t = new Task();
            t.title = title;
            t.notes = o.optString("notes", "");
            t.category = o.optString("category", "Personal");
            t.subtasks = o.optString("subtasks", "");
            t.repeat = o.optString("repeat", "None");
            t.priority = o.optInt("priority", 1);
            t.dueAt = o.optLong("dueAt", 0);
            t.createdAt = o.optLong("createdAt", System.currentTimeMillis());
            t.completedAt = o.optLong("completedAt", 0);
            t.done = o.optBoolean("done", false);
            t.pinned = o.optBoolean("pinned", false);
            add(t);
            imported++;
        }
        return imported;
    }
}
