
package com.example.krishisetu;

import java.util.List;

public class MyOrdersResponse {
    public boolean success;
    public String message;
    public List<OrderItem> orders;

    public static class OrderItem {
        public int id;
        public int product_id;
        public String product_name;
        public int farmer_id;
        public String farmer_name;
        public int buyer_id;
        public String buyer_name;
        public double quantity;
        public double unit_price;
        public double total_amount;
        public String status;
        public String created_at;
    }
}
