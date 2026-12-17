package app.amirgever.patches.defit.extension;

import android.widget.*;

public class Preview extends android.app.Activity {
    public void onCreate(android.os.Bundle b) {
        super.onCreate(b);
        ScrollView scroller = new ScrollView(this);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        scroller.addView(layout);
        TextView label = new TextView(this);
        label.setId(getResources().getIdentifier("defit_autostop_label","id",getPackageName()));
        EditText km = new EditText(this);
        km.setId(getResources().getIdentifier("defit_autostop_km","id",getPackageName()));
        layout.addView(label);
        layout.addView(km);
        setContentView(scroller);
    }

    @Override public void onResume() {
        super.onResume();
        SyncSchedule.setup(this);
    }
}
