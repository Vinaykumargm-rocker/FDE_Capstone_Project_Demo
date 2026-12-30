package com.bookworm.repository;

import com.bookworm.entity.Book;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

/**
 * Queries taking {@code member} implement browse-by-entitlement: guests (member = false) only see books that are in
 * at least one category that is not members-only; members and admins see everything.
 */
public interface BookRepository extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    /** Books sharing at least one category with the given book, most popular first. */
    @Query("select distinct b from Book b join b.categories c "
            + "where c.id in :categoryIds and b.id <> :bookId "
            + "and (:member = true or exists (select 1 from b.categories vc where vc.membersOnly = false)) "
            + "order by b.copiesSold desc")
    List<Book> findRelated(@Param("bookId") Long bookId,
                           @Param("categoryIds") Collection<Long> categoryIds,
                           @Param("member") boolean member,
                           Pageable pageable);

    /** Distinct publishers; the slides call these "brands". */
    @Query("select distinct b.publisher from Book b where b.publisher is not null order by b.publisher")
    List<String> findBrands();

    /** Books in the given categories that the user has not bought yet, best rated first. */
    @Query("select distinct b from Book b join b.categories c "
            + "where c.id in :categoryIds and b.id not in :excludeIds order by b.rating desc")
    List<Book> findRecommended(@Param("categoryIds") Collection<Long> categoryIds,
                               @Param("excludeIds") Collection<Long> excludeIds,
                               Pageable pageable);

    /** Ids of the books bought in the same confirmed orders as the given book, most often co-purchased first. */
    @Query("select b.id from OrderItem x join OrderItem y on y.order = x.order join Book b on b = y.book "
            + "where x.book.id = :bookId and b.id <> :bookId and x.order.status = com.bookworm.entity.PurchaseOrder.Status.CONFIRMED "
            + "and (:member = true or exists (select 1 from b.categories vc where vc.membersOnly = false)) "
            + "group by b.id order by count(distinct x.order.id) desc, b.id asc")
    List<Long> findCoPurchasedIds(@Param("bookId") Long bookId, @Param("member") boolean member, Pageable pageable);

    /** Other books by the same author, most popular first (tops up the cross-sell list). */
    @Query("select b from Book b where b.author.id = :authorId and b.id <> :bookId "
            + "and (:member = true or exists (select 1 from b.categories vc where vc.membersOnly = false)) "
            + "order by b.copiesSold desc, b.id asc")
    List<Book> findOtherBooksByAuthor(@Param("authorId") Long authorId, @Param("bookId") Long bookId,
                                      @Param("member") boolean member, Pageable pageable);

    /** Same-category books that cost more and are rated at least as well: best rated first, then cheapest. */
    @Query("select distinct b from Book b join b.categories c "
            + "where c.id in :categoryIds and b.id <> :bookId and b.price > :price and b.rating >= :rating "
            + "and (:member = true or exists (select 1 from b.categories vc where vc.membersOnly = false)) "
            + "order by b.rating desc, b.price asc, b.id asc")
    List<Book> findUpSell(@Param("bookId") Long bookId, @Param("categoryIds") Collection<Long> categoryIds,
                          @Param("price") BigDecimal price, @Param("rating") double rating,
                          @Param("member") boolean member, Pageable pageable);
}
