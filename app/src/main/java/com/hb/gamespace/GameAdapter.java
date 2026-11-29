package com.hb.gamespace;

import android.content.Context;
import android.content.pm.PackageManager;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

public class GameAdapter extends BaseAdapter {

    private final Context ctx;
    private final List<String> items;
    private final LayoutInflater inflater;
    private int lastAnimated = -1;

    public GameAdapter(Context ctx, List<String> items) {
        this.ctx = ctx;
        this.items = items;
        this.inflater = LayoutInflater.from(ctx);
    }

    /** Call when the screen is shown again so the rows slide in once more. */
    public void resetAnimation() {
        lastAnimated = -1;
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public Object getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View v = convertView;
        if (v == null) {
            v = inflater.inflate(R.layout.item_game, parent, false);
            Fx.press(v);
        }
        bind(ctx, v, items.get(position));

        v.animate().cancel();
        if (position > lastAnimated) {
            lastAnimated = position;
            float off = ctx.getResources().getDisplayMetrics().density * 40f;
            v.setAlpha(0f);
            v.setTranslationX(off);
            v.animate().alpha(1f).translationX(0f).setStartDelay(Math.min(position, 8) * 60L)
                    .setDuration(380L).setInterpolator(new DecelerateInterpolator(1.5f)).start();
        } else {
            v.setAlpha(1f);
            v.setTranslationX(0f);
        }
        return v;
    }

    /** Fills an item_game row. Also used for "Recently played" on the dashboard. */
    public static void bind(Context c, View v, String pkg) {
        ImageView icon = (ImageView) v.findViewById(R.id.gIcon);
        TextView name = (TextView) v.findViewById(R.id.gName);
        TextView sub = (TextView) v.findViewById(R.id.gSub);
        try {
            icon.setImageDrawable(c.getPackageManager().getApplicationIcon(pkg));
        } catch (PackageManager.NameNotFoundException e) {
            icon.setImageResource(R.drawable.hb_logo);
        }
        name.setText(GameStore.label(c, pkg));
        int n = GameStore.getLaunchCount(c, pkg);
        long last = GameStore.getLastPlayed(c, pkg);
        if (n == 0 || last == 0) {
            sub.setText("Not played yet");
        } else {
            CharSequence when = DateUtils.getRelativeTimeSpanString(last, System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS);
            sub.setText(n + (n == 1 ? " launch" : " launches") + " · " + when);
        }
    }
}
