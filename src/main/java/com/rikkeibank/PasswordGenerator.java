package com.rikkeibank;

import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class PasswordGenerator implements CommandLineRunner {

    @Override
    public void run(String... args) {

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        System.out.println("Admin@123 => " + encoder.encode("Admin@123"));
        System.out.println("Staff@123 => " + encoder.encode("Staff@123"));
        System.out.println("Customer@123 => " + encoder.encode("Customer@123"));
        System.out.println("123456 => " + encoder.encode("123456"));
        System.out.println(
                new BCryptPasswordEncoder().encode("123456")
        );
    }
}