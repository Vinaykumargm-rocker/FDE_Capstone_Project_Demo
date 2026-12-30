package com.bookworm.service;

import com.bookworm.dto.BookDtos.BookSummary;
import com.bookworm.entity.Book;
import com.bookworm.entity.User;
import com.bookworm.entity.WishlistItem;
import com.bookworm.exception.NotFoundException;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.WishlistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final BookRepository bookRepository;

    @Transactional(readOnly = true)
    public List<BookSummary> list(User user) {
        return wishlistRepository.findByUserOrderByIdDesc(user).stream()
                .map(w -> BookSummary.from(w.getBook())).toList();
    }

    /** Adding a book that is already wishlisted is a no-op. */
    public List<BookSummary> add(User user, Long bookId) {
        Book book = findBook(bookId);
        if (wishlistRepository.findByUserAndBook(user, book).isEmpty()) {
            wishlistRepository.save(WishlistItem.builder().user(user).book(book).build());
        }
        return list(user);
    }

    public List<BookSummary> remove(User user, Long bookId) {
        wishlistRepository.findByUserAndBook(user, findBook(bookId)).ifPresent(wishlistRepository::delete);
        return list(user);
    }

    private Book findBook(Long id) {
        return bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found: " + id));
    }
}
