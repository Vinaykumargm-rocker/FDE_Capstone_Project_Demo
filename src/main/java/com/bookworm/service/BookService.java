package com.bookworm.service;

import com.bookworm.dto.BookDtos.AuthorResponse;
import com.bookworm.dto.BookDtos.BookDetail;
import com.bookworm.dto.BookDtos.BookSummary;
import com.bookworm.dto.BookDtos.CategoryResponse;
import com.bookworm.dto.BookDtos.PageResponse;
import com.bookworm.dto.BookDtos.ReviewRequest;
import com.bookworm.dto.BookDtos.ReviewResponse;
import com.bookworm.entity.Book;
import com.bookworm.entity.Category;
import com.bookworm.entity.OrderItem;
import com.bookworm.entity.PurchaseOrder;
import com.bookworm.entity.Review;
import com.bookworm.entity.User;
import com.bookworm.exception.BadRequestException;
import com.bookworm.exception.ConflictException;
import com.bookworm.exception.NotFoundException;
import com.bookworm.repository.AuthorRepository;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CategoryRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.ReviewRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int LIST_SIZE = 10;

    private final BookRepository bookRepository;
    private final CategoryRepository categoryRepository;
    private final AuthorRepository authorRepository;
    private final ReviewRepository reviewRepository;
    private final OrderRepository orderRepository;

    public List<CategoryResponse> categories() {
        return categoryRepository.findAllByOrderByNameAsc().stream().map(CategoryResponse::from).toList();
    }

    public List<String> brands() {
        return bookRepository.findBrands();
    }

    public List<AuthorResponse> authors() {
        return authorRepository.findAll(Sort.by("name")).stream().map(AuthorResponse::from).toList();
    }

    public PageResponse<BookSummary> search(String category, String q, String language, String brand,
                                            Book.Format format, BigDecimal minPrice, BigDecimal maxPrice,
                                            String sort, int page, int size) {
        validateSearch(q, minPrice, maxPrice, sort);
        if (brand != null && brand.length() > 100) {
            throw new BadRequestException("brand must be at most 100 characters");
        }
        Specification<Book> spec = (root, query, cb) -> {
            query.distinct(true);
            List<Predicate> predicates = new ArrayList<>();
            if (category != null && !category.isBlank() && !category.equalsIgnoreCase("all")) {
                predicates.add(cb.equal(cb.lower(root.join("categories").get("name")),
                        category.trim().toLowerCase()));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + escapeLike(q.trim().toLowerCase()) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like, '\\'),
                        cb.like(cb.lower(root.join("author").get("name")), like, '\\')));
            }
            if (language != null && !language.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("language")), language.trim().toLowerCase()));
            }
            if (brand != null && !brand.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("publisher")), brand.trim().toLowerCase()));
            }
            if (format != null) {
                predicates.add(cb.equal(root.get("format"), format));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Sort order = switch (sort == null ? "relevance" : sort) {
            case "price_asc" -> Sort.by("price").ascending();
            case "price_desc" -> Sort.by("price").descending();
            case "newest" -> Sort.by("launchedOn").descending();
            case "rating" -> Sort.by("rating").descending();
            default -> Sort.by("copiesSold").descending();
        };
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                order.and(Sort.by("id")));
        return PageResponse.from(bookRepository.findAll(spec, pageable).map(BookSummary::from));
    }

    public BookDetail get(Long id) {
        return BookDetail.from(findBook(id));
    }

    public List<BookSummary> related(Long id) {
        Book book = findBook(id);
        Set<Long> categoryIds = book.getCategories().stream().map(Category::getId).collect(Collectors.toSet());
        if (categoryIds.isEmpty()) {
            return List.of();
        }
        return bookRepository.findRelated(id, categoryIds, PageRequest.of(0, 6)).stream()
                .map(BookSummary::from).toList();
    }

    public List<BookSummary> bestsellers() {
        return bookRepository.findAll(PageRequest.of(0, LIST_SIZE, Sort.by("copiesSold").descending()))
                .map(BookSummary::from).getContent();
    }

    public List<BookSummary> newLaunches() {
        return bookRepository.findAll(PageRequest.of(0, LIST_SIZE, Sort.by("launchedOn").descending()))
                .map(BookSummary::from).getContent();
    }

    /** Suggests unread books from the categories of the user's confirmed orders; bestsellers if no history. */
    public List<BookSummary> recommended(User user) {
        List<Book> bought = orderRepository.findByUserOrderByCreatedAtDesc(user).stream()
                .filter(o -> o.getStatus() == PurchaseOrder.Status.CONFIRMED)
                .flatMap(o -> o.getItems().stream())
                .map(OrderItem::getBook)
                .toList();
        if (bought.isEmpty()) {
            return bestsellers();
        }
        Set<Long> categoryIds = bought.stream().flatMap(b -> b.getCategories().stream())
                .map(Category::getId).collect(Collectors.toSet());
        Set<Long> excludeIds = bought.stream().map(Book::getId).collect(Collectors.toSet());
        List<BookSummary> result = bookRepository.findRecommended(categoryIds, excludeIds, PageRequest.of(0, LIST_SIZE))
                .stream().map(BookSummary::from).toList();
        return result.isEmpty() ? bestsellers() : result;
    }

    public AuthorResponse author(Long id) {
        return AuthorResponse.from(authorRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Author not found: " + id)));
    }

    public List<ReviewResponse> reviews(Long bookId) {
        findBook(bookId);
        return reviewRepository.findByBookIdOrderByCreatedAtDesc(bookId).stream().map(ReviewResponse::from).toList();
    }

    @Transactional
    public ReviewResponse addReview(User user, Long bookId, ReviewRequest request) {
        Book book = findBook(bookId);
        if (reviewRepository.existsByBookIdAndUserId(bookId, user.getId())) {
            throw new ConflictException("You have already reviewed this book");
        }
        Review review = reviewRepository.save(Review.builder()
                .book(book).user(user).rating(request.rating()).text(request.text().trim()).build());
        Double average = reviewRepository.averageRating(bookId);
        book.setRating(average == null ? 0 : Math.round(average * 10) / 10.0);
        return ReviewResponse.from(review);
    }

    private static final Set<String> SORTS = Set.of("relevance", "price_asc", "price_desc", "newest", "rating");

    private void validateSearch(String q, BigDecimal minPrice, BigDecimal maxPrice, String sort) {
        if (q != null && q.length() > 100) {
            throw new BadRequestException("Search text must be at most 100 characters");
        }
        if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0)) {
            throw new BadRequestException("Price filters cannot be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("minPrice cannot be greater than maxPrice");
        }
        if (sort != null && !SORTS.contains(sort)) {
            throw new BadRequestException("Unknown sort '" + sort + "'. Use one of " + new TreeSet<>(SORTS));
        }
    }

    /** Escapes LIKE wildcards so user input such as "%" or "_" is matched literally. */
    private static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private Book findBook(Long id) {
        return bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found: " + id));
    }
}
