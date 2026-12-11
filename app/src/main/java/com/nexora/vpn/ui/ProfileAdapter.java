package com.nexora.vpn.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.button.MaterialButton;
import com.nexora.vpn.R;
import com.nexora.vpn.model.VpnProfile;
import java.util.List;

public class ProfileAdapter extends RecyclerView.Adapter<ProfileAdapter.ViewHolder> {

    public interface ProfileActionListener {
        void onConnect(VpnProfile profile);
        void onEdit(VpnProfile profile);
        void onExport(VpnProfile profile);
        void onDelete(VpnProfile profile);
    }

    private final List<VpnProfile> profiles;
    private final ProfileActionListener listener;

    public ProfileAdapter(List<VpnProfile> profiles, ProfileActionListener listener) {
        this.profiles = profiles;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_profile, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VpnProfile profile = profiles.get(position);
        holder.tvName.setText(profile.getName());
        holder.tvHostPort.setText(profile.getHost() + ":" + profile.getPort());
        holder.tvProtocol.setText(profile.getProtocol().getDisplayName());

        holder.btnConnect.setOnClickListener(v -> listener.onConnect(profile));
        holder.btnEdit.setOnClickListener(v -> listener.onEdit(profile));
        holder.btnExport.setOnClickListener(v -> listener.onExport(profile));
        holder.btnDelete.setOnClickListener(v -> listener.onDelete(profile));
    }

    @Override
    public int getItemCount() {
        return profiles.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvHostPort, tvProtocol;
        MaterialButton btnConnect, btnEdit, btnExport, btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvItemName);
            tvHostPort = itemView.findViewById(R.id.tvItemHostPort);
            tvProtocol = itemView.findViewById(R.id.tvItemProtocol);
            btnConnect = itemView.findViewById(R.id.btnProfileConnect);
            btnEdit = itemView.findViewById(R.id.btnProfileEdit);
            btnExport = itemView.findViewById(R.id.btnProfileExport);
            btnDelete = itemView.findViewById(R.id.btnProfileDelete);
        }
    }
}
