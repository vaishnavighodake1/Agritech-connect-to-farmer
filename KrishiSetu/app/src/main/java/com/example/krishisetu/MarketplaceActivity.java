
package com.example.krishisetu;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MarketplaceActivity extends AppCompatActivity {

    private LinearLayout productsContainer;
    private TextView tvEmpty;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_marketplace);

        productsContainer = findViewById(R.id.productsContainer);
        tvEmpty = findViewById(R.id.tvEmpty);

        loadProducts();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (productsContainer != null) {
            loadProducts();
        }
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void loadProducts() {
        tvEmpty.setText(R.string.market_loading);
        tvEmpty.setVisibility(View.VISIBLE);

        ApiClient.getService().getProducts()
                .enqueue(new Callback<ProductsResponse>() {
                    @Override
                    public void onResponse(
                            Call<ProductsResponse> call,
                            Response<ProductsResponse> response) {

                        if (isFinishing() || isDestroyed()) return;

                        productsContainer.removeAllViews();
                        ProductsResponse result = response.body();

                        if (response.isSuccessful()
                                && result != null
                                && result.success
                                && result.products != null
                                && !result.products.isEmpty()) {

                            tvEmpty.setVisibility(View.GONE);

                            for (Product product : result.products) {
                                addProductCard(product);
                            }
                        } else {
                            tvEmpty.setVisibility(View.VISIBLE);
                            tvEmpty.setText(R.string.market_no_products);
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<ProductsResponse> call,
                            Throwable t) {

                        if (isFinishing() || isDestroyed()) return;

                        tvEmpty.setVisibility(View.VISIBLE);
                        tvEmpty.setText(R.string.market_load_error);

                        showMessage(getString(R.string.market_network_error));
                    }
                });
    }

    private void addProductCard(Product product) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(32, 24, 32, 24);
        card.setBackgroundColor(0xFFE8F5E9);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);

        params.setMargins(0, 0, 0, 24);
        card.setLayoutParams(params);

        TextView name = new TextView(this);
        name.setText(product.name == null
                ? getString(R.string.market_product)
                : product.name);
        name.setTextSize(20);
        name.setTextColor(0xFF1B5E20);
        name.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView price = new TextView(this);
        price.setText(getString(
                R.string.market_price,
                String.format(Locale.getDefault(), "%.2f", product.price)));
        price.setTextSize(16);

        TextView quantity = new TextView(this);
        quantity.setText(getString(
                R.string.market_quantity,
                String.format(Locale.getDefault(), "%.2f", product.quantity)));
        quantity.setTextSize(16);

        TextView farmer = new TextView(this);
        farmer.setText(getString(
                R.string.market_farmer,
                product.farmer_name == null
                        ? getString(R.string.market_local_farmer)
                        : product.farmer_name));
        farmer.setTextSize(14);

        TextView description = new TextView(this);
        description.setText(
                product.description == null
                        || product.description.trim().isEmpty()
                        ? getString(R.string.market_no_description)
                        : product.description);
        description.setTextSize(14);

        Button btnOrder = new Button(this);
        btnOrder.setText(R.string.market_place_order);
        btnOrder.setOnClickListener(v -> showOrderDialog(product));

        card.addView(name);
        card.addView(price);
        card.addView(quantity);
        card.addView(farmer);
        card.addView(description);
        card.addView(btnOrder);

        productsContainer.addView(card);
    }

    private void showOrderDialog(Product product) {
        if (product.quantity <= 0) {
            showMessage(getString(R.string.market_out_of_stock));
            return;
        }

        EditText quantityInput = new EditText(this);
        quantityInput.setHint(R.string.market_enter_quantity);
        quantityInput.setInputType(
                InputType.TYPE_CLASS_NUMBER
                        | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        LinearLayout dialogLayout = new LinearLayout(this);
        dialogLayout.setOrientation(LinearLayout.VERTICAL);
        dialogLayout.setPadding(48, 16, 48, 8);
        dialogLayout.addView(quantityInput);

        new AlertDialog.Builder(this)
                .setTitle(getString(
                        R.string.market_order_title,
                        product.name == null
                                ? getString(R.string.market_product)
                                : product.name))
                .setMessage(getString(
                        R.string.market_order_details,
                        String.format(Locale.getDefault(), "%.2f", product.price),
                        String.format(Locale.getDefault(), "%.2f", product.quantity)))
                .setView(dialogLayout)
                .setNegativeButton(R.string.market_cancel,
                        (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.market_continue,
                        (dialog, which) -> {
                            String input = quantityInput.getText()
                                    .toString().trim();

                            if (input.isEmpty()) {
                                showMessage(getString(
                                        R.string.market_enter_quantity));
                                return;
                            }

                            try {
                                double requestedQuantity =
                                        Double.parseDouble(input);

                                if (!Double.isFinite(requestedQuantity)
                                        || requestedQuantity <= 0
                                        || requestedQuantity > product.quantity) {
                                    showMessage(getString(
                                            R.string.market_invalid_quantity));
                                    return;
                                }

                                double total =
                                        product.price * requestedQuantity;

                                new AlertDialog.Builder(this)
                                        .setTitle(R.string.market_confirm_order)
                                        .setMessage(getString(
                                                R.string.market_confirm_details,
                                                product.name,
                                                String.format(
                                                        Locale.getDefault(),
                                                        "%.2f",
                                                        requestedQuantity),
                                                String.format(
                                                        Locale.getDefault(),
                                                        "%.2f",
                                                        total)))
                                        .setNegativeButton(
                                                R.string.market_cancel, null)
                                        .setPositiveButton(
                                                R.string.market_place_order,
                                                (confirmDialog, confirmWhich) ->
                                                        submitOrder(
                                                                product,
                                                                requestedQuantity))
                                        .show();

                            } catch (NumberFormatException e) {
                                showMessage(getString(
                                        R.string.market_invalid_number));
                            }
                        })
                .show();
    }

    private void submitOrder(Product product, double quantity) {
        SharedPreferences prefs =
                getSharedPreferences("KrishiSetu", MODE_PRIVATE);

        String token = prefs.getString("token", "");
        String role = prefs.getString("role", "");

        if (token.isEmpty()) {
            showMessage(getString(R.string.market_login_again));
            return;
        }

        if (!"buyer".equalsIgnoreCase(role)) {
            showMessage(getString(R.string.market_buyer_required));
            return;
        }

        PlaceOrderRequest request =
                new PlaceOrderRequest(product.id, quantity);

        showMessage(getString(R.string.market_placing_order));

        ApiClient.getService()
                .placeOrder("Bearer " + token, request)
                .enqueue(new Callback<PlaceOrderResponse>() {

                    @Override
                    public void onResponse(
                            Call<PlaceOrderResponse> call,
                            Response<PlaceOrderResponse> response) {

                        if (isFinishing() || isDestroyed()) return;

                        PlaceOrderResponse result = response.body();

                        if (response.isSuccessful()
                                && result != null
                                && result.success) {

                            showMessage(getString(
                                    R.string.market_order_success));

                            loadProducts();

                        } else {
                            int messageId;

                            if (response.code() == 401
                                    || response.code() == 403) {
                                messageId = R.string.market_login_expired;
                            } else if (response.code() == 400) {
                                messageId = R.string.market_stock_error;
                            } else {
                                messageId = R.string.market_order_failed;
                            }

                            showMessage(getString(messageId));
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<PlaceOrderResponse> call,
                            Throwable t) {

                        if (isFinishing() || isDestroyed()) return;

                        showMessage(getString(
                                R.string.market_network_error));
                    }
                });
    }
}
