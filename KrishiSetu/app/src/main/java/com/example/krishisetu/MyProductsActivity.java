
package com.example.krishisetu;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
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

public class MyProductsActivity extends AppCompatActivity {

    private LinearLayout productsContainer;
    private TextView tvMyProductsMessage;
    private Button btnGoAddProduct;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_products);

        productsContainer = findViewById(R.id.productsContainer);
        tvMyProductsMessage = findViewById(R.id.tvMyProductsMessage);
        btnGoAddProduct = findViewById(R.id.btnGoAddProduct);

        btnGoAddProduct.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MyProductsActivity.this,
                    AddProductActivity.class
            );
            startActivity(intent);
        });

        loadMyProducts();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (productsContainer != null) {
            loadMyProducts();
        }
    }

    private void loadMyProducts() {
        SharedPreferences prefs =
                getSharedPreferences("KrishiSetu", MODE_PRIVATE);

        String token = prefs.getString("token", "");

        if (token == null || token.trim().isEmpty()) {
            tvMyProductsMessage.setText(
                    R.string.my_products_login_again);
            return;
        }

        tvMyProductsMessage.setText(
                R.string.my_products_loading);
        productsContainer.removeAllViews();

        ApiClient.getService()
                .getMyProducts("Bearer " + token)
                .enqueue(new Callback<ProductsResponse>() {

                    @Override
                    public void onResponse(
                            Call<ProductsResponse> call,
                            Response<ProductsResponse> response) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (!response.isSuccessful()
                                || response.body() == null) {
                            tvMyProductsMessage.setText(getString(
                                    R.string.my_products_http_error,
                                    response.code()));
                            return;
                        }

                        ProductsResponse result = response.body();

                        if (!result.success) {
                            tvMyProductsMessage.setText(
                                    R.string.my_products_load_failed);
                            return;
                        }

                        List<Product> products = result.products;
                        productsContainer.removeAllViews();

                        if (products == null || products.isEmpty()) {
                            tvMyProductsMessage.setText(
                                    R.string.my_products_empty);
                            return;
                        }

                        tvMyProductsMessage.setText(getString(
                                R.string.my_products_count,
                                products.size()));

                        for (Product product : products) {
                            addProductCard(product);
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<ProductsResponse> call,
                            Throwable t) {

                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        tvMyProductsMessage.setText(
                                R.string.my_products_connection_failed);

                        Toast.makeText(
                                MyProductsActivity.this,
                                R.string.my_products_network_error,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    private void addProductCard(Product product) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(16, 14, 16, 14);
        card.setBackgroundColor(Color.WHITE);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);

        cardParams.setMargins(0, 0, 0, 12);
        card.setLayoutParams(cardParams);

        TextView name = new TextView(this);
        name.setText(product.name != null
                ? product.name
                : getString(R.string.my_products_unnamed));
        name.setTextSize(20);
        name.setTextColor(Color.rgb(36, 92, 53));
        name.setTypeface(null, Typeface.BOLD);

        TextView price = new TextView(this);
        price.setText(getString(
                R.string.my_products_price,
                String.format(Locale.getDefault(), "%.2f",
                        product.price)));
        price.setTextSize(16);
        price.setTextColor(Color.DKGRAY);

        TextView quantity = new TextView(this);
        quantity.setText(getString(
                R.string.my_products_quantity,
                String.format(Locale.getDefault(), "%.2f",
                        product.quantity)));
        quantity.setTextSize(16);
        quantity.setTextColor(Color.DKGRAY);

        card.addView(name);
        card.addView(price);
        card.addView(quantity);

        if (product.description != null
                && !product.description.trim().isEmpty()) {
            TextView description = new TextView(this);
            description.setText(product.description);
            description.setTextSize(14);
            description.setTextColor(Color.GRAY);
            description.setPadding(0, 6, 0, 0);
            card.addView(description);
        }

        productsContainer.addView(card);
    }
}
