
package com.example.krishisetu;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MyOrdersActivity extends AppCompatActivity {

    private LinearLayout ordersContainer;
    private TextView tvOrdersMessage;
    private Button btnRefreshOrders;
    private String token;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_orders);

        ordersContainer = findViewById(R.id.ordersContainer);
        tvOrdersMessage = findViewById(R.id.tvOrdersMessage);
        btnRefreshOrders = findViewById(R.id.btnRefreshOrders);

        SharedPreferences prefs =
                getSharedPreferences("KrishiSetu", MODE_PRIVATE);
        token = prefs.getString("token", "");

        btnRefreshOrders.setOnClickListener(v -> loadOrders());

        loadOrders();
    }

    private void loadOrders() {
        if (token == null || token.trim().isEmpty()) {
            tvOrdersMessage.setText(R.string.orders_login_again);
            tvOrdersMessage.setVisibility(View.VISIBLE);
            ordersContainer.removeAllViews();
            return;
        }

        tvOrdersMessage.setVisibility(View.VISIBLE);
        tvOrdersMessage.setText(R.string.orders_loading);
        ordersContainer.removeAllViews();
        btnRefreshOrders.setEnabled(false);

        ApiClient.getService().getMyOrders("Bearer " + token)
                .enqueue(new Callback<MyOrdersResponse>() {

                    @Override
                    public void onResponse(
                            Call<MyOrdersResponse> call,
                            Response<MyOrdersResponse> response) {

                        if (isFinishing() || isDestroyed()) return;

                        btnRefreshOrders.setEnabled(true);

                        if (!response.isSuccessful()) {
                            tvOrdersMessage.setVisibility(View.VISIBLE);

                            if (response.code() == 401
                                    || response.code() == 403) {
                                tvOrdersMessage.setText(
                                        R.string.orders_session_expired);
                            } else {
                                tvOrdersMessage.setText(getString(
                                        R.string.orders_http_error,
                                        response.code()));
                            }
                            return;
                        }

                        MyOrdersResponse result = response.body();

                        if (result == null || !result.success) {
                            tvOrdersMessage.setVisibility(View.VISIBLE);
                            tvOrdersMessage.setText(
                                    R.string.orders_load_failed);
                            return;
                        }

                        List<MyOrdersResponse.OrderItem> orders =
                                result.orders;

                        if (orders == null || orders.isEmpty()) {
                            tvOrdersMessage.setVisibility(View.VISIBLE);
                            tvOrdersMessage.setText(
                                    R.string.orders_empty);
                            return;
                        }

                        tvOrdersMessage.setVisibility(View.GONE);

                        for (MyOrdersResponse.OrderItem order : orders) {
                            addOrderCard(order);
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<MyOrdersResponse> call,
                            Throwable t) {

                        if (isFinishing() || isDestroyed()) return;

                        btnRefreshOrders.setEnabled(true);
                        tvOrdersMessage.setVisibility(View.VISIBLE);
                        tvOrdersMessage.setText(
                                R.string.orders_network_error);
                    }
                });
    }

    private void addOrderCard(MyOrdersResponse.OrderItem order) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 16, 18, 16);
        card.setBackgroundColor(Color.WHITE);
        card.setElevation(4f);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);

        cardParams.setMargins(0, 0, 0, 16);
        card.setLayoutParams(cardParams);

        TextView tvProduct = new TextView(this);
        tvProduct.setText(
                order.product_name != null
                        ? order.product_name
                        : getString(R.string.orders_product));
        tvProduct.setTextSize(20);
        tvProduct.setTypeface(null, Typeface.BOLD);
        tvProduct.setTextColor(Color.rgb(27, 94, 32));
        card.addView(tvProduct);

        addDetail(card, getString(
                R.string.orders_id, order.id));

        addDetail(card, getString(
                R.string.orders_farmer, safe(order.farmer_name)));

        addDetail(card, getString(
                R.string.orders_quantity,
                String.valueOf(order.quantity)));

        addDetail(card, getString(
                R.string.orders_unit_price,
                String.format(Locale.getDefault(), "%.2f",
                        order.unit_price)));

        addDetail(card, getString(
                R.string.orders_total,
                String.format(Locale.getDefault(), "%.2f",
                        order.total_amount)));

        TextView tvStatus = new TextView(this);
        tvStatus.setText(getString(
                R.string.orders_status, safe(order.status)
                        .toUpperCase(Locale.ROOT)));
        tvStatus.setTextSize(15);
        tvStatus.setTypeface(null, Typeface.BOLD);
        tvStatus.setTextColor(Color.rgb(230, 126, 34));
        tvStatus.setPadding(0, 10, 0, 0);
        card.addView(tvStatus);

        addDetail(card, getString(
                R.string.orders_date, safe(order.created_at)));

        ordersContainer.addView(card);
    }

    private void addDetail(LinearLayout parent, String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(15);
        view.setTextColor(Color.DKGRAY);
        view.setPadding(0, 6, 0, 0);
        parent.addView(view);
    }

    private String safe(String value) {
        return value == null || value.trim().isEmpty()
                ? getString(R.string.orders_not_available)
                : value;
    }
}
