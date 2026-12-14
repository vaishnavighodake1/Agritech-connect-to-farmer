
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
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class FarmerOrdersActivity extends AppCompatActivity {

    private LinearLayout ordersContainer;
    private TextView tvMessage;
    private Button btnRefresh;
    private String token;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_farmer_orders);

        ordersContainer = findViewById(R.id.farmerOrdersContainer);
        tvMessage = findViewById(R.id.tvFarmerOrdersMessage);
        btnRefresh = findViewById(R.id.btnRefreshFarmerOrders);

        SharedPreferences prefs =
                getSharedPreferences("KrishiSetu", MODE_PRIVATE);
        token = prefs.getString("token", "");

        btnRefresh.setOnClickListener(v -> loadFarmerOrders());
        loadFarmerOrders();
    }

    private void loadFarmerOrders() {
        if (token == null || token.trim().isEmpty()) {
            tvMessage.setVisibility(View.VISIBLE);
            tvMessage.setText(R.string.farmer_orders_login_again);
            ordersContainer.removeAllViews();
            return;
        }

        btnRefresh.setEnabled(false);
        tvMessage.setVisibility(View.VISIBLE);
        tvMessage.setText(R.string.farmer_orders_loading);
        ordersContainer.removeAllViews();

        ApiClient.getService()
                .getFarmerOrders("Bearer " + token)
                .enqueue(new Callback<MyOrdersResponse>() {

                    @Override
                    public void onResponse(
                            Call<MyOrdersResponse> call,
                            Response<MyOrdersResponse> response) {

                        if (isFinishing() || isDestroyed()) return;

                        btnRefresh.setEnabled(true);

                        if (!response.isSuccessful()) {
                            tvMessage.setVisibility(View.VISIBLE);

                            if (response.code() == 401
                                    || response.code() == 403) {
                                tvMessage.setText(
                                        R.string.farmer_orders_session_expired);
                            } else {
                                tvMessage.setText(getString(
                                        R.string.farmer_orders_http_error,
                                        response.code()));
                            }
                            return;
                        }

                        MyOrdersResponse result = response.body();

                        if (result == null || !result.success) {
                            tvMessage.setVisibility(View.VISIBLE);
                            tvMessage.setText(
                                    R.string.farmer_orders_load_failed);
                            return;
                        }

                        List<MyOrdersResponse.OrderItem> orders =
                                result.orders;

                        if (orders == null || orders.isEmpty()) {
                            tvMessage.setVisibility(View.VISIBLE);
                            tvMessage.setText(
                                    R.string.farmer_orders_empty);
                            return;
                        }

                        tvMessage.setVisibility(View.GONE);

                        for (MyOrdersResponse.OrderItem order : orders) {
                            addOrderCard(order);
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<MyOrdersResponse> call,
                            Throwable t) {

                        if (isFinishing() || isDestroyed()) return;

                        btnRefresh.setEnabled(true);
                        tvMessage.setVisibility(View.VISIBLE);
                        tvMessage.setText(
                                R.string.farmer_orders_network_error);

                        Toast.makeText(
                                FarmerOrdersActivity.this,
                                getString(R.string.farmer_orders_error_details,
                                        safe(t.getMessage())),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    private void addOrderCard(MyOrdersResponse.OrderItem order) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 16, 18, 16);
        card.setBackgroundColor(Color.WHITE);
        card.setElevation(4f);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);

        params.setMargins(0, 0, 0, 16);
        card.setLayoutParams(params);

        TextView title = new TextView(this);
        title.setText(
                order.product_name != null
                        ? order.product_name
                        : getString(R.string.farmer_orders_product));
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.rgb(27, 94, 32));
        card.addView(title);

        addDetail(card, getString(
                R.string.farmer_orders_id, order.id));

        addDetail(card, getString(
                R.string.farmer_orders_buyer, safe(order.buyer_name)));

        addDetail(card, getString(
                R.string.farmer_orders_quantity,
                String.valueOf(order.quantity)));

        addDetail(card, getString(
                R.string.farmer_orders_unit_price,
                String.format(Locale.getDefault(), "%.2f",
                        order.unit_price)));

        addDetail(card, getString(
                R.string.farmer_orders_total,
                String.format(Locale.getDefault(), "%.2f",
                        order.total_amount)));

        TextView status = new TextView(this);
        status.setText(getString(
                R.string.farmer_orders_status,
                safe(order.status).toUpperCase(Locale.ROOT)));
        status.setTextSize(15);
        status.setTypeface(null, Typeface.BOLD);
        status.setTextColor(Color.rgb(230, 126, 34));
        status.setPadding(0, 10, 0, 0);
        card.addView(status);

        addDetail(card, getString(
                R.string.farmer_orders_date, safe(order.created_at)));

        Button btnUpdateStatus = new Button(this);
        btnUpdateStatus.setText(getNextStatusButton(order.status));
        btnUpdateStatus.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        Color.rgb(46, 125, 50)));
        btnUpdateStatus.setTextColor(Color.WHITE);

        if ("delivered".equalsIgnoreCase(safe(order.status))) {
            btnUpdateStatus.setText(
                    R.string.farmer_orders_completed);
            btnUpdateStatus.setEnabled(false);

        } else if ("cancelled".equalsIgnoreCase(safe(order.status))) {
            btnUpdateStatus.setText(
                    R.string.farmer_orders_cancelled);
            btnUpdateStatus.setEnabled(false);

        } else {
            btnUpdateStatus.setOnClickListener(v ->
                    updateOrderStatus(order, btnUpdateStatus));
        }

        card.addView(btnUpdateStatus);
        ordersContainer.addView(card);
    }

    private String getNextStatusButton(String status) {
        if (status == null) {
            return getString(R.string.farmer_orders_confirm);
        }

        switch (status.toLowerCase(Locale.ROOT)) {
            case "pending":
                return getString(R.string.farmer_orders_confirm);

            case "confirmed":
                return getString(R.string.farmer_orders_ship);

            case "shipped":
                return getString(R.string.farmer_orders_deliver);

            case "delivered":
                return getString(R.string.farmer_orders_completed);

            case "cancelled":
                return getString(R.string.farmer_orders_cancelled);

            default:
                return getString(R.string.farmer_orders_update_status);
        }
    }

    private void updateOrderStatus(
            MyOrdersResponse.OrderItem order,
            Button button) {

        String current = order.status == null
                ? "" : order.status.toLowerCase(Locale.ROOT);

        String next;

        switch (current) {
            case "pending":
                next = "confirmed";
                break;

            case "confirmed":
                next = "shipped";
                break;

            case "shipped":
                next = "delivered";
                break;

            default:
                Toast.makeText(
                        this,
                        R.string.farmer_orders_no_further_update,
                        Toast.LENGTH_SHORT
                ).show();
                return;
        }

        button.setEnabled(false);

        UpdateOrderStatusRequest request =
                new UpdateOrderStatusRequest(next);

        ApiClient.getService().updateOrderStatus(
                order.id,
                "Bearer " + token,
                request
        ).enqueue(new Callback<UpdateOrderStatusResponse>() {

            @Override
            public void onResponse(
                    Call<UpdateOrderStatusResponse> call,
                    Response<UpdateOrderStatusResponse> response) {

                if (isFinishing() || isDestroyed()) return;

                button.setEnabled(true);

                UpdateOrderStatusResponse result = response.body();

                if (response.isSuccessful()
                        && result != null
                        && result.success) {

                    Toast.makeText(
                            FarmerOrdersActivity.this,
                            getString(
                                    R.string.farmer_orders_status_updated,
                                    next.toUpperCase(Locale.ROOT)),
                            Toast.LENGTH_SHORT
                    ).show();

                    loadFarmerOrders();

                } else {
                    Toast.makeText(
                            FarmerOrdersActivity.this,
                            getString(
                                    R.string.farmer_orders_update_failed,
                                    response.code()),
                            Toast.LENGTH_LONG
                    ).show();
                }
            }

            @Override
            public void onFailure(
                    Call<UpdateOrderStatusResponse> call,
                    Throwable t) {

                if (isFinishing() || isDestroyed()) return;

                button.setEnabled(true);

                Toast.makeText(
                        FarmerOrdersActivity.this,
                        getString(
                                R.string.farmer_orders_network_error),
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    private void addDetail(LinearLayout parent, String value) {
        TextView detail = new TextView(this);
        detail.setText(value);
        detail.setTextSize(15);
        detail.setTextColor(Color.DKGRAY);
        detail.setPadding(0, 6, 0, 0);
        parent.addView(detail);
    }

    private String safe(String value) {
        return value == null || value.trim().isEmpty()
                ? getString(R.string.farmer_orders_not_available)
                : value;
    }
}
