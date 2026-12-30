package com.bookworm.config;

import com.bookworm.entity.Author;
import com.bookworm.entity.Book;
import com.bookworm.entity.Category;
import com.bookworm.entity.Coupon;
import com.bookworm.repository.AuthorRepository;
import com.bookworm.repository.BookRepository;
import com.bookworm.repository.CategoryRepository;
import com.bookworm.repository.CouponRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Loads demo catalogue data on first start (skipped when the database already has categories). */
@Component
@Profile("!test")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final List<String> CATEGORIES = List.of(
            "Romance", "Mystery", "Science Fiction", "Fantasy", "Historical", "Biography", "Self-help",
            "Memoir", "Travel", "Cooking", "Children's", "Young Adult", "Comics & Graphic Novels", "Poetry",
            "Drama", "Science", "Philosophy", "Religion", "Language Learning", "Non-fiction");

    /** Publishers double as "brands" in the catalogue; each author is assigned one. */
    private static final String[] PUBLISHERS = {"Lantern Press", "Harbor & Co.", "Saffron Books", "Northwind Publishing"};

    private final CategoryRepository categoryRepository;
    private final AuthorRepository authorRepository;
    private final BookRepository bookRepository;
    private final CouponRepository couponRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (categoryRepository.count() > 0) {
            return;
        }
        Map<String, Category> categories = new HashMap<>();
        CATEGORIES.forEach(name -> categories.put(name, categoryRepository.save(Category.builder().name(name).build())));

        Author daniel = author("Daniel Reed", "Writes about simple living and intentional habits.");
        Author james = author("James Wright", "Coach and author of practical guides on goals and productivity.");
        Author maya = author("Maya Iyer", "Award-winning novelist of contemporary romance and drama.");
        Author arjun = author("Arjun Menon", "Crime fiction writer known for slow-burn mysteries.");
        Author lena = author("Lena Fischer", "Science-fiction author and former astrophysicist.");
        Author omar = author("Omar Haddad", "Historian and travel writer.");

        // title, description, format, language, price, author, delivery days, copies sold, stock, categories
        book("Joy of Minimalism", "Declutter your life to uncover peace, clarity, and joy.", Book.Format.PAPERBACK,
                "English", "149", daniel, 3, 320, 100, categories, "Non-fiction", "Self-help");
        book("The Path to Success", "A practical guide to achieving goals with clarity and confidence.",
                Book.Format.PAPERBACK, "English", "359", james, 3, 410, 100, categories, "Non-fiction", "Self-help");
        book("Atomic Routines", "Small daily routines that compound into big results.", Book.Format.PAPERBACK,
                "English", "299", james, 4, 280, 80, categories, "Self-help");
        book("Mindful Mornings", "A 21-day plan to start every day with focus.", Book.Format.EBOOK,
                "English", "99", daniel, 1, 150, 500, categories, "Self-help", "Non-fiction");
        book("Letters Never Sent", "Two strangers, one year of unsent letters.", Book.Format.PAPERBACK,
                "English", "249", maya, 4, 520, 60, categories, "Romance", "Drama");
        book("Monsoon Hearts", "A rain-soaked love story set in Kerala.", Book.Format.HARDCOVER,
                "English", "399", maya, 5, 260, 40, categories, "Romance");
        book("The Quiet Witness", "A retired detective reopens a thirty-year-old case.", Book.Format.PAPERBACK,
                "English", "279", arjun, 4, 610, 70, categories, "Mystery");
        book("Midnight at Marine Drive", "A body, three suspects and one long night in Mumbai.",
                Book.Format.PAPERBACK, "English", "259", arjun, 4, 430, 70, categories, "Mystery", "Drama");
        book("Orbital Drift", "A salvage crew finds a ship that left Earth a century too early.",
                Book.Format.HARDCOVER, "English", "499", lena, 6, 350, 30, categories, "Science Fiction");
        book("The Last Signal", "First contact arrives as a faint radio hum.", Book.Format.EBOOK,
                "English", "149", lena, 1, 290, 500, categories, "Science Fiction", "Science");
        book("Crown of Embers", "A banished prince must reclaim a kingdom of fire.", Book.Format.PAPERBACK,
                "English", "329", maya, 5, 380, 50, categories, "Fantasy", "Young Adult");
        book("Empires of the Silk Road", "How trade routes shaped the medieval world.", Book.Format.HARDCOVER,
                "English", "599", omar, 6, 190, 25, categories, "Historical", "Non-fiction");
        book("Wandering Without a Map", "Fifty days across Central Asia.", Book.Format.PAPERBACK,
                "English", "349", omar, 5, 220, 45, categories, "Travel", "Memoir");
        book("Spice Route Kitchen", "Home recipes inspired by ancient trade routes.", Book.Format.HARDCOVER,
                "English", "699", omar, 6, 140, 20, categories, "Cooking");
        book("Little Star Bedtime Tales", "Ten gentle stories for sleepy readers.", Book.Format.PAPERBACK,
                "English", "199", maya, 3, 460, 90, categories, "Children's");
        book("Chhoti Si Baat", "Hindi short stories about everyday life.", Book.Format.PAPERBACK,
                "Hindi", "179", daniel, 4, 120, 60, categories, "Drama", "Poetry");

        coupon("SAVE100", "100", "400");
        coupon("WELCOME50", "50", "0");
        log.info("Seeded {} categories, {} books and 2 coupons", categories.size(), bookRepository.count());
    }

    private Author author(String name, String bio) {
        return authorRepository.save(Author.builder().name(name).bio(bio).build());
    }

    private void book(String title, String description, Book.Format format, String language, String price,
                      Author author, int deliveryDays, int copiesSold, int stock,
                      Map<String, Category> categories, String... categoryNames) {
        Set<Category> cats = java.util.Arrays.stream(categoryNames).map(categories::get).collect(Collectors.toSet());
        bookRepository.save(Book.builder()
                .title(title).description(description).format(format).language(language)
                .price(new BigDecimal(price)).publisher(PUBLISHERS[(int) (author.getId() % PUBLISHERS.length)])
                .author(author)
                .deliveryDays(deliveryDays).copiesSold(copiesSold).stock(stock).rating(4.0)
                .launchedOn(LocalDate.now().minusDays(copiesSold % 90))
                .categories(cats).build());
    }

    private void coupon(String code, String discount, String minOrder) {
        couponRepository.save(Coupon.builder().code(code).discountAmount(new BigDecimal(discount))
                .minOrderValue(new BigDecimal(minOrder)).expiresOn(LocalDate.now().plusYears(1)).build());
    }
}
