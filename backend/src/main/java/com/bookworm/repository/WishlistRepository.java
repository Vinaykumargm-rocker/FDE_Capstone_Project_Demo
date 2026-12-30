package com.bookworm.repository;

import com.bookworm.entity.Book;
import com.bookworm.entity.User;
import com.bookworm.entity.WishlistItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WishlistRepository extends JpaRepository<WishlistItem, Long> {
    List<WishlistItem> findByUserOrderByIdDesc(User user);

    Optional<WishlistItem> findByUserAndBook(User user, Book book);
}
