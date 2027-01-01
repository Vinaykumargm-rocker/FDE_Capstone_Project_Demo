package com.bookworm.dto;

import com.bookworm.entity.Address;
import com.bookworm.validation.IndianState;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AddressDtos {

    private AddressDtos() {
    }

    public record AddressRequest(
            @NotBlank(message = "firstName is required")
            @Size(max = 100, message = "firstName must be at most 100 characters") String firstName,
            @NotBlank(message = "lastName is required")
            @Size(max = 100, message = "lastName must be at most 100 characters") String lastName,
            @NotBlank(message = "addressLine is required")
            @Size(max = 200, message = "addressLine must be at most 200 characters") String addressLine,
            @NotBlank(message = "email is required")
            @Email(message = "email is invalid")
            @Size(max = 254, message = "email must be at most 254 characters") String email,
            @NotBlank(message = "city is required")
            @Size(max = 100, message = "city must be at most 100 characters") String city,
            @NotBlank(message = "pinCode is required")
            @Pattern(regexp = "[1-9]\\d{5}", message = "pinCode must be 6 digits and cannot start with 0") String pinCode,
            @NotBlank(message = "phone is required")
            @Pattern(regexp = "(\\+91)?[6-9]\\d{9}",
                    message = "phone must be a 10-digit Indian mobile number starting with 6-9") String phone,
            @NotBlank(message = "state is required")
            @IndianState String state,
            @Size(max = 100, message = "country must be at most 100 characters") String country) {
    }

    public record AddressResponse(Long id, String firstName, String lastName, String addressLine, String email,
                                  String city, String pinCode, String phone, String state, String country) {
        public static AddressResponse from(Address a) {
            return new AddressResponse(a.getId(), a.getFirstName(), a.getLastName(), a.getAddressLine(),
                    a.getEmail(), a.getCity(), a.getPinCode(), a.getPhone(), a.getState(), a.getCountry());
        }
    }
}
