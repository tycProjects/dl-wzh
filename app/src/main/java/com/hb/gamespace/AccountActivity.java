package com.hb.gamespace;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Account tab: profile, play stats and the messages the admin sent. */
public class AccountActivity extends BaseActivity {

    private TextView acAvatar, acName, acId, acLaunches, acSessions, acTime, acMsgEmpty, acMsgTitle;
    private LinearLayout msgList;

    @Override
    protected int navIndex() {
        return 1;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account);
        setupNav();

        acAvatar = (TextView) findViewById(R.id.acAvatar);
        acName = (TextView) findViewById(R.id.acName);
        acId = (TextView) findViewById(R.id.acId);
        acLaunches = (TextView) findViewById(R.id.acLaunches);
        acSessions = (TextView) findViewById(R.id.acSessions);
        acTime = (TextView) findViewById(R.id.acTime);
        acMsgEmpty = (TextView) findViewById(R.id.acMsgEmpty);
        acMsgTitle = (TextView) findViewById(R.id.acMsgTitle);
        msgList = (LinearLayout) findViewById(R.id.acMsgList);

        findViewById(R.id.acEdit).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editName();
            }
        });
        findViewById(R.id.acCopy).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipHelper.copy(AccountActivity.this, "HB user id", UserId.get(AccountActivity.this));
                toast("User ID copied. Give it to the admin to receive private messages.");
            }
        });
        findViewById(R.id.acRefresh).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchMessages(true);
            }
        });
        findViewById(R.id.acMarkAll).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MessageManager.markAllRead(AccountActivity.this);
                renderMessages();
                syncNavBadge();
            }
        });

        animateIn(findViewById(R.id.acCardProfile), findViewById(R.id.acCardStats));
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderProfile();
        renderMessages();
        fetchMessages(false);
    }

    private void fetchMessages(boolean force) {
        if (force) toast(MessageManager.configured() ? "Checking for messages…" : "Messages are not connected yet.");
        MessageManager.refresh(this, new Runnable() {
            @Override
            public void run() {
                renderMessages();
                syncNavBadge();
            }
        });
    }

    private void renderProfile() {
        String nick = UserId.nickname(this);
        acName.setText(nick);
        acAvatar.setText(nick.length() > 0 ? nick.substring(0, 1).toUpperCase() : "P");
        acId.setText("User ID: " + UserId.get(this));
        Fx.countUp(acLaunches, GameStore.totalLaunches(this));
        Fx.countUp(acSessions, Prefs.get(this).getInt(Prefs.K_MODE_SESSIONS, 0));
        acTime.setText(SystemStats.fmtDuration(GameModeController.totalMs(this)));
    }

    private void editName() {
        final EditText et = new EditText(this);
        et.setText(UserId.nickname(this));
        et.setSelectAllOnFocus(true);
        et.setSingleLine(true);
        et.setTextColor(0xFFFFFFFF);
        new AlertDialog.Builder(this)
                .setTitle("Your name")
                .setView(et)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        String s = et.getText().toString().trim();
                        if (s.length() > 20) s = s.substring(0, 20);
                        if (s.length() == 0) s = "Player";
                        Prefs.get(AccountActivity.this).edit().putString("nickname", s).apply();
                        renderProfile();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void renderMessages() {
        msgList.removeAllViews();
        List<MessageManager.Msg> list = MessageManager.list(this);
        int unread = MessageManager.unread;
        acMsgTitle.setText(unread > 0 ? "MESSAGES · " + unread + " NEW" : "MESSAGES");
        if (list.isEmpty()) {
            acMsgEmpty.setVisibility(View.VISIBLE);
            acMsgEmpty.setText(MessageManager.configured() ? "No messages yet."
                    : "Messages are not connected yet. The admin must set the server URL in CloudConfig.java.");
            return;
        }
        acMsgEmpty.setVisibility(View.GONE);
        for (int i = 0; i < list.size(); i++) {
            final MessageManager.Msg m = list.get(i);
            boolean read = MessageManager.isRead(this, m.id);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_glass);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);

            TextView title = new TextView(this);
            title.setText((read ? "" : "● ") + (m.title.length() > 0 ? m.title : "Message"));
            title.setTextColor(read ? 0xFFC9BCE6 : 0xFFFFFFFF);
            title.setTextSize(15f);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(title);

            TextView body = new TextView(this);
            body.setText(m.body);
            body.setTextColor(0xFFC9BCE6);
            body.setTextSize(13f);
            body.setMaxLines(2);
            body.setEllipsize(android.text.TextUtils.TruncateAt.END);
            body.setPadding(0, dp(4), 0, dp(4));
            card.addView(body);

            TextView when = new TextView(this);
            when.setText(m.time > 0 ? DateUtils.getRelativeTimeSpanString(m.time, System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS) : "");
            when.setTextColor(0xFF8E80AB);
            when.setTextSize(11f);
            card.addView(when);

            card.setClickable(true);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openMessage(m);
                }
            });
            Fx.press(card);
            msgList.addView(card, lp);
        }
    }

    private void openMessage(final MessageManager.Msg m) {
        MessageManager.markRead(this, m.id);
        syncNavBadge();
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(m.title.length() > 0 ? m.title : "Message")
                .setMessage(m.body)
                .setPositiveButton("Close", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        renderMessages();
                    }
                });
        if (m.link != null && m.link.length() > 0) {
            b.setNeutralButton("Open link", new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(m.link)));
                    } catch (Exception e) {
                        toast("Could not open the link.");
                    }
                    renderMessages();
                }
            });
        }
        b.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                renderMessages();
            }
        });
        b.show();
    }
}
