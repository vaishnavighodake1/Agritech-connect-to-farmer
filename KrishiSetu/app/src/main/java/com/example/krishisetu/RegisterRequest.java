
package com.example.krishisetu;

public class RegisterRequest {
    public String name;
    public String phone;
    public String password;
    public String role;
    public String language;

    public RegisterRequest(String name, String phone,
                           String password, String role,
                           String language) {
        this.name = name;
        this.phone = phone;
        this.password = password;
        this.role = role;
        this.language = language;
    }
}
