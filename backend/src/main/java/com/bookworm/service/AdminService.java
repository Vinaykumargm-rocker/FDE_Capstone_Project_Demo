package com.bookworm.service;

import com.bookworm.dto.BookDtos.AdminBookResponse;
import com.bookworm.dto.BookDtos.AuthorRequest;
import com.bookworm.dto.BookDtos.AuthorResponse;
import com.bookworm.dto.BookDtos.BookDetail;
import com.bookworm.dto.BookDtos.BookRequest;
import com.bookworm.dto.BookDtos.CategoryRequest;
import com.bookworm.dto.BookDtos.CategoryResponse;
import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.Category;
import com.bookworm.exception.ConflictException;
import com.bookworm.exception.NotFoundException;
import com.bookworm.repository.AuthorRepository;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Catalogue maintenance for the ADMIN role (the "store owner" of the slides). */
@Service
@RequiredArgsConstructor
@Transactional
public class AdminService {

    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;
    private final AuthorRepository authorRepository;

    public CategoryResponse createCategory(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("A category named '" + name + "' already exists");
        }
        return CategoryResponse.from(categoryRepository.save(
                Category.builder().name(name).membersOnly(request.membersOnly()).build()));
    }

    public CategoryResponse updateCategory(Long id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Category not found: " + id));
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("A category named '" + name + "' already exists");
        }
        category.setName(name);
        category.setMembersOnly(request.membersOnly());
        return CategoryResponse.from(category);
    }

    public AuthorResponse createAuthor(AuthorRequest request) {
        return AuthorResponse.from(authorRepository.save(Author.builder()
                .name(request.name().trim()).bio(request.bio()).photoUrl(request.photoUrl()).build()));
    }

    public AuthorResponse updateAuthor(Long id, AuthorRequest request) {
        Author author = authorRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Author not found: " + id));
        author.setName(request.name().trim());
        author.setBio(request.bio());
        author.setPhotoUrl(request.photoUrl());
        return AuthorResponse.from(author);
    }

    @Transactional(readOnly = true)
    public List<AdminBookResponse> listBooks() {
        return bookRepository.findAll(Sort.by("title")).stream().map(AdminBookResponse::from).toList();
    }

    public BookDetail createBook(BookRequest request) {
        Book book = Book.builder().build();
        apply(book, request);
        return BookDetail.from(bookRepository.saveAndFlush(book));
    }

    public BookDetail updateBook(Long id, BookRequest request) {
        Book book = bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found: " + id));
        apply(book, request);
        return BookDetail.from(bookRepository.saveAndFlush(book));
    }

    private void apply(Book book, BookRequest request) {
        Author author = authorRepository.findById(request.authorId())
                .orElseThrow(() -> new NotFoundException("Author not found: " + request.authorId()));
        Set<Long> ids = new HashSet<>(request.categoryIds());
        List<Category> categories = categoryRepository.findAllById(ids);
        if (categories.size() != ids.size()) {
            throw new NotFoundException("One or more categories were not found");
        }
        book.setTitle(request.title().trim());
        book.setDescription(request.description());
        book.setFormat(request.format());
        book.setLanguage(request.language().trim());
        book.setPrice(request.price());
        book.setPublisher(request.publisher());
        book.setCoverUrl(request.coverUrl());
        if (request.stock() != null) {
            book.setStock(request.stock());
        }
        if (request.deliveryDays() != null) {
            book.setDeliveryDays(request.deliveryDays());
        }
        book.setAuthor(author);
        book.setCategories(new HashSet<>(categories));
    }
}