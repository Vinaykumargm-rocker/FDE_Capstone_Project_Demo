package com.bookworm.repository;

import com.bookworm.entity.Address;
import com.bookworm.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AddressRepository extends JpaRepository<Address, Long> {
    List<Address> findByUserOrderByIdDesc(User user);

    Optional<Address> findByIdAndUser(Long id, User user);
}
