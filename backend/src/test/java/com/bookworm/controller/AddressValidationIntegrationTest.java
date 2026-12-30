package com.bookworm.controller;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AddressValidationIntegrationTest extends ApiTestSupport {

    private Map<String, String> address(String key, String value) {
        Map<String, String> a = new HashMap<>(Map.of("firstName", "Asha", "lastName", "Rao",
                "addressLine", "12 MG Road", "email", "asha@example.com", "city", "Bengaluru",
                "pinCode", "560001", "phone", "9876543210", "state", "Karnataka"));
        a.put(key, value);
        return a;
    }

    @Test
    void listsAll36StatesAndUnionTerritories() throws Exception {
        String token = register();
        send(get("/api/addresses/states"), token, null).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(36)))
                .andExpect(jsonPath("$", hasItem("Delhi")))
                .andExpect(jsonPath("$", hasItem("Ladakh")));
    }

    @Test
    void acceptsUnionTerritoryAndPlus91Phone() throws Exception {
        String token = register();
        send(post("/api/addresses"), token, address("state", "Delhi")).andExpect(status().isCreated());
        send(post("/api/addresses"), token, address("phone", "+919876543210")).andExpect(status().isCreated());
    }

    @Test
    void rejectsUnknownState() throws Exception {
        send(post("/api/addresses"), register(), address("state", "Karnatka")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.state").exists());
    }

    @Test
    void rejectsPinCodeStartingWithZero() throws Exception {
        send(post("/api/addresses"), register(), address("pinCode", "060001")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.pinCode").exists());
    }

    @Test
    void rejectsNonMobilePhone() throws Exception {
        String token = register();
        send(post("/api/addresses"), token, address("phone", "1234567890")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.phone").exists());
        send(post("/api/addresses"), token, address("phone", "98765432101")).andExpect(status().isBadRequest());
    }
}
