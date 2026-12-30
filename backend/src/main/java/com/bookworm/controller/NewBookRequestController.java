package com.bookworm.controller;

import com.bookworm.dto.NewBookRequestDtos.Create;
import com.bookworm.dto.NewBookRequestDtos.Response;
import com.bookworm.entity.User;
import com.bookworm.service.NewBookRequestService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** A customer's requests for books the store does not carry (admins review them under /api/admin/book-requests). */
@RestController
@RequestMapping("/api/book-requests")
@RequiredArgsConstructor
@Tag(name = "Book requests")
public class NewBookRequestController {

    private final NewBookRequestService requestService;

    @GetMapping
    public List<Response> listMyBookRequests(@AuthenticationPrincipal User user) {
        return requestService.listMine(user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Response createBookRequest(@AuthenticationPrincipal User user, @Valid @RequestBody Create request) {
        return requestService.create(user, request);
    }

    @GetMapping("/{id}")
    public Response getBookRequest(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return requestService.getMine(user, id);
    }
}
