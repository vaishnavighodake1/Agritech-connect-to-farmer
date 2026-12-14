
package com.example.krishisetu;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;
import retrofit2.http.PATCH;
import retrofit2.http.Path;



public interface ApiService {

    @POST("login")
    Call<LoginResponse> login(@Body LoginRequest request);

    @POST("register")
    Call<RegisterResponse> register(@Body RegisterRequest request);

    @POST("products")
    Call<AddProductResponse> addProduct(
            @Header("Authorization") String token,
            @Body AddProductRequest request
    );


    @GET("products")
    Call<ProductsResponse> getProducts();

    @GET("products/my")
    Call<ProductsResponse> getMyProducts(
            @Header("Authorization") String token
    );

    @POST("orders")
    Call<PlaceOrderResponse> placeOrder(
            @Header("Authorization") String token,
            @Body PlaceOrderRequest request
    );

    @GET("orders/my")
    Call<MyOrdersResponse> getMyOrders(
            @Header("Authorization") String token
    );

    @GET("orders/farmer")
    Call<MyOrdersResponse> getFarmerOrders(
            @Header("Authorization") String token
    );
    @PATCH("orders/{id}/status")
    Call<UpdateOrderStatusResponse> updateOrderStatus(
            @Path("id") int orderId,
            @Header("Authorization") String token,
            @Body UpdateOrderStatusRequest request
    );
    @POST("chat")
    Call<ChatResponse> sendChatMessage(
            @Header("Authorization") String token,
            @Body ChatRequest request
    );


}
