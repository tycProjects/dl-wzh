package com.nexora.vpn.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nexora.vpn.databinding.ItemProfileBinding;
import com.nexora.vpn.model.VpnProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProfileAdapter extends RecyclerView.Adapter<ProfileAdapter.Holder> {

    public interface ProfileActionListener {
        void onConnect(VpnProfile profile);
        void onEdit(VpnProfile profile);
        void onExport(VpnProfile profile);
        void onDelete(VpnProfile profile);
    }

    private final List<VpnProfile> items = new ArrayList<>();
    private final ProfileActionListener listener;
    private String activeId;

    public ProfileAdapter(ProfileActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<VpnProfile> profiles, String activeProfileId) {
        items.clear();
        items.addAll(profiles);
        this.activeId = activeProfileId;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemProfileBinding binding = ItemProfileBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new Holder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        VpnProfile p = items.get(position);
        boolean isActive = p.getId().equals(activeId);
        holder.binding.tvProfileName.setText((isActive ? "● " : "") + p.getName());
        holder.binding.tvProfileProtocol.setText(p.getProtocol().getDisplayName().toUpperCase(Locale.US));
        holder.binding.tvProfileHostPort.setText(p.getServerHost() + ":" + p.getServerPort());

        if (p.getSupportNotice() != null && !p.getSupportNotice().isEmpty()) {
            holder.binding.tvProfileNote.setVisibility(View.VISIBLE);
            holder.binding.tvProfileNote.setText(p.getSupportNotice());
        } else {
            holder.binding.tvProfileNote.setVisibility(View.GONE);
        }

        holder.binding.btnActionConnect.setOnClickListener(v -> listener.onConnect(p));
        holder.binding.btnActionEdit.setOnClickListener(v -> listener.onEdit(p));
        holder.binding.btnActionExport.setOnClickListener(v -> listener.onExport(p));
        holder.binding.btnActionDelete.setOnClickListener(v -> listener.onDelete(p));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final ItemProfileBinding binding;
        Holder(ItemProfileBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
