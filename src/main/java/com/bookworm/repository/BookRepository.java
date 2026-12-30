package com.bookworm.repository;

import com.bookworm.entity.Book;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface BookRepository extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    /** Books sharing at least one category with the given book, most popular first. */
    @Query("select distinct b from Book b join b.categories c "
            + "where c.id in :categoryIds and b.id <> :bookId order by b.copiesSold desc")
    List<Book> findRelated(@Param("bookId") Long bookId,
                           @Param("categoryIds") Collection<Long> categoryIds,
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
}
