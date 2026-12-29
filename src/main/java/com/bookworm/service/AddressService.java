package com.bookworm.service;

import com.bookworm.dto.AddressDtos.AddressRequest;
import com.bookworm.dto.AddressDtos.AddressResponse;
import com.bookworm.entity.Address;
import com.bookworm.entity.User;
import com.bookworm.exception.NotFoundException;
import com.bookworm.repository.AddressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AddressService {

    private static final String DEFAULT_COUNTRY = "India";

    private final AddressRepository addressRepository;

    @Transactional(readOnly = true)
    public List<AddressResponse> list(User user) {
        return addressRepository.findByUserOrderByIdDesc(user).stream().map(AddressResponse::from).toList();
    }

    public AddressResponse create(User user, AddressRequest request) {
        Address address = Address.builder().user(user).build();
        apply(address, request);
        return AddressResponse.from(addressRepository.save(address));
    }

    public AddressResponse update(User user, Long id, AddressRequest request) {
        Address address = find(user, id);
        apply(address, request);
        return AddressResponse.from(address);
    }

    public void delete(User user, Long id) {
        addressRepository.delete(find(user, id));
    }

    private Address find(User user, Long id) {
        return addressRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new NotFoundException("Address not found: " + id));
    }

    private void apply(Address a, AddressRequest r) {
        a.setFirstName(r.firstName().trim());
        a.setLastName(r.lastName().trim());
        a.setAddressLine(r.addressLine().trim());
        a.setEmail(r.email().trim());
        a.setCity(r.city().trim());
        a.setPinCode(r.pinCode());
        a.setPhone(r.phone());
        a.setState(r.state().trim());
        a.setCountry(r.country() == null || r.country().isBlank() ? DEFAULT_COUNTRY : r.country().trim());
    }
}
