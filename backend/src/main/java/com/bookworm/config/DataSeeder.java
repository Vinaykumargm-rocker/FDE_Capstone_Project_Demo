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

/**
 * Loads demo catalogue data on first start (skipped when the database already has categories).
 * The books are real titles; covers and author photos are Open Library image URLs (covers by ISBN, photos by author id).
 * Titles, authors, ISBNs and publishers were checked against Open Library. Prices, stock and sales figures are invented.
 */
@Component
@Profile("!test")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final String COVERS = "https://covers.openlibrary.org";

    private static final List<String> CATEGORIES = List.of(
            "Romance", "Mystery", "Science Fiction", "Fantasy", "Historical", "Biography", "Self-help",
            "Memoir", "Travel", "Cooking", "Children's", "Young Adult", "Comics & Graphic Novels", "Poetry",
            "Drama", "Science", "Philosophy", "Religion", "Language Learning", "Non-fiction");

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

        // name, Open Library author id, bio
        Author clear = author("James Clear", "OL7422948A", "Writer on habits and continuous improvement; author of Atomic Habits.");
        Author manson = author("Mark Manson", "OL2964000A", "Author and blogger, known for The Subtle Art of Not Giving a F*ck.");
        Author tolle = author("Eckhart Tolle", "OL1392686A", "Spiritual teacher and author of The Power of Now.");
        Author kiyosaki = author("Robert T. Kiyosaki", "OL242220A", "Author of Rich Dad Poor Dad and writer on personal finance.");
        Author austen = author("Jane Austen", "OL21594A", "English novelist (1775-1817), author of Pride and Prejudice and Emma.");
        Author christie = author("Agatha Christie", "OL27695A", "English crime writer (1890-1976), creator of Hercule Poirot and Miss Marple.");
        Author herbert = author("Frank Herbert", "OL79034A", "American science-fiction author (1920-1986), best known for Dune.");
        Author weir = author("Andy Weir", "OL7234434A", "American novelist and former software engineer, author of The Martian.");
        Author tolkien = author("J.R.R. Tolkien", "OL26320A", "English author and philologist (1892-1973), creator of Middle-earth.");
        Author harari = author("Yuval Noah Harari", "OL3778242A", "Israeli historian and author of Sapiens.");
        Author krakauer = author("Jon Krakauer", "OL237257A", "American writer and mountaineer, author of Into the Wild.");
        Author nosrat = author("Samin Nosrat", "OL7442975A", "American chef and author of Salt, Fat, Acid, Heat.");
        Author dahl = author("Roald Dahl", "OL34184A", "British author (1916-1990) of popular children's books.");
        Author premchand = author("Premchand", "OL7619217A", "Hindi and Urdu novelist (1880-1936), author of Godaan.");

        // title, ISBN-13 (cover), publisher, description, format, language, price, author,
        // delivery days, copies sold, stock, categories
        book("Atomic Habits", "9780735211292", "Avery",
                "An easy and proven way to build good habits and break bad ones.", Book.Format.PAPERBACK,
                "English", "399", clear, 3, 610, 100, categories, "Self-help", "Non-fiction");
        book("The Subtle Art of Not Giving a F*ck", "9780062457714", "HarperOne",
                "A counterintuitive approach to living a good life.", Book.Format.PAPERBACK,
                "English", "349", manson, 3, 540, 100, categories, "Self-help", "Non-fiction");
        book("The Power of Now", "9781577314806", "New World Library",
                "A guide to spiritual enlightenment through living in the present moment.", Book.Format.EBOOK,
                "English", "199", tolle, 1, 330, 500, categories, "Self-help", "Philosophy");
        book("Rich Dad Poor Dad", "9781612680194", "Plata Publishing",
                "What the rich teach their kids about money that the poor and middle class do not.",
                Book.Format.PAPERBACK, "English", "299", kiyosaki, 4, 480, 80, categories, "Non-fiction", "Self-help");
        book("Pride and Prejudice", "9780141439518", "Penguin Books",
                "Elizabeth Bennet and Mr Darcy in Austen's comedy of manners.", Book.Format.PAPERBACK,
                "English", "199", austen, 4, 520, 60, categories, "Romance", "Drama");
        book("Emma", "9780141439587", "Penguin Classics",
                "A young woman's matchmaking goes comically wrong.", Book.Format.PAPERBACK,
                "English", "249", austen, 4, 260, 40, categories, "Romance");
        book("And Then There Were None", "9780062073488", "Harper",
                "Ten strangers on an island, and a killer among them.", Book.Format.PAPERBACK,
                "English", "279", christie, 4, 610, 70, categories, "Mystery");
        book("The Murder of Roger Ackroyd", "9780062073563", "Harper",
                "Hercule Poirot investigates a murder in a quiet English village.", Book.Format.PAPERBACK,
                "English", "259", christie, 4, 430, 70, categories, "Mystery", "Drama");
        book("Dune", "9780441172719", "Ace Books",
                "A noble family fights for control of the desert planet Arrakis.", Book.Format.HARDCOVER,
                "English", "599", herbert, 6, 350, 30, categories, "Science Fiction");
        book("The Martian", "9780553418026", "Broadway Books",
                "An astronaut stranded on Mars must find a way to survive.", Book.Format.EBOOK,
                "English", "149", weir, 1, 290, 500, categories, "Science Fiction", "Science");
        book("The Hobbit", "9780547928227", "Mariner Books",
                "Bilbo Baggins joins a company of dwarves on a quest for treasure.", Book.Format.HARDCOVER,
                "English", "499", tolkien, 5, 380, 50, categories, "Fantasy", "Young Adult");
        book("Sapiens: A Brief History of Humankind", "9780062316097", "Harper",
                "How Homo sapiens came to dominate the world.", Book.Format.PAPERBACK,
                "English", "449", harari, 5, 590, 45, categories, "Historical", "Non-fiction");
        book("Into the Wild", "9780385486804", "Anchor Books",
                "The story of Chris McCandless and his journey into the Alaskan wilderness.", Book.Format.PAPERBACK,
                "English", "349", krakauer, 5, 220, 45, categories, "Travel", "Biography");
        book("Salt, Fat, Acid, Heat", "9781476753836", "Simon & Schuster",
                "Mastering the elements of good cooking.", Book.Format.HARDCOVER,
                "English", "899", nosrat, 6, 140, 20, categories, "Cooking");
        book("Charlie and the Chocolate Factory", "9780142410318", "Alfred A. Knopf",
                "Charlie Bucket wins a tour of Willy Wonka's chocolate factory.", Book.Format.PAPERBACK,
                "English", "249", dahl, 3, 460, 90, categories, "Children's");
        book("Godaan", "9789388810470", "Fingerprint! Publishing",
                "Premchand's classic Hindi novel of a poor farmer in rural India.", Book.Format.PAPERBACK,
                "Hindi", "179", premchand, 4, 120, 60, categories, "Drama");

        coupon("SAVE100", "100", "400");
        coupon("WELCOME50", "50", "0");
        log.info("Seeded {} categories, {} books and 2 coupons", categories.size(), bookRepository.count());
    }

    private Author author(String name, String openLibraryId, String bio) {
        return authorRepository.save(Author.builder().name(name).bio(bio)
                .photoUrl(COVERS + "/a/olid/" + openLibraryId + "-M.jpg?default=false").build());
    }

    private void book(String title, String isbn, String publisher, String description, Book.Format format,
                      String language, String price, Author author, int deliveryDays, int copiesSold, int stock,
                      Map<String, Category> categories, String... categoryNames) {
        Set<Category> cats = java.util.Arrays.stream(categoryNames).map(categories::get).collect(Collectors.toSet());
        bookRepository.save(Book.builder()
                .title(title).description(description).format(format).language(language)
                .price(new BigDecimal(price)).publisher(publisher)
                .coverUrl(COVERS + "/b/isbn/" + isbn + "-L.jpg?default=false")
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
