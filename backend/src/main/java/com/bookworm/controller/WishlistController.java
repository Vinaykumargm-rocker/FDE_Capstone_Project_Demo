package com.bookworm.controller;

import com.bookworm.dto.BookDtos.BookSummary;
import com.bookworm.entity.User;
import com.bookworm.service.WishlistService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/wishlist")
@RequiredArgsConstructor
@Tag(name = "Wishlist")
public class WishlistController {

    private final WishlistService wishlistService;

    @GetMapping
    public List<BookSummary> list(@AuthenticationPrincipal User user) {
        return wishlistService.list(user);
    }

    @PostMapping("/{bookId}")
    public List<BookSummary> add(@AuthenticationPrincipal User user, @PathVariable Long bookId) {
        return wishlistService.add(user, bookId);
    }

    @DeleteMapping("/{bookId}")
    public List<BookSummary> remove(@AuthenticationPrincipal User user, @PathVariable Long bookId) {
        return wishlistService.remove(user, bookId);
    }
}
