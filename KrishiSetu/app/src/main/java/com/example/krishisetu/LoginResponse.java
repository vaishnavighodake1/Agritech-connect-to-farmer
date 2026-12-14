package com.example.krishisetu;

public class LoginResponse {
    public boolean success;
    public String message;
    public String token;
    public User user;

    public static class User {
        public int id;
        public String name;
        public String phone;
        public String role;
        public String language;
    }
}