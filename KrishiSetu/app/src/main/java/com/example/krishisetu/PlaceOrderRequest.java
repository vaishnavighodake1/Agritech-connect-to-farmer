
package com.example.krishisetu;

public class PlaceOrderRequest {
    public int productId;
    public double quantity;

    public PlaceOrderRequest(int productId, double quantity) {
        this.productId = productId;
        this.quantity = quantity;
    }
}
