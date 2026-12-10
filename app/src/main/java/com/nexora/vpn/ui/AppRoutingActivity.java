package com.nexora.vpn.ui;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nexora.vpn.databinding.ActivityAppRoutingBinding;
import com.nexora.vpn.databinding.ItemAppRoutingBinding;
import com.nexora.vpn.storage.SecureProfileRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

public class AppRoutingActivity extends AppCompatActivity {
    private ActivityAppRoutingBinding binding;
    private SecureProfileRepository repository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAppRoutingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        repository = new SecureProfileRepository(this);
        Set<String> bypassed = repository.getBypassPackages();

        PackageManager pm = getPackageManager();
        List<ApplicationInfo> installed = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<ApplicationInfo> launchable = new ArrayList<>();
        for (ApplicationInfo info : installed) {
            if (pm.getLaunchIntentForPackage(info.packageName) != null && !info.packageName.equals(getPackageName())) {
                launchable.add(info);
            }
        }
        Collections.sort(launchable, Comparator.comparing(a -> pm.getApplicationLabel(a).toString()));

        binding.rvInstalledApps.setLayoutManager(new LinearLayoutManager(this));
        binding.rvInstalledApps.setAdapter(new RecyclerView.Adapter<AppHolder>() {
            @NonNull
            @Override
            public AppHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                return new AppHolder(ItemAppRoutingBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
            }

            @Override
            public void onBindViewHolder(@NonNull AppHolder holder, int position) {
                ApplicationInfo app = launchable.get(position);
                holder.binding.tvAppName.setText(pm.getApplicationLabel(app));
                holder.binding.tvPackageName.setText(app.packageName);
                holder.binding.ivAppIcon.setImageDrawable(pm.getApplicationIcon(app));
                holder.binding.cbBypassVpn.setOnCheckedChangeListener(null);
                holder.binding.cbBypassVpn.setChecked(bypassed.contains(app.packageName));
                holder.binding.cbBypassVpn.setOnCheckedChangeListener((btn, checked) -> {
                    if (checked) bypassed.add(app.packageName);
                    else bypassed.remove(app.packageName);
                    repository.setBypassPackages(bypassed);
                });
            }

            @Override
            public int getItemCount() {
                return launchable.size();
            }
        });
    }

    static class AppHolder extends RecyclerView.ViewHolder {
        final ItemAppRoutingBinding binding;
        AppHolder(ItemAppRoutingBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
