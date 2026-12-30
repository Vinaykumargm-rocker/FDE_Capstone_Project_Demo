package com.bookworm.controller;

import com.bookworm.dto.BookDtos.AuthorResponse;
import com.bookworm.dto.BookDtos.BookDetail;
import com.bookworm.dto.BookDtos.BookSummary;
import com.bookworm.dto.BookDtos.CategoryResponse;
import com.bookworm.dto.BookDtos.PageResponse;
import com.bookworm.dto.BookDtos.ReviewRequest;
import com.bookworm.dto.BookDtos.ReviewResponse;
import com.bookworm.entity.Book;
import com.bookworm.entity.User;
import com.bookworm.service.BookService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Catalogue")
public class BookController {

    private final BookService bookService;

    @GetMapping("/categories")
    public List<CategoryResponse> categories(@AuthenticationPrincipal User user) {
        return bookService.categories(user != null);
    }

    /** Brands (publishers) for the "Browse the brands" step. */
    @GetMapping("/brands")
    public List<String> brands() {
        return bookService.brands();
    }

    @GetMapping("/books")
    public PageResponse<BookSummary> search(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) Book.Format format,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return bookService.search(category, q, language, brand, format, minPrice, maxPrice, sort, page, size,
                user != null);
    }

    @GetMapping("/books/bestsellers")
    public List<BookSummary> bestsellers(@AuthenticationPrincipal User user) {
        return bookService.bestsellers(user != null);
    }

    @GetMapping("/books/new-launches")
    public List<BookSummary> newLaunches(@AuthenticationPrincipal User user) {
        return bookService.newLaunches(user != null);
    }

    @GetMapping("/books/recommended")
    public List<BookSummary> recommended(@AuthenticationPrincipal User user) {
        return bookService.recommended(user);
    }

    @GetMapping("/books/{id}")
    public BookDetail get(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return bookService.get(id, user != null);
    }

    @GetMapping("/books/{id}/related")
    public List<BookSummary> related(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return bookService.related(id, user != null);
    }

    @GetMapping("/books/{id}/cross-sell")
    public List<BookSummary> crossSell(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return bookService.crossSell(id, user != null);
    }

    @GetMapping("/books/{id}/up-sell")
    public List<BookSummary> upSell(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return bookService.upSell(id, user != null);
    }

    @GetMapping("/books/{id}/reviews")
    public List<ReviewResponse> reviews(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return bookService.reviews(id, user != null);
    }

    @PostMapping("/books/{id}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse addReview(@AuthenticationPrincipal User user, @PathVariable Long id,
                                    @Valid @RequestBody ReviewRequest request) {
        return bookService.addReview(user, id, request);
    }

    @GetMapping("/authors")
    public List<AuthorResponse> authors() {
        return bookService.authors();
    }

    @GetMapping("/authors/{id}")
    public AuthorResponse author(@PathVariable Long id) {
        return bookService.author(id);
    }
}
