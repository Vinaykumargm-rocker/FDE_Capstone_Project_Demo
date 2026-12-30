package com.bookworm.controller;

import com.bookworm.dto.AddressDtos.AddressRequest;
import com.bookworm.dto.AddressDtos.AddressResponse;
import com.bookworm.entity.User;
import com.bookworm.service.AddressService;
import com.bookworm.validation.IndianStateValidator;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
@Tag(name = "Addresses")
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public List<AddressResponse> list(@AuthenticationPrincipal User user) {
        return addressService.list(user);
    }

    /** The states and union territories the {@code state} field accepts, for the address form dropdown. */
    @GetMapping("/states")
    public List<String> states() {
        return IndianStateValidator.STATES;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AddressResponse create(@AuthenticationPrincipal User user, @Valid @RequestBody AddressRequest request) {
        return addressService.create(user, request);
    }

    @PutMapping("/{id}")
    public AddressResponse update(@AuthenticationPrincipal User user, @PathVariable Long id,
                                  @Valid @RequestBody AddressRequest request) {
        return addressService.update(user, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        addressService.delete(user, id);
    }
}
