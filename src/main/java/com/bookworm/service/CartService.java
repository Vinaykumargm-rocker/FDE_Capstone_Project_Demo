package com.bookworm.service;

import com.bookworm.dto.BookDtos.BookSummary;
import com.bookworm.dto.CartDtos.CartItemRequest;
import com.bookworm.dto.CartDtos.CartItemResponse;
import com.bookworm.dto.CartDtos.CartResponse;
import com.bookworm.entity.Book;
import com.bookworm.entity.CartItem;
import com.bookworm.entity.User;
import com.bookworm.exception.ConflictException;
import com.bookworm.exception.NotFoundException;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CartItemRepository;
import com.bookworm.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CartService {

    static final int MAX_QUANTITY = 10;

    private final CartItemRepository cartItemRepository;
    private final BookRepository bookRepository;
    private final UserRepository userRepository;
    private final PricingService pricingService;

    @Transactional(readOnly = true)
    public CartResponse getCart(User user, String couponCode, boolean redeemGiftPoints) {
        List<CartItem> items = cartItemRepository.findByUserOrderByIdAsc(user);
        int points = userRepository.findById(user.getId()).map(User::getGiftPoints).orElse(0);
        List<CartItemResponse> lines = items.stream()
                .map(i -> new CartItemResponse(BookSummary.from(i.getBook()), i.getQuantity(),
                        i.getBook().getPrice().multiply(BigDecimal.valueOf(i.getQuantity()))))
                .toList();
        int itemCount = items.stream().mapToInt(CartItem::getQuantity).sum();
        return new CartResponse(lines, itemCount,
                pricingService.calculate(pricingService.subtotal(items), couponCode, redeemGiftPoints, points));
    }

    public CartResponse addItem(User user, CartItemRequest request) {
        Book book = findBook(request.bookId());
        CartItem item = cartItemRepository.findByUserAndBook(user, book)
                .orElseGet(() -> CartItem.builder().user(user).book(book).quantity(0).build());
        item.setQuantity(checkedQuantity(book, item.getQuantity() + request.quantity()));
        cartItemRepository.save(item);
        return getCart(user, null, false);
    }

    public CartResponse updateQuantity(User user, Long bookId, int quantity) {
        Book book = findBook(bookId);
        CartItem item = cartItemRepository.findByUserAndBook(user, book)
                .orElseThrow(() -> new NotFoundException("Book is not in the cart: " + bookId));
        item.setQuantity(checkedQuantity(book, quantity));
        return getCart(user, null, false);
    }

    public CartResponse removeItem(User user, Long bookId) {
        cartItemRepository.deleteByUserAndBook(user, findBook(bookId));
        return getCart(user, null, false);
    }

    public void clear(User user) {
        cartItemRepository.deleteByUser(user);
    }

    private int checkedQuantity(Book book, int quantity) {
        int capped = Math.min(quantity, MAX_QUANTITY);
        if (capped > book.getStock()) {
            throw new ConflictException("Only " + book.getStock() + " copies of '" + book.getTitle() + "' available");
        }
        return capped;
    }

    private Book findBook(Long id) {
        return bookRepository.findById(id).orElseThrow(() -> new NotFoundException("Book not found: " + id));
    }
}
