package app.amirgever.patches.defit.extension;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.Settings;
import android.text.*;
import android.text.format.DateFormat;
import android.view.*;
import android.widget.*;

import java.math.BigDecimal;
import java.util.*;

import static app.amirgever.patches.defit.extension.Recurrence.*;
import static app.amirgever.patches.defit.extension.SyncSchedule.*;

final class ScheduleUi {
    private static final String[] DAYS = {"Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"};
    private static final String[] UNITS_TEXT = {"minutes","hours","days","weeks"};
    private final Activity a;
    private final SharedPreferences p;
    private final boolean narrow;
    private int mode, mask, unit;
    private int[] slots;
    private boolean distance;
    private LinearLayout calendar, weekly, custom, clocks, duration, kilometers;
    private TextView preview, count, dayError, timeError, limitError, intervalError;
    private EditText hours, minutes, km, interval;
    private AlertDialog dialog;
    private boolean ready;

    private ScheduleUi(Activity activity) {
        a = activity;
        p = prefs(a);
        android.content.res.Configuration cfg = a.getResources().getConfiguration();
        narrow = cfg.screenWidthDp < 350 || cfg.fontScale > 1.15;
    }

    private int dp(int value) {
        return Math.round(value * a.getResources().getDisplayMetrics().density);
    }

    private LinearLayout box(LinearLayout parent, boolean row) {
        LinearLayout layout = new LinearLayout(a);
        layout.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        if (parent != null) parent.addView(layout, -1, -2);
        return layout;
    }

    private void add(LinearLayout parent, View child) {
        if (parent.getOrientation() == LinearLayout.HORIZONTAL)
            parent.addView(child, new LinearLayout.LayoutParams(0, -2, 1));
        else parent.addView(child, -1, -2);
    }

