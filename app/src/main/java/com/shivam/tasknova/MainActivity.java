package com.shivam.tasknova;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TaskNova — advanced, powerful, 100% offline todo app.
 * Quick-add Hinglish parsing, reminders, repeat tasks, subtasks, pin, search,
 * filters, stats + streak, focus timer, voice input, backup export/import,
 * dark/light theme aur home-screen widget. Koi internet permission nahi.
 */
public class MainActivity extends Activity {

    private TaskStore store;
    private SharedPreferences prefs;
    private List<TaskStore.Task> tasks = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String filter = "All";
    private String categoryFilter = "All";
    private String searchQuery = "";
    private int sortMode = 0; // 0 Smart, 1 Due date, 2 Priority, 3 Newest
    private boolean dark = true;

    // Theme colors
    private int bg, surface, card, inputBg, textCol, muted, accent;

    private LinearLayout statsBox, filterBox, categoryBox, taskBox, undoBox;
    private EditText quickEdit;
    private Runnable undoHideRunnable;
    private Runnable focusRunnable;

    private static final String[] FILTER_LABELS =
            {"All", "Today", "Upcoming", "Overdue", "Done", "⭐ Pinned", "🔥 High"};
    private static final String[] FILTER_VALUES =
            {"All", "Today", "Upcoming", "Overdue", "Done", "Pinned", "High"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new TaskStore(this);
        prefs = getSharedPreferences("tasknova", MODE_PRIVATE);
        dark = prefs.getBoolean("dark", true);
        sortMode = prefs.getInt("sort", 0);
        applyColors();
        seedSamplesIfFirstLaunch();
        buildUi();
        refresh();
        requestNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (taskBox != null) refresh();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void applyColors() {
        if (dark) {
            bg = Color.parseColor("#0B1220");
            surface = Color.parseColor("#16213A");
            card = Color.parseColor("#1B2947");
            inputBg = Color.parseColor("#101B30");
            textCol = Color.parseColor("#F2F6FF");
            muted = Color.parseColor("#9FB0CC");
            accent = Color.parseColor("#2DD4BF");
        } else {
            bg = Color.parseColor("#F3F7FB");
            surface = Color.parseColor("#FFFFFF");
            card = Color.parseColor("#FFFFFF");
            inputBg = Color.parseColor("#E8EFF7");
            textCol = Color.parseColor("#12233F");
            muted = Color.parseColor("#64748B");
            accent = Color.parseColor("#0F766E");
        }
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
    }

    // ---------- chhote UI helpers ----------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp((int) radiusDp));
        return d;
    }

    private TextView tv(String text, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    private LinearLayout.LayoutParams lpWeight(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    private EditText field(String hint, String value, boolean multiline) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(textCol);
        e.setHintTextColor(muted);
        e.setTextSize(15);
        e.setBackground(rounded(inputBg, 14));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        if (multiline) {
            e.setMinLines(3);
            e.setGravity(Gravity.TOP);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        } else {
            e.setSingleLine(true);
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        }
        return e;
    }

    private Button accentButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(dark ? Color.parseColor("#06251F") : Color.WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(rounded(accent, 14));
        b.setAllCaps(false);
        return b;
    }

    private TextView iconButton(String emoji, float size) {
        TextView t = tv(emoji, size, textCol, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        t.setBackground(rounded(surface, 14));
        return t;
    }

    private Spinner makeSpinner(String[] items, int selected) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, items) {
            @Override
            public View getView(int pos, View convertView, ViewGroup parent) {
                TextView v = (TextView) super.getView(pos, convertView, parent);
                v.setTextColor(textCol);
                v.setTextSize(15);
                return v;
            }

            @Override
            public View getDropDownView(int pos, View convertView, ViewGroup parent) {
                TextView v = (TextView) super.getDropDownView(pos, convertView, parent);
                v.setTextColor(Color.parseColor("#12233F"));
                v.setPadding(dp(16), dp(14), dp(16), dp(14));
                return v;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(adapter);
        s.setSelection(Math.max(0, Math.min(selected, items.length - 1)));
        s.setBackground(rounded(inputBg, 14));
        s.setPadding(dp(10), dp(8), dp(10), dp(8));
        return s;
    }

    private TextView chip(String label, boolean selected, View.OnClickListener click) {
        TextView c = tv(label, 13.5f, selected ? (dark ? Color.parseColor("#06251F") : Color.WHITE) : textCol, selected);
        c.setPadding(dp(14), dp(8), dp(14), dp(8));
        c.setBackground(rounded(selected ? accent : surface, 20));
        LinearLayout.LayoutParams p = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, dp(8), 0);
        c.setLayoutParams(p);
        c.setOnClickListener(click);
        return c;
    }

    // ---------- main screen ----------

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(18), dp(16), dp(6));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(lpWeight(1));
        TextView appTitle = tv("✓ TaskNova", 26, textCol, true);
        titleCol.addView(appTitle);
        titleCol.addView(tv(greeting() + " • " + new SimpleDateFormat("EEE, d MMM", Locale.ENGLISH)
                .format(Calendar.getInstance().getTime()), 13, muted, false));
        header.addView(titleCol);

        TextView themeBtn = iconButton(dark ? "☀️" : "🌙", 17);
        themeBtn.setOnClickListener(v -> {
            dark = !dark;
            prefs.edit().putBoolean("dark", dark).apply();
            applyColors();
            buildUi();
            refresh();
        });
        header.addView(themeBtn);

        TextView menuBtn = iconButton("⋮", 20);
        LinearLayout.LayoutParams menuLp = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        menuLp.setMargins(dp(8), 0, 0, 0);
        menuBtn.setLayoutParams(menuLp);
        menuBtn.setOnClickListener(this::showMainMenu);
        header.addView(menuBtn);
        root.addView(header);

        // Stats
        statsBox = new LinearLayout(this);
        statsBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams statsLp = lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        statsLp.setMargins(dp(16), dp(10), dp(16), dp(4));
        statsBox.setLayoutParams(statsLp);
        statsBox.setBackground(rounded(surface, 20));
        statsBox.setPadding(dp(18), dp(14), dp(18), dp(14));
        root.addView(statsBox);

