package com.tnbank.mobile.ui.officer;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.tnbank.mobile.R;
import com.tnbank.mobile.domain.account.AccountDisplayRules;
import com.tnbank.mobile.domain.model.AccountTransaction;

import java.util.ArrayList;
import java.util.List;

/** Compact transaction cards used by the officer customer-inspection screen. */
final class OfficerTransactionAdapter
        extends RecyclerView.Adapter<OfficerTransactionAdapter.TransactionViewHolder> {
    private final List<AccountTransaction> items = new ArrayList<>();

    void submitList(List<AccountTransaction> transactions) {
        items.clear();
        if (transactions != null) items.addAll(transactions);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TransactionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_officer_transaction, parent, false);
        return new TransactionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TransactionViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class TransactionViewHolder extends RecyclerView.ViewHolder {
        private final ImageView icon;
        private final TextView title;
        private final TextView counterparty;
        private final TextView note;
        private final TextView amount;
        private final TextView time;

        TransactionViewHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.transactionIcon);
            title = itemView.findViewById(R.id.transactionTitle);
            counterparty = itemView.findViewById(R.id.transactionCounterparty);
            note = itemView.findViewById(R.id.transactionNote);
            amount = itemView.findViewById(R.id.transactionAmount);
            time = itemView.findViewById(R.id.transactionTime);
        }

        void bind(AccountTransaction transaction) {
            boolean credit = "CREDIT".equalsIgnoreCase(transaction.getDirection());
            int color = ContextCompat.getColor(itemView.getContext(),
                    credit ? R.color.tnbank_success : R.color.tnbank_error);
            String sign = credit ? "+" : "−";
            title.setText(AccountDisplayRules.transactionTypeLabel(transaction.getType()));
            amount.setText(sign + AccountDisplayRules.formatVnd(transaction.getAmountMinor()));
            amount.setTextColor(color);
            icon.setImageTintList(ColorStateList.valueOf(color));
            time.setText(AccountDisplayRules.formatTimestamp(transaction.getCreatedAt()));

            String party = transaction.getCounterpartyName();
            String masked = transaction.getCounterpartyAccountMasked();
            if (party.isEmpty()) party = itemView.getContext().getString(R.string.tnbank_counterparty);
            counterparty.setText(masked.isEmpty() ? party : party + " • " + masked);

            if (transaction.getNote().isEmpty()) {
                note.setVisibility(View.GONE);
            } else {
                note.setText(transaction.getNote());
                note.setVisibility(View.VISIBLE);
            }
        }
    }
}
