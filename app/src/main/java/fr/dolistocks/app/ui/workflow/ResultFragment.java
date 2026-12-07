package fr.dolistocks.app.ui.workflow;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import fr.dolistocks.app.R;
import fr.dolistocks.app.data.demo.DemoStock.StockList;
import fr.dolistocks.app.ui.home.HomeFragment;

import java.util.Map;

/** Présente le résultat du traitement des lignes de chaque inventaire. */
public final class ResultFragment extends WorkflowFragment {
    /** Crée l’écran des résultats d’envoi. */
    public ResultFragment() { super(R.layout.fragment_result); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        LinearLayout rows = view.findViewById(R.id.sent_lists);
        for (Map.Entry<StockList, Map<String, String>> result
                : session.results.entrySet()) {
            TextView header = new TextView(requireContext());
            header.setTextAppearance(requireContext(),
                    android.R.style.TextAppearance_Medium);
            header.setText(result.getKey().heading());
            rows.addView(header);
            for (Map.Entry<String, String> line : result.getValue().entrySet())
                    {
                TextView detail = (TextView) getLayoutInflater()
                        .inflate(R.layout.row_stock_summary, rows, false);
                detail.setText(line.getValue());
                rows.addView(detail);
            }
            StockList list = result.getKey();
            if (session.queue.contains(list) && !list.rejections.isEmpty()) {
                Button correct = new Button(requireContext());
                correct.setText(R.string.correct_rejections);
                correct.setOnClickListener(button -> {
                    session.edit(list);
                    open(ArticlesFragment.class);
                });
                rows.addView(correct);
            }
        }
        view.findViewById(R.id.result_home).setOnClickListener(button ->
                open(HomeFragment.class));
    }
}
