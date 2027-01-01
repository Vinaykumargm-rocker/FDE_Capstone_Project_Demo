package com.bookworm.repository;

import com.bookworm.entity.Book;
import com.bookworm.entity.CartItem;
import com.bookworm.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    List<CartItem> findByUserOrderByIdAsc(User user);

    Optional<CartItem> findByUserAndBook(User user, Book book);

    void deleteByUser(User user);

    void deleteByUserAndBook(User user, Book book);
}
