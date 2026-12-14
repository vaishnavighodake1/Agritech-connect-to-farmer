package com.example.krishisetu;

public class AddProductRequest {
    public String name;
        public double price;
        public double quantity;
        public String description;

        public AddProductRequest(
                String name,
                double price,
                double quantity,
                String description) {

            this.name = name;
            this.price = price;
            this.quantity = quantity;
            this.description = description;
        }
    }

