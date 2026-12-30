package com.bookworm.service;

import com.bookworm.dto.NewBookRequestDtos.Create;
import com.bookworm.dto.NewBookRequestDtos.Response;
import com.bookworm.dto.NewBookRequestDtos.Review;
import com.bookworm.entity.NewBookRequest;
import com.bookworm.entity.User;
import com.bookworm.exception.BadRequestException;
import com.bookworm.exception.NotFoundException;
import com.bookworm.lookup.BookLookup;
import com.bookworm.repository.NewBookRequestRepository;
import com.bookworm.validation.Isbn;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Customers ask for books the store does not carry; admins review the requests. */
@Service
@RequiredArgsConstructor
public class NewBookRequestService {

    private final NewBookRequestRepository requestRepository;
    private final BookLookup bookLookup;

    /**
     * Deliberately not transactional: the Open Library call can be slow and must not hold a database connection.
     * Only the final save runs in a transaction.
     */
    public Response create(User user, Create request) {
        String isbn = request.isbn() == null || request.isbn().isBlank() ? null : Isbn.normalize(request.isbn());
        if (isbn != null && !Isbn.isValid(isbn)) {
            throw new BadRequestException("ISBN is not a valid ISBN-10 or ISBN-13");
        }

        boolean verified = false;
        String note = "No ISBN given, so the book could not be verified";
        if (isbn != null) {
            BookLookup.Result result = bookLookup.lookup(isbn);
            switch (result.outcome()) {
                case FOUND -> {
                    verified = true;
                    note = result.title() == null ? "Found in Open Library" : "Found in Open Library: " + result.title();
                }
                case NOT_FOUND -> note = "ISBN is well-formed but was not found in Open Library";
                case UNAVAILABLE -> note = "Open Library could not be reached, so the book is not verified";
            }
        }
        if (note.length() > 200) {
            note = note.substring(0, 200);
        }

        Instant now = Instant.now();
        NewBookRequest saved = requestRepository.save(NewBookRequest.builder()
                .user(user).title(request.title().trim()).author(request.author().trim()).isbn(isbn)
                .verified(verified).verificationNote(note).status(NewBookRequest.Status.SUBMITTED)
                .createdAt(now).updatedAt(now).build());
        return Response.from(saved);
    }

    @Transactional(readOnly = true)
    public List<Response> listMine(User user) {
        return requestRepository.findByUserOrderByIdDesc(user).stream().map(Response::from).toList();
    }

    @Transactional(readOnly = true)
    public Response getMine(User user, Long id) {
        return requestRepository.findByIdAndUser(id, user).map(Response::from)
                .orElseThrow(() -> new NotFoundException("Book request not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<Response> listAll(NewBookRequest.Status status) {
        List<NewBookRequest> requests = status == null
                ? requestRepository.findAllByOrderByIdDesc()
                : requestRepository.findByStatusOrderByIdDesc(status);
        return requests.stream().map(Response::from).toList();
    }

    @Transactional
    public Response review(Long id, Review review) {
        NewBookRequest request = requestRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Book request not found: " + id));
        request.setStatus(review.status());
        request.setAdminNote(review.adminNote() == null || review.adminNote().isBlank()
                ? null : review.adminNote().trim());
        request.setUpdatedAt(Instant.now());
        requestRepository.flush();
        return Response.from(request);
    }
}