        // Search
        EditText search = field("🔍  Search tasks, #tag ya category…", searchQuery, false);
        LinearLayout.LayoutParams searchLp = lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.setMargins(dp(16), dp(10), dp(16), dp(2));
        search.setLayoutParams(searchLp);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s.toString().trim().toLowerCase(Locale.ROOT);
                renderTasks();
            }
        });
        root.addView(search);

        // Filter chips
        filterBox = new LinearLayout(this);
        filterBox.setOrientation(LinearLayout.HORIZONTAL);
        filterBox.setPadding(dp(16), dp(10), dp(16), dp(2));
        HorizontalScrollView filterScroll = new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        filterScroll.addView(filterBox);
        root.addView(filterScroll);

        // Category chips
        categoryBox = new LinearLayout(this);
        categoryBox.setOrientation(LinearLayout.HORIZONTAL);
        categoryBox.setPadding(dp(16), dp(6), dp(16), dp(6));
        HorizontalScrollView catScroll = new HorizontalScrollView(this);
        catScroll.setHorizontalScrollBarEnabled(false);
        catScroll.addView(categoryBox);
        root.addView(catScroll);

        // Task list
        taskBox = new LinearLayout(this);
        taskBox.setOrientation(LinearLayout.VERTICAL);
        taskBox.setPadding(dp(16), dp(6), dp(16), dp(16));
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        scroll.addView(taskBox);
        root.addView(scroll);

        // Undo bar (delete ke baad dikhta hai)
        undoBox = new LinearLayout(this);
        undoBox.setOrientation(LinearLayout.HORIZONTAL);
        undoBox.setGravity(Gravity.CENTER_VERTICAL);
        undoBox.setBackgroundColor(surface);
        undoBox.setPadding(dp(18), dp(8), dp(12), dp(8));
        undoBox.setVisibility(View.GONE);
        root.addView(undoBox);

        // Quick-add bar
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setBackgroundColor(surface);
        bottom.setPadding(dp(12), dp(10), dp(12), dp(12));

        quickEdit = field("Quick add: kal 5 baje gym !high", "", false);
        quickEdit.setLayoutParams(lpWeight(1));
        quickEdit.setImeOptions(EditorInfo.IME_ACTION_DONE);
        quickEdit.setOnEditorActionListener((v, actionId, event) -> {
            quickAdd();
            return true;
        });
        bottom.addView(quickEdit);

        TextView micBtn = iconButton("🎤", 17);
        LinearLayout.LayoutParams micLp = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        micLp.setMargins(dp(8), 0, 0, 0);
        micBtn.setLayoutParams(micLp);
        micBtn.setBackground(rounded(inputBg, 14));
        micBtn.setOnClickListener(v -> startVoiceInput());
        bottom.addView(micBtn);

        Button addBtn = accentButton("＋ Add");
        LinearLayout.LayoutParams addLp = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        addLp.setMargins(dp(8), 0, 0, 0);
        addBtn.setLayoutParams(addLp);
        addBtn.setOnClickListener(v -> {
            if (quickEdit.getText().toString().trim().isEmpty()) {
                openEditor(null);
            } else {
                quickAdd();
            }
        });
        addBtn.setOnLongClickListener(v -> {
            openEditor(null);
            return true;
        });
        bottom.addView(addBtn);
        root.addView(bottom);

        setContentView(root);
    }

    private String greeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) return "Good morning ☀️";
        if (hour < 17) return "Good afternoon 🌤️";
        if (hour < 21) return "Good evening 🌆";
        return "Good night 🌙";
    }

    private void refresh() {
        tasks = store.getAll();
        renderStats();
        renderChips();
        renderTasks();
        TaskWidgetProvider.refreshAll(this);
    }

    // ---------- stats ----------

    private void renderStats() {
        if (statsBox == null) return;
        statsBox.removeAllViews();
        long now = System.currentTimeMillis();
        int pending = 0, done = 0, overdue = 0;
        for (TaskStore.Task t : tasks) {
            if (t.done) done++;
            else {
                pending++;
                if (t.dueAt > 0 && t.dueAt < now) overdue++;
            }
        }
        int total = pending + done;
        int percent = total == 0 ? 0 : Math.round(done * 100f / total);
        int streak = completionStreak();

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(statColumn(String.valueOf(pending), "Pending", textCol));
        row.addView(statColumn(String.valueOf(done), "Done ✓", accent));
        row.addView(statColumn(String.valueOf(overdue), "Overdue",
                overdue > 0 ? Color.parseColor("#F87171") : textCol));
        row.addView(statColumn(percent + "%", "Complete", textCol));
        statsBox.addView(row);

        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(percent);
        bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(inputBg));
        LinearLayout.LayoutParams barLp = lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        barLp.setMargins(0, dp(12), 0, dp(8));
        bar.setLayoutParams(barLp);
        statsBox.addView(bar);

        String message;
        if (total == 0) message = "Pehla task add karo, shuruaat yahin se hoti hai 🚀";
        else if (pending == 0) message = "Sab tasks done! 🎉 Aaj ka din jeet liya.";
        else if (overdue > 0) message = "⚠ " + overdue + " task overdue hai — pehle wahi niptao.";
        else if (percent >= 70) message = "Bahut badhiya speed hai, bas thoda sa bacha hai 💪";
        else message = "Ek-ek karke karo, ho jayega. Focus mode try karo 🎯";
        if (streak > 1) message += "  •  🔥 " + streak + " din streak";
        statsBox.addView(tv(message, 13, muted, false));
    }

    private LinearLayout statColumn(String value, String label, int color) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setLayoutParams(lpWeight(1));
        col.addView(tv(value, 22, color, true));
        col.addView(tv(label, 11.5f, muted, false));
        return col;
    }

    private int completionStreak() {
        Set<String> days = new HashSet<>();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        for (TaskStore.Task t : tasks) {
            if (t.done && t.completedAt > 0) days.add(fmt.format(t.completedAt));
        }
        Calendar cal = Calendar.getInstance();
        if (!days.contains(fmt.format(cal.getTime()))) {
            cal.add(Calendar.DAY_OF_YEAR, -1);
            if (!days.contains(fmt.format(cal.getTime()))) return 0;
        }
        int streak = 0;
        while (days.contains(fmt.format(cal.getTime()))) {
            streak++;
            cal.add(Calendar.DAY_OF_YEAR, -1);
        }
        return streak;
    }

    // ---------- chips / filters ----------

    private void renderChips() {
        if (filterBox == null) return;
        filterBox.removeAllViews();
        for (int i = 0; i < FILTER_VALUES.length; i++) {
            final String value = FILTER_VALUES[i];
            int count = 0;
            for (TaskStore.Task t : tasks) if (matchesFilter(t, value)) count++;
            filterBox.addView(chip(FILTER_LABELS[i] + " (" + count + ")",
                    filter.equals(value), v -> {
                        filter = value;
                        renderChips();
                        renderTasks();
                    }));
        }
        categoryBox.removeAllViews();
        categoryBox.addView(chip("Sab categories", categoryFilter.equals("All"), v -> {
            categoryFilter = "All";
            renderChips();
            renderTasks();
        }));
        for (String cat : TaskStore.CATEGORIES) {
            categoryBox.addView(chip(categoryEmoji(cat) + " " + cat,
                    categoryFilter.equals(cat), v -> {
                        categoryFilter = cat;
                        renderChips();
                        renderTasks();
                    }));
        }
    }

    private boolean matchesFilter(TaskStore.Task t, String f) {
        long now = System.currentTimeMillis();
        Calendar endToday = Calendar.getInstance();
        endToday.set(Calendar.HOUR_OF_DAY, 23);
        endToday.set(Calendar.MINUTE, 59);
        endToday.set(Calendar.SECOND, 59);
        switch (f) {
            case "Today":
                return !t.done && t.dueAt > 0 && t.dueAt <= endToday.getTimeInMillis();
            case "Upcoming":
                return !t.done && t.dueAt > endToday.getTimeInMillis();
            case "Overdue":
                return !t.done && t.dueAt > 0 && t.dueAt < now;
            case "Done":
                return t.done;
            case "Pinned":
                return t.pinned && !t.done;
            case "High":
                return !t.done && t.priority >= 2;
            default:
                return true;
        }
    }

    private String categoryEmoji(String cat) {
        switch (cat) {
            case "Work": return "💼";
            case "Study": return "📚";
            case "Health": return "💪";
            case "Shopping": return "🛒";
            case "Finance": return "💰";
            case "Personal": return "🏠";
            default: return "📌";
        }
    }

    private int priorityColor(int p) {
        switch (p) {
            case 3: return Color.parseColor("#EF4444");
            case 2: return Color.parseColor("#F97316");
            case 1: return Color.parseColor("#38BDF8");
            default: return Color.parseColor("#94A3B8");
        }
    }

    // ---------- task list ----------

    private void renderTasks() {
        if (taskBox == null) return;
        taskBox.removeAllViews();

        List<TaskStore.Task> visible = new ArrayList<>();
        for (TaskStore.Task t : tasks) {
            if (!matchesFilter(t, filter)) continue;
            if (!categoryFilter.equals("All") && !categoryFilter.equals(t.category)) continue;
            if (!searchQuery.isEmpty()) {
                String hay = (t.title + " " + t.notes + " " + t.category + " " + t.subtasks)
                        .toLowerCase(Locale.ROOT);
                if (!hay.contains(searchQuery)) continue;
            }
            visible.add(t);
        }
        visible.sort(taskComparator());

        if (visible.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(48), dp(24), dp(24));
            empty.addView(tv(tasks.isEmpty() ? "📝" : "🎉", 44, textCol, false));
            TextView msg = tv(tasks.isEmpty()
                    ? "Abhi koi task nahi hai.\nNeeche quick-add se pehla task banao!"
                    : "Is filter me kuch nahi hai.\nSab saaf hai, badhai ho!", 15, muted, false);
            msg.setGravity(Gravity.CENTER);
            empty.addView(msg);
            taskBox.addView(empty);
            return;
        }

        for (TaskStore.Task t : visible) {
            taskBox.addView(taskCard(t));
        }
    }

    private Comparator<TaskStore.Task> taskComparator() {
        return (a, b) -> {
            if (a.done != b.done) return a.done ? 1 : -1;
            if (sortMode == 3) return Long.compare(b.createdAt, a.createdAt);
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            if (sortMode == 2 && a.priority != b.priority) {
                return Integer.compare(b.priority, a.priority);
            }
            long now = System.currentTimeMillis();
            boolean aOver = !a.done && a.dueAt > 0 && a.dueAt < now;
            boolean bOver = !b.done && b.dueAt > 0 && b.dueAt < now;
            if (aOver != bOver) return aOver ? -1 : 1;
            if (sortMode == 0 && a.priority != b.priority) {
                return Integer.compare(b.priority, a.priority);
            }
            long aDue = a.dueAt == 0 ? Long.MAX_VALUE : a.dueAt;
            long bDue = b.dueAt == 0 ? Long.MAX_VALUE : b.dueAt;
            if (aDue != bDue) return Long.compare(aDue, bDue);
            return Long.compare(b.createdAt, a.createdAt);
        };
    }

    private View taskCard(TaskStore.Task task) {
        LinearLayout cardView = new LinearLayout(this);
        cardView.setOrientation(LinearLayout.HORIZONTAL);
        cardView.setBackground(rounded(card, 18));
        cardView.setPadding(dp(10), dp(12), dp(12), dp(12));
        cardView.setElevation(dp(2));
        LinearLayout.LayoutParams cardLp = lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, dp(10));
        cardView.setLayoutParams(cardLp);

        View stripe = new View(this);
        stripe.setBackground(rounded(priorityColor(task.priority), 4));
        LinearLayout.LayoutParams stripeLp = lp(dp(5), ViewGroup.LayoutParams.MATCH_PARENT);
        stripeLp.setMargins(0, dp(2), dp(8), dp(2));
        stripe.setLayoutParams(stripeLp);
        cardView.addView(stripe);

        CheckBox check = new CheckBox(this);
        check.setChecked(task.done);
        check.setButtonTintList(ColorStateList.valueOf(accent));
        check.setOnCheckedChangeListener((button, isChecked) -> toggleDone(task, isChecked));
        cardView.addView(check);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutParams(lpWeight(1));
        content.setPadding(dp(4), 0, dp(4), 0);

        TextView title = tv((task.pinned ? "📌 " : "") + task.title, 16.5f, textCol, true);
        if (task.done) {
            title.setPaintFlags(title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            title.setTextColor(muted);
        }
        content.addView(title);

        // Priority + category pills
        LinearLayout pills = new LinearLayout(this);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pills.setPadding(0, dp(6), 0, dp(2));
        pills.addView(pill(TaskStore.PRIORITIES[task.priority], priorityColor(task.priority)));
        pills.addView(pill(categoryEmoji(task.category) + " " + task.category, surface));
        if (!"None".equals(task.repeat)) pills.addView(pill("🔁 " + task.repeat, surface));
        content.addView(pills);

        boolean overdue = !task.done && task.dueAt > 0
                && task.dueAt < System.currentTimeMillis();
        TextView due = tv(dueLabel(task), 13,
                overdue ? Color.parseColor("#F87171") : muted, overdue);
        due.setPadding(0, dp(3), 0, 0);
        content.addView(due);

        if (!task.notes.trim().isEmpty()) {
            TextView notes = tv(task.notes.trim(), 13.5f, muted, false);
            notes.setMaxLines(2);
            notes.setPadding(0, dp(3), 0, 0);
            content.addView(notes);
        }

        int[] sub = subtaskProgress(task.subtasks);
        if (sub[1] > 0) {
            ProgressBar bar = new ProgressBar(this, null,
                    android.R.attr.progressBarStyleHorizontal);
            bar.setMax(sub[1]);
            bar.setProgress(sub[0]);
            bar.setProgressTintList(ColorStateList.valueOf(accent));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(inputBg));
            LinearLayout.LayoutParams barLp = lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
            barLp.setMargins(0, dp(8), 0, dp(3));
            bar.setLayoutParams(barLp);
            content.addView(bar);
            content.addView(tv("Subtasks: " + sub[0] + "/" + sub[1] + " done", 12, muted, false));
        }

        cardView.addView(content);

        TextView pinBtn = tv(task.pinned ? "★" : "☆", 21,
                task.pinned ? Color.parseColor("#FACC15") : muted, false);
        pinBtn.setPadding(dp(6), 0, dp(2), 0);
        pinBtn.setOnClickListener(v -> {
            task.pinned = !task.pinned;
            store.update(task);
            refresh();
        });
        cardView.addView(pinBtn);

        cardView.setOnClickListener(v -> openEditor(task));
        cardView.setOnLongClickListener(v -> {
            showTaskMenu(v, task);
            return true;
        });
        return cardView;
    }

    private TextView pill(String text, int color) {
        boolean onSurface = color == surface;
        TextView p = tv(text, 11, onSurface ? muted : Color.WHITE, true);
        p.setPadding(dp(9), dp(3), dp(9), dp(3));
        p.setBackground(rounded(color, 12));
        LinearLayout.LayoutParams params = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, dp(6), 0);
        p.setLayoutParams(params);
        return p;
    }

    private int[] subtaskProgress(String subtasks) {
        int doneCount = 0, total = 0;
        if (subtasks != null) {
            for (String line : subtasks.split("\n")) {
                String s = line.trim();
                if (s.isEmpty()) continue;
                total++;
                if (s.startsWith("[x]") || s.startsWith("[X]") || s.startsWith("✓")) doneCount++;
            }
        }
        return new int[]{doneCount, total};
    }

    private String dueLabel(TaskStore.Task t) {
        if (t.dueAt == 0) return "🗓 No due date";
        long now = System.currentTimeMillis();
        Calendar dueCal = Calendar.getInstance();
        dueCal.setTimeInMillis(t.dueAt);
        Calendar today = Calendar.getInstance();
        long dayDiff = (startOfDay(dueCal) - startOfDay(today)) / 86400000L;
        String time = new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(t.dueAt);
        String day;
        if (dayDiff == 0) day = "Aaj";
        else if (dayDiff == 1) day = "Kal";
        else if (dayDiff == -1) day = "Kal (beeta hua)";
        else day = new SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(t.dueAt);
        String bell = (!t.done && t.dueAt > now) ? "  🔔" : "";
        if (!t.done && t.dueAt < now) return "⚠ Overdue • " + day + ", " + time;
        return "🗓 " + day + ", " + time + bell;
    }

    private long startOfDay(Calendar cal) {
        Calendar c = (Calendar) cal.clone();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    // ---------- task actions ----------

    private void toggleDone(TaskStore.Task task, boolean isChecked) {
        task.done = isChecked;
        task.completedAt = isChecked ? System.currentTimeMillis() : 0;
        store.update(task);
        if (isChecked) {
            ReminderReceiver.cancel(this, task.id);
            if (!"None".equals(task.repeat) && task.dueAt > 0) {
                TaskStore.Task next = task.copy();
                next.id = 0;
                next.done = false;
                next.completedAt = 0;
                next.createdAt = System.currentTimeMillis();
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(task.dueAt);
                if ("Daily".equals(task.repeat)) cal.add(Calendar.DAY_OF_YEAR, 1);
                else if ("Weekly".equals(task.repeat)) cal.add(Calendar.WEEK_OF_YEAR, 1);
                else if ("Monthly".equals(task.repeat)) cal.add(Calendar.MONTH, 1);
                while (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                    if ("Daily".equals(task.repeat)) cal.add(Calendar.DAY_OF_YEAR, 1);
                    else if ("Weekly".equals(task.repeat)) cal.add(Calendar.WEEK_OF_YEAR, 1);
                    else cal.add(Calendar.MONTH, 1);
                }
                next.dueAt = cal.getTimeInMillis();
                store.add(next);
                ReminderReceiver.schedule(this, next);
                toast("Done ✓ Agla " + task.repeat.toLowerCase(Locale.ROOT)
                        + " task schedule ho gaya 🔁");
            } else {
                toast("Done ✓ Badhiya!");
            }
        } else {
            ReminderReceiver.schedule(this, task);
        }
        refresh();
    }

    private void deleteTask(TaskStore.Task task) {
        TaskStore.Task backup = task.copy();
        store.delete(task.id);
        ReminderReceiver.cancel(this, task.id);
        refresh();
        showUndo(backup);
    }

    private void showUndo(TaskStore.Task backup) {
        undoBox.removeAllViews();
        undoBox.setVisibility(View.VISIBLE);
        TextView msg = tv("Task delete ho gaya", 14, textCol, false);
        msg.setLayoutParams(lpWeight(1));
        undoBox.addView(msg);
        Button undo = accentButton("Undo");
        undo.setOnClickListener(v -> {
            backup.id = 0;
            store.add(backup);
            ReminderReceiver.schedule(this, backup);
            undoBox.setVisibility(View.GONE);
            refresh();
            toast("Task wapas aa gaya ✓");
        });
        undoBox.addView(undo);
        if (undoHideRunnable != null) handler.removeCallbacks(undoHideRunnable);
        undoHideRunnable = () -> undoBox.setVisibility(View.GONE);
        handler.postDelayed(undoHideRunnable, 5000);
    }

    private void showTaskMenu(View anchor, TaskStore.Task task) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(task.pinned ? "📌 Unpin karo" : "📌 Pin karo");
        menu.getMenu().add("🎯 Focus timer (25 min)");
        menu.getMenu().add("⧉ Duplicate banao");
        menu.getMenu().add("✎ Edit karo");
        menu.getMenu().add("🗑 Delete karo");
        menu.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();
            if (title.contains("Pin") || title.contains("Unpin")) {
                task.pinned = !task.pinned;
                store.update(task);
                refresh();
            } else if (title.contains("Focus")) {
                showFocusTimer(task);
            } else if (title.contains("Duplicate")) {
                TaskStore.Task copy = task.copy();
                copy.id = 0;
                copy.done = false;
                copy.completedAt = 0;
                copy.createdAt = System.currentTimeMillis();
                store.add(copy);
                ReminderReceiver.schedule(this, copy);
                refresh();
                toast("Duplicate ban gaya ⧉");
            } else if (title.contains("Edit")) {
                openEditor(task);
            } else if (title.contains("Delete")) {
                deleteTask(task);
            }
            return true;
        });
        menu.show();
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    // ---------- editor ----------

    private void openEditor(TaskStore.Task existing) {
        boolean isNew = existing == null;
        TaskStore.Task task = isNew ? new TaskStore.Task() : existing;

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(14), dp(20), dp(6));
        scroll.addView(form);

        form.addView(label("Task ka naam *"));
        EditText titleField = field("Jaise: Gym jana hai", task.title, false);
        form.addView(titleField);

        form.addView(label("Notes"));
        EditText notesField = field("Details, links, #tags…", task.notes, true);
        form.addView(notesField);

        form.addView(label("Category"));
        Spinner categorySpinner = makeSpinner(TaskStore.CATEGORIES,
                indexOf(TaskStore.CATEGORIES, task.category));
        form.addView(categorySpinner);

        form.addView(label("Priority"));
        Spinner prioritySpinner = makeSpinner(TaskStore.PRIORITIES, task.priority);
        form.addView(prioritySpinner);

        form.addView(label("Due date & time (reminder isi time aayega 🔔)"));
        Calendar dueCal = Calendar.getInstance();
        boolean[] hasDue = {task.dueAt > 0};
        if (hasDue[0]) dueCal.setTimeInMillis(task.dueAt);
        else {
            dueCal.set(Calendar.HOUR_OF_DAY, 9);
            dueCal.set(Calendar.MINUTE, 0);
            dueCal.set(Calendar.SECOND, 0);
        }
        Button dueButton = new Button(this);
        dueButton.setAllCaps(false);
        dueButton.setTextColor(textCol);
        dueButton.setBackground(rounded(inputBg, 14));
        Runnable updateDueText = () -> dueButton.setText(hasDue[0]
                ? "🗓 " + new SimpleDateFormat("EEE, d MMM yyyy • h:mm a", Locale.ENGLISH)
                        .format(dueCal.getTime())
                : "🗓 Due date set karo");
        updateDueText.run();
        dueButton.setOnClickListener(v -> {
            DatePickerDialog datePicker = new DatePickerDialog(this,
                    (view, year, month, day) -> {
                        dueCal.set(Calendar.YEAR, year);
                        dueCal.set(Calendar.MONTH, month);
                        dueCal.set(Calendar.DAY_OF_MONTH, day);
                        hasDue[0] = true;
                        new TimePickerDialog(this, (timeView, hour, minute) -> {
                            dueCal.set(Calendar.HOUR_OF_DAY, hour);
                            dueCal.set(Calendar.MINUTE, minute);
                            dueCal.set(Calendar.SECOND, 0);
                            updateDueText.run();
                        }, dueCal.get(Calendar.HOUR_OF_DAY), dueCal.get(Calendar.MINUTE),
                                false).show();
                        updateDueText.run();
                    },
                    dueCal.get(Calendar.YEAR), dueCal.get(Calendar.MONTH),
                    dueCal.get(Calendar.DAY_OF_MONTH));
            datePicker.show();
        });
        form.addView(dueButton);

        TextView clearDue = tv("Due date hatao", 13, muted, false);
        clearDue.setPadding(dp(4), dp(8), dp(4), dp(2));
        clearDue.setOnClickListener(v -> {
            hasDue[0] = false;
            updateDueText.run();
        });
        form.addView(clearDue);

        form.addView(label("Repeat"));
        Spinner repeatSpinner = makeSpinner(TaskStore.REPEATS,
                indexOf(TaskStore.REPEATS, task.repeat));
        form.addView(repeatSpinner);

        form.addView(label("Subtasks (ek line me ek; done ke liye shuru me [x] likho)"));
        EditText subtaskField = field("[x] Pehla step\nDusra step\nTeesra step",
                task.subtasks, true);
        form.addView(subtaskField);

        CheckBox pinnedCheck = new CheckBox(this);
        pinnedCheck.setText("📌 Upar pin karo (important)");
        pinnedCheck.setTextColor(textCol);
        pinnedCheck.setButtonTintList(ColorStateList.valueOf(accent));
        pinnedCheck.setChecked(task.pinned);
        pinnedCheck.setPadding(0, dp(12), 0, dp(4));
        form.addView(pinnedCheck);

        if (!isNew) {
            Button focusBtn = accentButton("🎯 Focus timer shuru karo (25 min)");
            LinearLayout.LayoutParams focusLp = lp(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            focusLp.setMargins(0, dp(12), 0, dp(4));
            focusBtn.setLayoutParams(focusLp);
            form.addView(focusBtn);
            // Dialog band karke timer khulega — reference neeche set hota hai.
            focusBtn.setTag("focus");
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(isNew ? "✚ Naya task" : "✎ Task edit karo")
                .setView(scroll)
                .setPositiveButton("Save karo", null)
                .setNegativeButton("Cancel", null);
        if (!isNew) builder.setNeutralButton("🗑 Delete", (d, w) -> deleteTask(task));
        AlertDialog dialog = builder.create();

        View focusBtn = form.findViewWithTag("focus");
        if (focusBtn != null) {
            focusBtn.setOnClickListener(v -> {
                dialog.dismiss();
                showFocusTimer(task);
            });
        }

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String title = titleField.getText().toString().trim();
                    if (title.isEmpty()) {
                        titleField.setError("Task ka naam likho");
                        return;
                    }
                    task.title = title;
                    task.notes = notesField.getText().toString().trim();
                    task.category = TaskStore.CATEGORIES[categorySpinner.getSelectedItemPosition()];
                    task.priority = prioritySpinner.getSelectedItemPosition();
                    task.repeat = TaskStore.REPEATS[repeatSpinner.getSelectedItemPosition()];
                    task.subtasks = subtaskField.getText().toString().trim();
                    task.pinned = pinnedCheck.isChecked();
                    task.dueAt = hasDue[0] ? dueCal.getTimeInMillis() : 0;
                    if (isNew) {
                        task.createdAt = System.currentTimeMillis();
                        store.add(task);
                    } else {
                        store.update(task);
                    }
                    ReminderReceiver.schedule(this, task);
                    if (task.dueAt > System.currentTimeMillis()) {
                        requestNotificationPermission();
                    }
                    dialog.dismiss();
                    refresh();
                    toast(isNew ? "Task add ho gaya ✓" : "Task update ho gaya ✓");
                }));
        dialog.show();
    }

    private TextView label(String text) {
        TextView t = tv(text, 12.5f, muted, true);
        t.setPadding(dp(2), dp(14), dp(2), dp(6));
        return t;
    }

    private int indexOf(String[] arr, String value) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(value)) return i;
        return 0;
    }

    // ---------- quick add (Hinglish samajhta hai) ----------

    private void quickAdd() {
        String raw = quickEdit.getText().toString().trim();
        if (raw.isEmpty()) {
            openEditor(null);
            return;
        }
        TaskStore.Task task = parseQuickAdd(raw);
        if (task.title.isEmpty()) {
            toast("Task ka naam samajh nahi aaya, dobara likho");
            return;
        }
        store.add(task);
        ReminderReceiver.schedule(this, task);
        if (task.dueAt > System.currentTimeMillis()) requestNotificationPermission();
        quickEdit.setText("");
        filter = "All";
        categoryFilter = "All";
        refresh();
        toast("Add ho gaya ✓ " + task.title
                + (task.dueAt > 0 ? " • " + dueLabel(task) : ""));
    }

    /**
     * Examples:
     *  "kal 5 baje gym !high"        -> kal 5 PM, Health, High
     *  "aaj 9:30 am office meeting"  -> aaj 9:30 AM, Work
     *  "parso exam ki padhai urgent" -> parso, Study, Urgent
     */
    private TaskStore.Task parseQuickAdd(String raw) {
        TaskStore.Task task = new TaskStore.Task();
        String work = " " + raw.trim() + " ";
        String lower = work.toLowerCase(Locale.ROOT);

        if (lower.contains("!urgent") || lower.contains(" urgent")) {
            task.priority = 3;
            work = work.replaceAll("(?i)!urgent|\\burgent\\b", " ");
        } else if (lower.contains("!high") || lower.contains("high priority")) {
            task.priority = 2;
            work = work.replaceAll("(?i)!high|high priority", " ");
        } else if (lower.contains("!low")) {
            task.priority = 0;
            work = work.replaceAll("(?i)!low", " ");
        } else {
            task.priority = 1;
        }
        lower = work.toLowerCase(Locale.ROOT);

        if (containsAny(lower, "study", "padhai", "exam", "homework", "class", "assignment")) {
            task.category = "Study";
        } else if (containsAny(lower, "gym", "workout", "yoga", "doctor", "health", "dawai")) {
            task.category = "Health";
        } else if (containsAny(lower, "shopping", "kharid", "bazaar", "grocery", "market")) {
            task.category = "Shopping";
        } else if (containsAny(lower, "bill", "payment", "bank", "rent", "paisa")) {
            task.category = "Finance";
        } else if (containsAny(lower, "office", "meeting", "client", "work", "project")) {
            task.category = "Work";
        } else {
            task.category = "Personal";
        }

        int dayOffset = -1;
        if (containsAny(lower, "parso", "day after tomorrow")) {
            dayOffset = 2;
            work = work.replaceAll("(?i)\\bparso\\b|day after tomorrow", " ");
        } else if (containsAny(lower, "kal", "tomorrow")) {
            dayOffset = 1;
            work = work.replaceAll("(?i)\\bkal\\b|\\btomorrow\\b", " ");
        } else if (containsAny(lower, "aaj", "today")) {
            dayOffset = 0;
            work = work.replaceAll("(?i)\\baaj\\b|\\btoday\\b", " ");
        }

        int hour = -1, minute = 0;
        Matcher m1 = Pattern.compile("(\\d{1,2}):(\\d{2})\\s*(am|pm)?", Pattern.CASE_INSENSITIVE)
                .matcher(work);
        Matcher m2 = Pattern.compile("(\\d{1,2})\\s*(am|pm|baje)", Pattern.CASE_INSENSITIVE)
                .matcher(work);
        if (m1.find()) {
            hour = Integer.parseInt(m1.group(1));
            minute = Integer.parseInt(m1.group(2));
            hour = applyAmPm(hour, m1.group(3), lower);
            work = work.substring(0, m1.start()) + " " + work.substring(m1.end());
        } else if (m2.find()) {
            hour = Integer.parseInt(m2.group(1));
            String suffix = m2.group(2).toLowerCase(Locale.ROOT);
            if (suffix.equals("baje")) {
                if (hour < 12 && !containsAny(lower, "subah", "morning") && hour <= 7) {
                    hour += 12; // "5 baje" aam taur par shaam ke hote hain
                }
            } else {
                hour = applyAmPm(hour, suffix, lower);
            }
            work = work.substring(0, m2.start()) + " " + work.substring(m2.end());
        }

        if (dayOffset >= 0 || hour >= 0) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, Math.max(dayOffset, 0));
            cal.set(Calendar.HOUR_OF_DAY, hour >= 0 ? hour % 24 : 9);
            cal.set(Calendar.MINUTE, minute);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (dayOffset < 0 && cal.getTimeInMillis() <= System.currentTimeMillis()) {
                cal.add(Calendar.DAY_OF_YEAR, 1);
            }
            task.dueAt = cal.getTimeInMillis();
        }

        String title = work.replaceAll("\\s+", " ").trim()
                .replaceAll("^[\\s,.-]+|[\\s,.-]+$", "");
        if (!title.isEmpty()) {
            title = Character.toUpperCase(title.charAt(0)) + title.substring(1);
        }
        task.title = title;
        task.createdAt = System.currentTimeMillis();
        return task;
    }

    private int applyAmPm(int hour, String amPm, String lower) {
        if (amPm != null) {
            if (amPm.equalsIgnoreCase("pm") && hour < 12) return hour + 12;
            if (amPm.equalsIgnoreCase("am") && hour == 12) return 0;
            return hour;
        }
        if (containsAny(lower, "shaam", "evening", "raat", "night") && hour < 12) return hour + 12;
        return hour;
    }

    private boolean containsAny(String text, String... words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }

    // ---------- voice input ----------

    private void startVoiceInput() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Task bolo… jaise: kal 5 baje gym");
        try {
            startActivityForResult(intent, 42);
        } catch (Exception e) {
            toast("Voice input is phone par available nahi hai");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 42 && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results =
                    data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                quickEdit.setText(results.get(0));
                quickEdit.setSelection(quickEdit.getText().length());
                toast("Suna: " + results.get(0) + " — Add dabao ✓");
            }
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
    }

    // ---------- main menu ----------

    private void showMainMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("↕ Sort karo");
        menu.getMenu().add("⬆ Backup export karo");
        menu.getMenu().add("⬇ Backup import karo");
        menu.getMenu().add("🧹 Completed saaf karo");
        menu.getMenu().add("💡 Quick-add tips");
        menu.getMenu().add("ℹ TaskNova ke baare me");
        menu.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();
            if (title.contains("Sort")) showSortDialog();
            else if (title.contains("export")) showExportDialog();
            else if (title.contains("import")) showImportDialog();
            else if (title.contains("Completed")) clearCompleted();
            else if (title.contains("tips")) showHelp();
            else showAbout();
            return true;
        });
        menu.show();
    }

    private void showSortDialog() {
        String[] options = {
                "Smart (pin + overdue + priority)",
                "Due date pehle",
                "Priority pehle",
                "Sabse naya pehle"
        };
        new AlertDialog.Builder(this)
                .setTitle("↕ Sort karo")
                .setSingleChoiceItems(options, sortMode, (dialog, which) -> {
                    sortMode = which;
                    prefs.edit().putInt("sort", sortMode).apply();
                    dialog.dismiss();
                    renderTasks();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showExportDialog() {
        String json = store.exportJson();
        EditText box = field("", json, true);
        box.setTextSize(12);
        box.setMinLines(8);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this)
                .setTitle("⬆ Backup (" + tasks.size() + " tasks)")
                .setMessage("Ye JSON copy karke kahin save kar lo. "
                        + "Naye phone par Import se saare tasks wapas aa jayenge.")
                .setView(scroll)
                .setPositiveButton("Share karo", (d, w) -> {
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("text/plain");
                    share.putExtra(Intent.EXTRA_SUBJECT, "TaskNova Backup");
                    share.putExtra(Intent.EXTRA_TEXT, json);
                    startActivity(Intent.createChooser(share, "Backup share karo"));
                })
                .setNeutralButton("Copy karo", (d, w) -> {
                    ClipboardManager cm =
                            (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("TaskNova Backup", json));
                        toast("Backup copy ho gaya ✓");
                    }
                })
                .setNegativeButton("Band karo", null)
                .show();
    }

    private void showImportDialog() {
        EditText box = field("Backup JSON yahan paste karo…", "", true);
        box.setMinLines(6);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("⬇ Backup import karo")
                .setView(box)
                .setPositiveButton("Import karo", null)
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    try {
                        int n = store.importJson(box.getText().toString());
                        for (TaskStore.Task t : store.getAll()) {
                            ReminderReceiver.schedule(this, t);
                        }
                        dialog.dismiss();
                        refresh();
                        toast(n + " tasks import ho gaye ✓");
                    } catch (Exception e) {
                        box.setError("JSON sahi nahi hai, pura backup paste karo");
                    }
                }));
        dialog.show();
    }

    private void clearCompleted() {
        int doneCount = 0;
        for (TaskStore.Task t : tasks) if (t.done) doneCount++;
        if (doneCount == 0) {
            toast("Koi completed task hai hi nahi");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("🧹 Completed saaf karo?")
                .setMessage(doneCount + " done tasks hamesha ke liye delete ho jayenge.")
                .setPositiveButton("Haan, saaf karo", (d, w) -> {
                    for (TaskStore.Task t : new ArrayList<>(tasks)) {
                        if (t.done) {
                            store.delete(t.id);
                            ReminderReceiver.cancel(this, t.id);
                        }
                    }
                    refresh();
                    toast("Completed tasks saaf ho gaye 🧹");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showHelp() {
        new AlertDialog.Builder(this)
                .setTitle("💡 Quick-add tips")
                .setMessage("Neeche wale box me ek line likho, TaskNova khud samajh jayega:\n\n"
                        + "• \"kal 5 baje gym !high\"\n"
                        + "   → kal shaam 5 baje, Health, High priority\n\n"
                        + "• \"aaj 9:30 am office meeting\"\n"
                        + "   → aaj subah 9:30, Work\n\n"
                        + "• \"parso exam ki padhai urgent\"\n"
                        + "   → parso, Study, Urgent\n\n"
                        + "Words jo chalte hain: aaj / kal / parso, "
                        + "5 baje / 9:30 am / 7 pm, !low / !high / urgent.\n\n"
                        + "🎤 Mic dabakar bolkar bhi task add kar sakte ho.\n"
                        + "＋ Add ko long-press karne se detailed form khulta hai.\n"
                        + "Task ko long-press karne se pin, duplicate, "
                        + "focus timer aur delete milta hai.")
                .setPositiveButton("Samajh gaya ✓", null)
                .show();
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("✓ TaskNova v1.0")
                .setMessage("Advanced aur powerful todo app — 100% offline.\n\n"
                        + "• Koi account nahi, koi internet permission nahi\n"
                        + "• Saara data tumhare phone me hi rehta hai\n"
                        + "• Reminders, repeat tasks, subtasks, pin\n"
                        + "• Hinglish quick-add + voice input\n"
                        + "• Focus timer, stats, streak, widget\n"
                        + "• JSON backup export / import\n\n"
                        + "Made with ❤ by Shivam")
                .setPositiveButton("Badhao ✓", null)
                .show();
    }

    // ---------- focus timer (Pomodoro) ----------

    private void showFocusTimer(TaskStore.Task task) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(dp(24), dp(18), dp(24), dp(10));

        TextView taskName = tv("🎯 " + task.title, 16, textCol, true);
        taskName.setGravity(Gravity.CENTER);
        layout.addView(taskName);
        layout.addView(tv("25 minute sirf is kaam par. Phone side me rakho.", 13, muted, false));

        TextView clock = tv("25:00", 56, accent, true);
        clock.setGravity(Gravity.CENTER);
        clock.setPadding(0, dp(16), 0, dp(10));
        layout.addView(clock);

        int[] remaining = {25 * 60};
        boolean[] running = {false};

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER);
        Button startPause = accentButton("▶ Start");
        Button reset = new Button(this);
        reset.setText("↺ Reset");
        reset.setAllCaps(false);
        reset.setTextColor(textCol);
        reset.setBackground(rounded(inputBg, 14));
        LinearLayout.LayoutParams resetLp = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        resetLp.setMargins(dp(10), 0, 0, 0);
        reset.setLayoutParams(resetLp);
        buttons.addView(startPause);
        buttons.addView(reset);
        layout.addView(buttons);

        Runnable[] tick = new Runnable[1];
        tick[0] = () -> {
            if (!running[0]) return;
            remaining[0]--;
            if (remaining[0] <= 0) {
                remaining[0] = 0;
                running[0] = false;
                startPause.setText("▶ Start");
                clock.setText("00:00");
                vibrate();
                toast("🎉 Focus complete! 5 minute break lo.");
                return;
            }
            clock.setText(String.format(Locale.ROOT, "%02d:%02d",
                    remaining[0] / 60, remaining[0] % 60));
            handler.postDelayed(tick[0], 1000);
        };
        focusRunnable = tick[0];

        startPause.setOnClickListener(v -> {
            running[0] = !running[0];
            startPause.setText(running[0] ? "⏸ Pause" : "▶ Start");
            if (running[0]) {
                if (remaining[0] == 0) remaining[0] = 25 * 60;
                handler.postDelayed(tick[0], 1000);
            } else {
                handler.removeCallbacks(tick[0]);
            }
        });
        reset.setOnClickListener(v -> {
            running[0] = false;
            handler.removeCallbacks(tick[0]);
            remaining[0] = 25 * 60;
            clock.setText("25:00");
            startPause.setText("▶ Start");
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("🎯 Focus Mode")
                .setView(layout)
                .setNegativeButton("Band karo", null)
                .create();
        dialog.setOnDismissListener(d -> {
            running[0] = false;
            handler.removeCallbacks(tick[0]);
        });
        dialog.show();
    }

    private void vibrate() {
        Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null) {
            vibrator.vibrate(VibrationEffect.createOneShot(700,
                    VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    // ---------- pehli baar sample tasks ----------

    private void seedSamplesIfFirstLaunch() {
        if (prefs.getBoolean("seeded", false)) return;
        prefs.edit().putBoolean("seeded", true).apply();
        if (store.count() > 0) return;

        Calendar todayEvening = Calendar.getInstance();
        todayEvening.set(Calendar.HOUR_OF_DAY, 18);
        todayEvening.set(Calendar.MINUTE, 0);
        todayEvening.set(Calendar.SECOND, 0);
        if (todayEvening.getTimeInMillis() <= System.currentTimeMillis()) {
            todayEvening.add(Calendar.DAY_OF_YEAR, 1);
        }
        Calendar tomorrowMorning = Calendar.getInstance();
        tomorrowMorning.add(Calendar.DAY_OF_YEAR, 1);
        tomorrowMorning.set(Calendar.HOUR_OF_DAY, 9);
        tomorrowMorning.set(Calendar.MINUTE, 0);
        tomorrowMorning.set(Calendar.SECOND, 0);

        addSample("TaskNova explore karo ✓", "Upar ⋮ menu me Quick-add tips padho, "
                + "phir apna pehla task banao.", "Personal", 2,
                todayEvening.getTimeInMillis(), true,
                "[x] App khola\nQuick-add try karo\nWidget home screen par lagao", "None");
        addSample("Gym jana hai", "Leg day — squats, lunges, calf raises.", "Health", 2,
                todayEvening.getTimeInMillis(), false, "", "Daily");
        addSample("Kal ki planning karo", "Top 3 kaam likho aur pin kar do.", "Work", 1,
                tomorrowMorning.getTimeInMillis(), false,
                "Top 3 kaam\nCalendar check\nBag taiyaar", "None");
        addSample("Grocery list banao", "Doodh, sabzi, atta. #shopping", "Shopping", 0,
                0, false, "", "None");
        addSample("30 minute padhai", "Focus timer lagakar bina phone dekhe padho.",
                "Study", 1, tomorrowMorning.getTimeInMillis(), false, "", "Daily");
    }

    private void addSample(String title, String notes, String category, int priority,
                           long dueAt, boolean pinned, String subtasks, String repeat) {
        TaskStore.Task t = new TaskStore.Task();
        t.title = title;
        t.notes = notes;
        t.category = category;
        t.priority = priority;
        t.dueAt = dueAt;
        t.pinned = pinned;
        t.subtasks = subtasks;
        t.repeat = repeat;
        t.createdAt = System.currentTimeMillis();
        store.add(t);
        ReminderReceiver.schedule(this, t);
    }
}
