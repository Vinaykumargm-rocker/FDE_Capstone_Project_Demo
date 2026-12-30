package com.bookworm.controller;

import com.bookworm.dto.BookDtos.AdminBookResponse;
import com.bookworm.dto.BookDtos.AuthorRequest;
import com.bookworm.dto.BookDtos.AuthorResponse;
import com.bookworm.dto.BookDtos.BookDetail;
import com.bookworm.dto.BookDtos.BookRequest;
import com.bookworm.dto.BookDtos.CategoryRequest;
import com.bookworm.dto.BookDtos.CategoryResponse;
import com.bookworm.dto.NewBookRequestDtos.Response;
import com.bookworm.dto.NewBookRequestDtos.Review;
import com.bookworm.entity.NewBookRequest;
import com.bookworm.service.AdminService;
import com.bookworm.service.NewBookRequestService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Catalogue maintenance; SecurityConfig restricts /api/admin/** to the ADMIN role. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin")
public class AdminController {

    private final AdminService adminService;
    private final NewBookRequestService bookRequestService;

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse createCategory(@Valid @RequestBody CategoryRequest request) {
        return adminService.createCategory(request);
    }

    @PutMapping("/categories/{id}")
    public CategoryResponse updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return adminService.updateCategory(id, request);
    }

    @PostMapping("/authors")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthorResponse createAuthor(@Valid @RequestBody AuthorRequest request) {
        return adminService.createAuthor(request);
    }

    @PutMapping("/authors/{id}")
    public AuthorResponse updateAuthor(@PathVariable Long id, @Valid @RequestBody AuthorRequest request) {
        return adminService.updateAuthor(id, request);
    }

    @GetMapping("/books")
    public List<AdminBookResponse> listAllBooks() {
        return adminService.listBooks();
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookDetail createBook(@Valid @RequestBody BookRequest request) {
        return adminService.createBook(request);
    }

    @PutMapping("/books/{id}")
    public BookDetail updateBook(@PathVariable Long id, @Valid @RequestBody BookRequest request) {
        return adminService.updateBook(id, request);
    }

    @GetMapping("/book-requests")
    public List<Response> listBookRequests(@RequestParam(required = false) NewBookRequest.Status status) {
        return bookRequestService.listAll(status);
    }

    @PutMapping("/book-requests/{id}")
    public Response reviewBookRequest(@PathVariable Long id, @Valid @RequestBody Review review) {
        return bookRequestService.review(id, review);
    }
}