    private TextView text(LinearLayout parent, String value, boolean title) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(title ? 16 : 14);
        if (title) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(4), dp(title ? 12 : 3), dp(4), dp(4));
        add(parent, t);
        return t;
    }

    private Button button(LinearLayout parent, String name, Runnable click) {
        Button b = new Button(a);
        b.setAllCaps(false);
        b.setText(name);
        b.setTextSize(14);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(48));
        b.setPadding(dp(4), dp(6), dp(4), dp(6));
        b.setOnClickListener(v -> click.run());
        add(parent, b);
        return b;
    }

    private static ScrollView scroll(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ScrollView found = scroll(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    static void attach(Activity a) {
        TextView label = a.findViewById(a.getResources().getIdentifier("defit_autostop_label","id",a.getPackageName()));
        EditText field = a.findViewById(a.getResources().getIdentifier("defit_autostop_km","id",a.getPackageName()));
        if (label == null || field == null) return;
        if (label.getTag() instanceof Runnable) {
            ((Runnable) label.getTag()).run();
            return;
        }
        new ScheduleUi(a).home(label, field);
    }

    private void home(TextView label, EditText field) {
        ScrollView host = scroll(a.findViewById(android.R.id.content));
        LinearLayout root = box(null, false);
        if (host != null && host.getChildCount() == 1) {
            View original = host.getChildAt(0);
            host.removeView(original);
            host.addView(root, -1, -2);
            root.addView(original, -1, -2);
        } else {
            // Alternative layouts can keep their original content as one scrolling unit.
            ViewGroup content = a.findViewById(android.R.id.content);
            View original = content.getChildAt(0);
            content.removeView(original);
            ScrollView wrapper = new ScrollView(a);
            content.addView(wrapper, -1, -1);
            wrapper.addView(root);
            root.addView(original, -1, -2);
        }
        LinearLayout area = box(null, false);
        root.addView(area, 0, new LinearLayout.LayoutParams(-1, -2));
        area.setPadding(dp(10), 0, dp(10), dp(8));
        ((ViewGroup) label.getParent()).removeView(label);
        ((ViewGroup) field.getParent()).removeView(field);
        LinearLayout manual = box(area, !narrow);
        label.setText("Manual stop (km)");
        label.setLabelFor(field.getId());
        add(manual, label);
        add(manual, field);
        Button edit = button(area, "Set up automatic sync", this::edit);
        TextView summary = text(area, "", false);
        summary.setOnClickListener(v -> edit());
        LinearLayout actions = box(area, !narrow);
        Button pause = button(actions, "Pause", () -> {
            if (!allowed(a)) { permission(); return; }
            schedule(a, !enabled(p), true);
        });
        Button run = button(actions, "Sync now", () -> {
            if (p.getBoolean("active", false)) end(a, "Stopped");
            else if (permission()) start(a);
        });
        Runnable refresh = new Runnable() {
            public void run() {
                edit.removeCallbacks(this);
                if (a.isDestroyed() || a.isFinishing()) return;
                if (edit.isAttachedToWindow() && !a.hasWindowFocus()) {
                    edit.postDelayed(this, 1000);
                    return;
                }
                boolean saved = p.contains("period") || p.contains("mode");
                boolean active = p.getBoolean("active", false);
                boolean on = enabled(p);
                show(actions, saved);
                show(summary, saved);
                if (saved) {
                    String title = "Scheduled sync · " + (on && allowed(a) ? "On" : "Paused") + "   ›   Edit";
                    if (!title.contentEquals(edit.getText())) edit.setText(title);
                    pause.setText(on && allowed(a) ? "Pause" : "Resume");
                    run.setText(active ? "Stop session" : "Sync now");
                    String info = describe(mode(p), p.getInt("days", 0), times(p), p.getLong("period", 0),
                        p.getLong("duration", 0), p.getFloat("km", 0));
                    if (active) {
                        long until = p.getLong("until", 0);
                        info += until > 0 ? "\nRunning · " + Math.max(0, (until-System.currentTimeMillis()+59999)/MINUTE) + " min left"
                            : String.format(Locale.getDefault(), "\nRunning · %.2f / %s km",
                              a.getSharedPreferences("defit_patch_notification", 0).getFloat("session_distance_m",0)/1000,
                              number(target(a,0)));
                    }
                    if (on) info += allowed(a) ? "\nNext sync " + when(p.getLong("next",0))
                        : "\nAllow Alarms & reminders to resume";
                    if (p.contains("last")) info += "\nLast completed " + when(p.getLong("last",0));
                    String status = p.getString("status", "");
                    if (!status.isEmpty() && !status.equals("Completed")) info += "\n" + status;
                    if (!info.contentEquals(summary.getText())) summary.setText(info);
                }
                edit.postDelayed(this, 1000);
            }
        };
        label.setTag(refresh);
        refresh.run();
    }

    private boolean permission() {
        if (allowed(a)) return true;
        new AlertDialog.Builder(a).setTitle("Allow scheduled starts")
            .setMessage("Allow Alarms & reminders for DeFit, then come back and try again.")
            .setNegativeButton("Cancel", null).setPositiveButton("Open settings", (d, w) -> {
                try {
                    a.startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + a.getPackageName())));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(a, "Open Settings → Special app access → Alarms & reminders", Toast.LENGTH_LONG).show();
                }
            }).show();
        return false;
    }

    private static void show(View v, boolean visible) {
        v.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private static String number(double n) {
        return BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
    }

    private String clock(int minute) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, minute / 60);
        c.set(Calendar.MINUTE, minute % 60);
        return DateFormat.getTimeFormat(a).format(c.getTime());
    }

    private String when(long at) {
        Calendar c = Calendar.getInstance();
        String date = DateFormat.getMediumDateFormat(a).format(new Date(at));
        for (String day : new String[]{"today","tomorrow"}) {
            if (date.equals(DateFormat.getMediumDateFormat(a).format(c.getTime()))) date = day;
            c.add(Calendar.DATE, 1);
        }
        return date + " at " + DateFormat.getTimeFormat(a).format(new Date(at));
    }

    private static int bestUnit(long period) {
        for (int i = 3; i > 0; i--) if (period % UNITS[i] == 0) return i;
        return 0;
    }

    private String describe(int type, int days, int[] starts, long period, long length, float target) {
        String result;
        if (type == CUSTOM) {
            int u = bestUnit(period);
            double value = (double) period / UNITS[u];
            result = "Every " + (value == 1 ? UNITS_TEXT[u].replaceFirst("s$", "") : number(value) + " " + UNITS_TEXT[u]);
        } else {
            List<String> selected = new ArrayList<>();
            for (int i=0; i<7; i++) if ((days & (1<<i)) != 0) selected.add(DAYS[i]);
            result = type == DAILY ? (starts.length == 2 ? "Twice a day" : "Every day")
                : "Every " + TextUtils.join(", ", selected);
            int[] sorted = starts.clone();
            Arrays.sort(sorted);
            List<String> labels = new ArrayList<>();
            for (int t : sorted) labels.add(clock(t));
            result += " at " + TextUtils.join(", ", labels);
        }
        long mins = length / MINUTE;
        String limit = (mins >= 60 ? mins / 60 + " hr " : "") + (mins % 60 > 0 ? mins % 60 + " min" : "");
        return result + (length > 0 ? " · " + limit.trim() + " each" : " · stop at " + number((double) Math.round(target*1000)/1000) + " km");
    }

    private interface Choice { void select(int index); }

    private void choices(LinearLayout parent, String[] names, int selected, Choice action) {
        RadioGroup group = new RadioGroup(a);
        group.setOrientation(narrow ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        for (int i=0; i<names.length; i++) {
            RadioButton b = new RadioButton(a);
            b.setId(View.generateViewId());
            b.setText(names[i]);
            b.setTextSize(14);
            b.setMinHeight(dp(48));
            add(group,b);
            if (i == selected) group.check(b.getId());
        }
        parent.addView(group,-1,-2);
        group.setOnCheckedChangeListener((g,id) -> {
            action.select(g.indexOfChild(g.findViewById(id)));
            update();
        });
    }

    private EditText input(LinearLayout parent, String title, String initial, boolean decimal) {
        LinearLayout cell = box(null, false);
        add(parent, cell);
        TextView label = text(cell, title, false);
        EditText field = new EditText(a);
        field.setId(View.generateViewId());
        label.setLabelFor(field.getId());
        field.setInputType(InputType.TYPE_CLASS_NUMBER | (decimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        field.setSingleLine();
        field.setText(initial);
        field.setSelectAllOnFocus(true);
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable e) { update(); }
        });
        add(cell,field);
        return field;
    }

    private void edit() {
        new ScheduleUi(a).open();
    }

    private void open() {
        mode = mode(p);
        mask = p.getInt("days", 64);
        slots = times(p);
        long period = p.getLong("period", 360 * MINUTE);
        if (period == 0) period = 360 * MINUTE;
        unit = bestUnit(period);
        long length = p.getLong("duration", 20 * MINUTE);
        distance = length == 0;
        long mins = distance ? 20 : Math.max(1, Math.round((double) length / MINUTE));
        ScrollView scroller = new ScrollView(a);
        LinearLayout body = box(null,false);
        body.setPadding(dp(16),0,dp(16),dp(12));
        scroller.addView(body);
        text(body,"How often?",true);
        choices(body,new String[]{"Daily","Weekly","Custom"},mode,i -> mode = i);
        calendar = box(body,false);
        weekly = box(calendar,false);
        text(weekly,"Repeat on",true);
        LinearLayout row = null;
        for (int i=0; i<7; i++) {
            if (i % (narrow ? 2 : 4) == 0) row = box(weekly,true);
            int bit = 1 << i;
            ToggleButton day = new ToggleButton(a);
            String shortName = DAYS[i].substring(0,3);
            day.setTextOn("✓ " + shortName);
            day.setTextOff(shortName);
            day.setContentDescription(DAYS[i]);
            day.setAllCaps(false);
            day.setTextSize(13);
            day.setPadding(0,0,0,0);
            day.setChecked((mask & bit) != 0);
            day.setOnCheckedChangeListener((b,on) -> {
                mask = on ? mask | bit : mask & ~bit;
                update();
            });
            add(row,day);
        }
        dayError = text(weekly,"",false);
        LinearLayout step = box(calendar,true);
        button(step,"−",() -> resize(-1)).setContentDescription("Fewer starts");
        count = text(step,"",true);
        count.setGravity(Gravity.CENTER);
        button(step,"+",() -> resize(1)).setContentDescription("More starts");
        clocks = box(calendar,false);
        clockButtons();
        timeError = text(calendar,"",false);

        custom = box(body,false);
        interval = input(custom,"Repeat every",number((double) period / UNITS[unit]),true);
        Spinner spinner = new Spinner(a);
        spinner.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,UNITS_TEXT));
        spinner.setSelection(unit);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onNothingSelected(AdapterView<?> v) {}
            public void onItemSelected(AdapterView<?> v,View view,int i,long id) { unit=i; update(); }
        });
        add(custom,spinner);
        intervalError = text(custom,"",false);
        text(body,"Stop each session after",true);
        choices(body,new String[]{"Duration","Distance"},distance ? 1 : 0,i -> distance = i==1);
        duration = box(body,false);
        LinearLayout fields = box(duration,true);
        if (!narrow) adjust(fields, -1, false);
        hours = input(fields,"Hours",Long.toString(mins/60),false);
        minutes = input(fields,"Minutes",Long.toString(mins%60),false);
        if (!narrow) adjust(fields, 1, false);
        presets(duration,new int[]{10,20,30,60},false);
        kilometers = box(body,false);
        float saved = p.getFloat("km",0);
        LinearLayout distanceRow = box(kilometers,true);
        if (!narrow) adjust(distanceRow, -1, true);
        km = input(distanceRow,"Kilometers",saved > 0 ? number(Double.parseDouble(Float.toString(saved))) : "10",true);
        if (!narrow) adjust(distanceRow, 1, true);
        presets(kilometers,new int[]{2,5,10,20},true);
        text(kilometers,"Distance is checked at sync updates. You may go slightly over the target.",false);
        limitError = text(body,"",false);
        preview = text(body,"",true);
        text(body,"Starts are skipped while a sync is running. Changes apply to future sessions.",false);
        dialog = new AlertDialog.Builder(a).setTitle("Scheduled sync").setView(scroller)
            .setNegativeButton("Cancel",null).setPositiveButton(narrow ? "Save" : "Save schedule",null).show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.getButton(-1).setOnClickListener(v -> validate(true));
        ready = true;
        update();
    }

    private void adjust(LinearLayout row, int step, boolean byKm) {
        Button b = button(row, step > 0 ? "+" : "−", () -> {
            if (byKm) {
                km.setText(number(Math.round(Math.max(0.001, value(km) + step) * 1000) / 1000.0));
            } else {
                long total = Math.max(1, (long)(value(hours)*60 + value(minutes)) + step);
                hours.setText(String.valueOf(total / 60));
                minutes.setText(String.valueOf(total % 60));
            }
        });
        b.setContentDescription((step > 0 ? "Add" : "Subtract") + (byKm ? " one kilometer" : " one minute"));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
    }

    private void presets(LinearLayout parent, int[] values, boolean kmMode) {
        LinearLayout row = null;
        for (int i=0;i<values.length;i++) {
            if (i % (narrow ? 2 : 4) == 0) row = box(parent,true);
            int value = values[i];
            button(row, kmMode ? value + " km" : value == 60 ? "1 hr" : value + " min", () -> {
                if (kmMode) km.setText(String.valueOf(value));
                else {
                    hours.setText(String.valueOf(value/60));
                    minutes.setText(String.valueOf(value%60));
                }
            });
        }
    }

    private void resize(int delta) {
        int n = slots.length + delta;
        if (n < 1 || n > 12) return;
        slots = delta > 0 ? spread(slots[0],n) : Arrays.copyOf(slots,n);
        clockButtons();
        update();
    }

    private void clockButtons() {
        count.setText(slots.length == 1 ? "1 start" : slots.length + " starts");
        clocks.removeAllViews();
        LinearLayout row = null;
        for (int i=0; i<slots.length; i++) {
            if (narrow || i % 2 == 0) row = box(clocks,true);
            int index = i;
            button(row,clock(slots[i]),() -> new TimePickerDialog(a,(view,h,m) -> {
                slots[index] = h*60+m;
                clockButtons();
                update();
            },slots[index]/60,slots[index]%60,DateFormat.is24HourFormat(a)).show());
        }
    }

    private static double value(EditText field) {
        try { return Double.parseDouble(field.getText().toString().replace(',','.')); }
        catch (NumberFormatException e) { return 0; }
    }

    private void update() {
        if (ready) validate(false);
    }

    private boolean error(TextView view, boolean invalid, String message) {
        show(view,invalid);
        if (invalid) view.setText(message);
        return invalid;
    }

    private void validate(boolean save) {
        show(calendar,mode!=CUSTOM);
        show(weekly,mode==WEEKLY);
        show(custom,mode==CUSTOM);
        show(duration,!distance);
        show(kilometers,distance);
        long period = mode==CUSTOM ? Math.round(value(interval)*UNITS[unit]) : 0;
        long length = distance ? 0 : Math.round((value(hours)*60 + value(minutes))*MINUTE);
        float target = distance ? (float)value(km) : 0;
        boolean invalid = error(dayError,mode==WEEKLY && mask==0,"Choose at least one weekday.");
        Set<Integer> seen = new HashSet<>();
        for (int slot : slots) seen.add(slot);
        invalid |= error(timeError,mode!=CUSTOM && seen.size()!=slots.length,"Choose different start times.");
        invalid |= error(intervalError,mode==CUSTOM && (period<15*MINUTE || period>365*UNITS[2]),
            "Choose an interval between 15 minutes and 365 days.");
        invalid |= error(limitError,distance ? !(target>=0.001 && target<=99999) :
            length<MINUTE || length>365*UNITS[2] || value(minutes)>=60 || (mode==CUSTOM && length>=period),
            distance ? "Enter 0.001 to 99999 km." : "Use 0–59 minutes and a total of at least 1 minute, shorter than a custom interval.");
        dialog.getButton(-1).setEnabled(!invalid);
        show(preview,!invalid);
        if (invalid) return;
        long now = System.currentTimeMillis();
        long next = mode==CUSTOM ? now+period : next(now,mode==DAILY ? 127 : mask,slots,TimeZone.getDefault());
        preview.setText(describe(mode,mask,slots,period,length,target)+"\nNext sync "+when(next));
        if (!save || !permission()) return;
        List<String> values = new ArrayList<>();
        for (int t : slots) values.add(Integer.toString(t));
        p.edit().putInt("mode",mode).putInt("days",mask).putString("times",TextUtils.join(",",values))
            .putLong("period",period).putLong("duration",length).putFloat("km",target).remove("status").apply();
        schedule(a,true,true);
        dialog.dismiss();
        Toast.makeText(a,"Next sync "+when(p.getLong("next",0)),Toast.LENGTH_SHORT).show();
    }
}
