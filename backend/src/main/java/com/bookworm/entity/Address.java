package com.bookworm.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Address {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private User user;

    private String firstName;
    private String lastName;
    private String addressLine;
    private String email;
    private String city;
    private String pinCode;
    private String phone;
    private String state;
    private String country;

    public String asText() {
        return "%s %s, %s, %s, %s - %s, %s, Phone: %s".formatted(
                firstName, lastName, addressLine, city, state, pinCode, country, phone);
    }
}
