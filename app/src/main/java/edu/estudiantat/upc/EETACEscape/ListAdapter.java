package edu.estudiantat.upc.EETACEscape;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class ListAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    public static final int ROW = 0, CARD = 1;

    public static class Row {
        final String title, detail, action;
        final Runnable click;
        final String artwork;
        final String badge;
        int type = ROW;
        String score = "";
        boolean highlight;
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
        /** Targeta gran de la botiga; badge conté el preu. */
        Row card() { type = CARD; return this; }
        Row score(String value) { score = value; return this; }
        Row highlight(boolean value) { highlight = value; return this; }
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
    @Override public int getItemViewType(int position) { return rows.get(position).type; }
    @Override public int getItemCount() { return rows.size(); }

    @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int type) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (type == CARD) return new CardHolder(inflater.inflate(R.layout.item_card, parent, false));
        return new Holder(inflater.inflate(R.layout.item_list, parent, false));
    }

    @Override public void onBindViewHolder(RecyclerView.ViewHolder vh, int position) {
        Row row = rows.get(position);
        if (vh instanceof CardHolder) {
            CardHolder h = (CardHolder) vh;
            h.title.setText(row.title);
            h.detail.setText(row.detail);
            h.art.setImageResource(Ui.artFor(row.artwork));
            h.price.setText(row.badge);
            bindAction(h.action, row);
            return;
        }
        Holder h = (Holder) vh;
        h.title.setText(row.title);
        h.detail.setText(row.detail);
        h.detail.setVisibility(row.detail == null || row.detail.isEmpty() ? View.GONE : View.VISIBLE);
        boolean hasArt = row.artwork != null && !row.artwork.isEmpty();
        boolean hasBadge = row.badge != null && !row.badge.isEmpty();
        h.artBox.setVisibility(hasArt || hasBadge ? View.VISIBLE : View.GONE);
        h.image.setVisibility(hasArt && !hasBadge ? View.VISIBLE : View.GONE);
        if (hasArt) h.image.setImageResource(Ui.artFor(row.artwork));
        h.badge.setVisibility(hasBadge ? View.VISIBLE : View.GONE);
        h.badge.setText(row.badge);
        h.score.setVisibility(row.score.isEmpty() ? View.GONE : View.VISIBLE);
        h.score.setText(row.score);
        h.itemView.setBackgroundResource(row.highlight ? R.drawable.bg_me : R.drawable.bg_row);
        int titleColor = ContextCompat.getColor(h.itemView.getContext(), row.highlight ? R.color.accent_strong : R.color.ink);
        h.title.setTextColor(titleColor);
        bindAction(h.action, row);
    }

    private void bindAction(Button action, Row row) {
        action.setVisibility(row.click == null ? View.GONE : View.VISIBLE);
        action.setText(row.action);
        action.setEnabled(enabled);
        action.setAlpha(enabled ? 1f : 0.6f);
        action.setOnClickListener(v -> { if (enabled && row.click != null) row.click.run(); });
    }

    static class Holder extends RecyclerView.ViewHolder {
        final TextView title, detail, badge, score;
        final ImageView image;
        final View artBox;
        final Button action;
        Holder(View view) {
            super(view);
            artBox = view.findViewById(R.id.rowArtBox);
            image = view.findViewById(R.id.rowImage);
            badge = view.findViewById(R.id.rowBadge);
            title = view.findViewById(R.id.rowTitle);
            detail = view.findViewById(R.id.rowDetail);
            score = view.findViewById(R.id.rowScore);
            action = view.findViewById(R.id.rowAction);
        }
    }
    static class CardHolder extends RecyclerView.ViewHolder {
        final TextView title, detail, price;
        final ImageView art;
        final Button action;
        CardHolder(View view) {
            super(view);
            art = view.findViewById(R.id.cardArt);
            title = view.findViewById(R.id.cardTitle);
            detail = view.findViewById(R.id.cardDetail);
            price = view.findViewById(R.id.cardPrice);
            action = view.findViewById(R.id.cardAction);
        }
    }
}
