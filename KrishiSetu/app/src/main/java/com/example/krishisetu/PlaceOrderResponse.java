
package com.example.krishisetu;

public class PlaceOrderResponse {
    public boolean success;
    public String message;
    public Order order;

    public static class Order {
        public int id;
        public int productId;
        public double quantity;
        public double unitPrice;
        public double totalAmount;
        public String status;
    }
}
