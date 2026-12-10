package edu.estudiantat.upc.EETACEscape;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ListAdapter extends RecyclerView.Adapter<ListAdapter.Holder> {
    public static class Row {
        final String title, detail, action;
        final Runnable click;
        final String artwork;
        final String badge;
        public Row(String title, String detail, String action, Runnable click) {
            this(title, detail, action, click, "", "");
        }
        public Row(String title, String detail, String action, Runnable click, String artwork, String badge) {
            this.artwork = artwork;
            this.badge = badge;
            this.title = title;
            this.detail = detail;
            this.action = action;
            this.click = click;
        }
    }
    private final List<Row> rows = new ArrayList<>();
    private boolean enabled = true;
    public void setRows(List<Row> values) {
        rows.clear();
        rows.addAll(values);
        notifyDataSetChanged();
    }
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        notifyDataSetChanged();
    }
    @Override public Holder onCreateViewHolder(ViewGroup parent, int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_list, parent, false));
    }
    @Override public void onBindViewHolder(Holder holder, int position) {
        Row row = rows.get(position);
        holder.title.setText(row.title);
        holder.image.setImageResource(artworkFor(row.artwork));
        holder.image.setVisibility(row.badge.isEmpty() ? View.VISIBLE : View.GONE);
        holder.badge.setVisibility(row.badge.isEmpty() ? View.GONE : View.VISIBLE);
        holder.badge.setText(row.badge);
        holder.itemView.setAlpha(enabled ? 1f : 0.65f);
        holder.detail.setText(row.detail);
        holder.action.setVisibility(row.click == null ? View.GONE : View.VISIBLE);
        holder.action.setText(row.action);
        holder.action.setEnabled(enabled);
        holder.action.setOnClickListener(v -> { if (enabled && row.click != null) row.click.run(); });
    }
    @Override public int getItemCount() { return rows.size(); }
    private static int artworkFor(String key) {
        String value = key.toUpperCase(Locale.ROOT);
        if (value.contains("CAFE") || value.contains("CAFÉ")) return R.drawable.art_cafe;
        if (value.contains("CASC")) return R.drawable.art_casc;
        if (value.contains("PISTA") || value.contains("PISTE")) return R.drawable.art_pista;
        return R.drawable.art_fragment;
    }
    static class Holder extends RecyclerView.ViewHolder {
        final TextView title, detail, badge;
        final ImageView image;
        final Button action;
        Holder(View view) {
            super(view);
            image = view.findViewById(R.id.rowImage);
            badge = view.findViewById(R.id.rowBadge);
            title = view.findViewById(R.id.rowTitle);
            detail = view.findViewById(R.id.rowDetail);
            action = view.findViewById(R.id.rowAction);
        }
    }
}
