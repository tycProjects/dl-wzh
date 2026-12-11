package com.nexora.vpn.ui;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.nexora.vpn.R;
import com.nexora.vpn.storage.SecureProfileRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public class AppRoutingActivity extends AppCompatActivity {

    private SecureProfileRepository repo;
    private Set<String> bypassSet;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_routing);

        repo = new SecureProfileRepository(this);
        bypassSet = repo.getBypassApps();

        RecyclerView rvApps = findViewById(R.id.rvApps);
        rvApps.setLayoutManager(new LinearLayoutManager(this));

        PackageManager pm = getPackageManager();
        List<ApplicationInfo> installed = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<ApplicationInfo> userApps = new ArrayList<>();
        for (ApplicationInfo info : installed) {
            if ((info.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && !info.packageName.equals(getPackageName())) {
                userApps.add(info);
            }
        }
        Collections.sort(userApps, Comparator.comparing(a -> pm.getApplicationLabel(a).toString()));

        rvApps.setAdapter(new RecyclerView.Adapter<AppViewHolder>() {
            @NonNull
            @Override
            public AppViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                CheckBox cb = new CheckBox(parent.getContext());
                cb.setPadding(16, 20, 16, 20);
                cb.setTextColor(getColor(R.color.text_primary));
                return new AppViewHolder(cb);
            }

            @Override
            public void onBindViewHolder(@NonNull AppViewHolder holder, int position) {
                ApplicationInfo info = userApps.get(position);
                String label = pm.getApplicationLabel(info).toString();
                holder.checkBox.setOnCheckedChangeListener(null);
                holder.checkBox.setText(label + " (" + info.packageName + ")");
                holder.checkBox.setChecked(bypassSet.contains(info.packageName));
                holder.checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    if (isChecked) {
                        bypassSet.add(info.packageName);
                    } else {
                        bypassSet.remove(info.packageName);
                    }
                    repo.setBypassApps(bypassSet);
                });
            }

            @Override
            public int getItemCount() {
                return userApps.size();
            }
        });
    }

    static class AppViewHolder extends RecyclerView.ViewHolder {
        CheckBox checkBox;
        AppViewHolder(@NonNull View itemView) {
            super(itemView);
            this.checkBox = (CheckBox) itemView;
        }
    }
}
