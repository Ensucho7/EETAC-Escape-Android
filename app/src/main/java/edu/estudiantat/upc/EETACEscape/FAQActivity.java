package edu.estudiantat.upc.EETACEscape;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FAQActivity extends AppCompatActivity {
    private final ListAdapter adapter = new ListAdapter();
    private ProgressBar progress;
    private TextView status;
    private View retry;
    private Call<List<FAQ>> request;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_faq);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        RecyclerView recycler = findViewById(R.id.recyclerFAQs);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);
        progress = findViewById(R.id.requestProgress);
        status = findViewById(R.id.faqStatus);
        retry = findViewById(R.id.buttonRetry);
        retry.setOnClickListener(v -> loadFAQs());
        findViewById(R.id.buttonBack).setOnClickListener(v -> finish());
        loadFAQs();
    }

    private void loadFAQs() {
        progress.setVisibility(View.VISIBLE);
        status.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        request = RetrofitClient.getApiService().getFAQs();
        request.enqueue(new Callback<List<FAQ>>() {
            @Override public void onResponse(Call<List<FAQ>> call, Response<List<FAQ>> response) {
                if (call.isCanceled()) return;
                progress.setVisibility(View.INVISIBLE);
                List<FAQ> faqs = response.body();
                if (!response.isSuccessful() || faqs == null) {
                    showError(getString(R.string.faq_error, response.code()));
                } else if (faqs.isEmpty()) {
                    status.setText(R.string.faq_empty);
                    status.setVisibility(View.VISIBLE);
                } else {
                    List<ListAdapter.Row> rows = new ArrayList<>();
                    for (FAQ faq : faqs) {
                        String detail = faq.getAnswer() + "\n\n" + faq.getSender() + " · " + faq.getDate();
                        rows.add(new ListAdapter.Row(faq.getQuestion(), detail, "", null, "", String.valueOf(rows.size() + 1)));
                    }
                    adapter.setRows(rows);
                }
            }

            @Override public void onFailure(Call<List<FAQ>> call, Throwable error) {
                if (!call.isCanceled()) showError(getString(R.string.faq_connection_error));
            }
        });
    }

    private void showError(String message) {
        progress.setVisibility(View.INVISIBLE);
        status.setText(message);
        status.setVisibility(View.VISIBLE);
        retry.setVisibility(View.VISIBLE);
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
