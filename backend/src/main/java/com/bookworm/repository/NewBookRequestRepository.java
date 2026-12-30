package com.bookworm.repository;

import com.bookworm.entity.NewBookRequest;
import com.bookworm.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NewBookRequestRepository extends JpaRepository<NewBookRequest, Long> {

    List<NewBookRequest> findByUserOrderByIdDesc(User user);

    Optional<NewBookRequest> findByIdAndUser(Long id, User user);

    List<NewBookRequest> findAllByOrderByIdDesc();

    List<NewBookRequest> findByStatusOrderByIdDesc(NewBookRequest.Status status);
}
