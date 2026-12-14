
package com.example.krishisetu;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AddProductActivity extends AppCompatActivity {

    private EditText etProductName;
    private EditText etProductPrice;
    private EditText etProductQuantity;
    private EditText etProductDescription;
    private Button btnSaveProduct;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LanguageManager.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_product);

        etProductName = findViewById(R.id.etProductName);
        etProductPrice = findViewById(R.id.etProductPrice);
        etProductQuantity = findViewById(R.id.etProductQuantity);
        etProductDescription = findViewById(R.id.etProductDescription);
        btnSaveProduct = findViewById(R.id.btnSaveProduct);

        btnSaveProduct.setOnClickListener(v -> saveProduct());
    }

    private void showToast(int messageResId, int duration) {
        Toast.makeText(this, messageResId, duration).show();
    }

    private void saveProduct() {
        String name = etProductName.getText().toString().trim();
        String priceText = etProductPrice.getText().toString().trim();
        String quantityText =
                etProductQuantity.getText().toString().trim();
        String description =
                etProductDescription.getText().toString().trim();

        if (name.isEmpty() || priceText.isEmpty()
                || quantityText.isEmpty()) {
            showToast(
                    R.string.add_product_required_fields,
                    Toast.LENGTH_SHORT
            );
            return;
        }

        double price;
        double quantity;

        try {
            price = Double.parseDouble(priceText);
            quantity = Double.parseDouble(quantityText);

            if (!Double.isFinite(price)
                    || !Double.isFinite(quantity)
                    || price <= 0 || quantity <= 0) {
                showToast(
                        R.string.add_product_positive_values,
                        Toast.LENGTH_SHORT
                );
                return;
            }
        } catch (NumberFormatException e) {
            showToast(
                    R.string.add_product_invalid_numbers,
                    Toast.LENGTH_SHORT
            );
            return;
        }

        SharedPreferences prefs =
                getSharedPreferences("KrishiSetu", MODE_PRIVATE);

        String token = prefs.getString("token", "");

        if (token == null || token.trim().isEmpty()) {
            showToast(
                    R.string.add_product_login_again,
                    Toast.LENGTH_LONG
            );
            return;
        }

        AddProductRequest request =
                new AddProductRequest(
                        name, price, quantity, description
                );

        btnSaveProduct.setEnabled(false);
        btnSaveProduct.setText(R.string.add_product_saving);

        ApiClient.getService()
                .addProduct("Bearer " + token, request)
                .enqueue(new Callback<AddProductResponse>() {

                    @Override
                    public void onResponse(
                            Call<AddProductResponse> call,
                            Response<AddProductResponse> response) {

                        btnSaveProduct.setEnabled(true);
                        btnSaveProduct.setText(
                                R.string.add_product_save
                        );

                        if (response.isSuccessful()
                                && response.body() != null
                                && response.body().success) {

                            showToast(
                                    R.string.add_product_success,
                                    Toast.LENGTH_LONG
                            );

                            finish();

                        } else {
                            showToast(
                                    R.string.add_product_save_failed,
                                    Toast.LENGTH_LONG
                            );
                        }
                    }

                    @Override
                    public void onFailure(
                            Call<AddProductResponse> call,
                            Throwable t) {

                        btnSaveProduct.setEnabled(true);
                        btnSaveProduct.setText(
                                R.string.add_product_save
                        );

                        showToast(
                                R.string.add_product_connection_error,
                                Toast.LENGTH_LONG
                        );
                    }
                });
    }
}
