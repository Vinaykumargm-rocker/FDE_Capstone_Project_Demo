package com.bookworm.repository;

import com.bookworm.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByBookIdOrderByCreatedAtDesc(Long bookId);

    boolean existsByBookIdAndUserId(Long bookId, Long userId);

    @Query("select avg(r.rating) from Review r where r.book.id = :bookId")
    Double averageRating(@Param("bookId") Long bookId);
}
