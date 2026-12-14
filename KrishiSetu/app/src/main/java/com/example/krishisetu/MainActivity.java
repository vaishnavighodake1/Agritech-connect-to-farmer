
package com.example.krishisetu;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private String userRole;
    private String userName;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        userRole = getIntent().getStringExtra("role");
        userName = getIntent().getStringExtra("name");

        if (userRole == null) userRole = "buyer";
        if (userName == null) userName = "User";

        TextView tvWelcome = findViewById(R.id.tvWelcome);
        TextView tvRole = findViewById(R.id.tvRole);

        Button btnProducts = findViewById(R.id.btnProducts);
        Button btnAddProduct = findViewById(R.id.btnAddProduct);
        Button btnOrders = findViewById(R.id.btnOrders);
        Button btnWeather = findViewById(R.id.btnWeather);
        Button btnExpertAdvice = findViewById(R.id.btnExpertAdvice);
        Button btnAi = findViewById(R.id.btnAi);
        Button btnLogout = findViewById(R.id.btnLogout);

        // Welcome message
        tvWelcome.setText(getString(R.string.home_welcome)
                + ", " + userName + "!");

        // Dashboard according to user role
        if ("farmer".equalsIgnoreCase(userRole)) {

            tvRole.setText(getString(R.string.dashboard_farmer));
            btnProducts.setText(getString(R.string.my_farm_products));
            btnAddProduct.setVisibility(View.VISIBLE);

        } else if ("admin".equalsIgnoreCase(userRole)) {

            tvRole.setText(getString(R.string.dashboard_admin));
            btnProducts.setText(getString(R.string.manage_products));
            btnAddProduct.setVisibility(View.GONE);

        } else {

            tvRole.setText(getString(R.string.dashboard_buyer));
            btnProducts.setText(getString(R.string.home_browse_products));
            btnAddProduct.setVisibility(View.GONE);
        }

        // Products
        btnProducts.setOnClickListener(v -> {
            if ("farmer".equalsIgnoreCase(userRole)) {
                startActivity(new Intent(
                        MainActivity.this,
                        MyProductsActivity.class
                ));
            } else if ("buyer".equalsIgnoreCase(userRole)) {
                startActivity(new Intent(
                        MainActivity.this,
                        MarketplaceActivity.class
                ));
            } else if ("admin".equalsIgnoreCase(userRole)) {
                showMessage(getString(R.string.admin_products_message));
            }
        });

        // Add product
        btnAddProduct.setOnClickListener(v -> {
            if ("farmer".equalsIgnoreCase(userRole)) {
                startActivity(new Intent(
                        MainActivity.this,
                        AddProductActivity.class
                ));
            }
        });

        // Orders
        btnOrders.setOnClickListener(v -> {
            if ("buyer".equalsIgnoreCase(userRole)) {
                startActivity(new Intent(
                        MainActivity.this,
                        MyOrdersActivity.class
                ));
            } else if ("farmer".equalsIgnoreCase(userRole)) {
                startActivity(new Intent(
                        MainActivity.this,
                        FarmerOrdersActivity.class
                ));
            }
        });

        // Weather and crop suggestions
        btnWeather.setOnClickListener(v -> {
            startActivity(new Intent(
                    MainActivity.this,
                    WeatherCropActivity.class
            ));
        });
        // Expert Advice
        btnExpertAdvice.setOnClickListener(v -> {
            startActivity(new Intent(
                    MainActivity.this,
                    CropDoctorActivity.class
            ));
        });

        // AI farming chatbot
        btnAi.setOnClickListener(v -> {
            startActivity(new Intent(
                    MainActivity.this,
                    AIChatbotActivity.class
            ));
        });

        // Logout
        btnLogout.setOnClickListener(v -> {
            getSharedPreferences("KrishiSetu", MODE_PRIVATE)
                    .edit()
                    .remove("token")
                    .apply();

            Intent intent = new Intent(
                    MainActivity.this,
                    LoginActivity.class
            );

            intent.setFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK
            );

            startActivity(intent);
            finish();
        });
    }

    private void showMessage(String message) {
        android.widget.Toast.makeText(
                this,
                message,
                android.widget.Toast.LENGTH_SHORT
        ).show();
    }
}
