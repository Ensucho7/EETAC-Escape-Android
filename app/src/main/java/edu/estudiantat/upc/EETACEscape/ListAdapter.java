package edu.estudiantat.upc.EETACEscape;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

/** Adaptador comú de totes les llistes: cada pantalla hi posa el layout de la fila i com s'omple. */
public class ListAdapter<T> extends RecyclerView.Adapter<ListAdapter.Holder> {
    public interface Binder<T> { void bind(Holder row, T item, int position); }

    private final int layout;
    private final Binder<T> binder;
    private final List<T> rows = new ArrayList<>();

    public ListAdapter(int layout, Binder<T> binder) {
        this.layout = layout;
        this.binder = binder;
    }

    public void setRows(List<T> values) {
        rows.clear();
        rows.addAll(values);
        notifyDataSetChanged();
    }
    @Override public int getItemCount() { return rows.size(); }
    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }
    @Override public void onBindViewHolder(@NonNull Holder row, int position) { binder.bind(row, rows.get(position), position); }

    public static class Holder extends RecyclerView.ViewHolder {
        Holder(View view) { super(view); }
        <V extends View> V find(int id) { return itemView.findViewById(id); }
        TextView text(int id, CharSequence value) {
            TextView t = find(id);
            t.setText(value);
            return t;
        }
    }
}
