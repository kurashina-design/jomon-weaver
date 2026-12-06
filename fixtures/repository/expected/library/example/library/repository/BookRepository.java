package example.library.repository;

import example.library.domain.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;


@Repository
public interface BookRepository extends JpaRepository<Book, Long> {

    @Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
    Book findByAuthorId(Long authorId);

    @EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
    Book findWithAuthorByAuthorId(Long authorId);

    @EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
    Book findWithAuthorPublisherByAuthorId(Long authorId);

    @EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId = :authorId")
    Book findWithPublisherByAuthorId(Long authorId);

    @Query("SELECT a FROM Book a WHERE (a.authorId = :authorId) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllByAuthorId(Long authorId, String title, String genre, Sort sort);

    @EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.authorId = :authorId) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithAuthorByAuthorId(Long authorId, String title, String genre, Sort sort);

    @EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.authorId = :authorId) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithAuthorPublisherByAuthorId(Long authorId, String title, String genre, Sort sort);

    @EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.authorId = :authorId) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithPublisherByAuthorId(Long authorId, String title, String genre, Sort sort);

    @Query("SELECT a FROM Book a WHERE a.authorId IN :authorIds")
    List<Book> findAllByAuthorIdIn(Collection<Long> authorIds, Sort sort);

    @Query("SELECT a FROM Book a WHERE a.id IN :ids")
    List<Book> findAllByIdIn(Collection<Long> ids, Sort sort);

    @Query("SELECT a FROM Book a WHERE (a.id IN :ids) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllByIdIn(Collection<Long> ids, String title, String genre, Sort sort);

    @EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId IN :authorIds")
    List<Book> findAllWithAuthorByAuthorIdIn(Collection<Long> authorIds, Sort sort);

    @EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.id IN :ids")
    List<Book> findAllWithAuthorByIdIn(Collection<Long> ids, Sort sort);

    @EntityGraph(attributePaths = { "author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.id IN :ids) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithAuthorByIdIn(Collection<Long> ids, String title, String genre, Sort sort);

    @EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId IN :authorIds")
    List<Book> findAllWithAuthorPublisherByAuthorIdIn(Collection<Long> authorIds, Sort sort);

    @EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.id IN :ids")
    List<Book> findAllWithAuthorPublisherByIdIn(Collection<Long> ids, Sort sort);

    @EntityGraph(attributePaths = { "author", "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.id IN :ids) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithAuthorPublisherByIdIn(Collection<Long> ids, String title, String genre, Sort sort);

    @EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.authorId IN :authorIds")
    List<Book> findAllWithPublisherByAuthorIdIn(Collection<Long> authorIds, Sort sort);

    @EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE a.id IN :ids")
    List<Book> findAllWithPublisherByIdIn(Collection<Long> ids, Sort sort);

    @EntityGraph(attributePaths = { "publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Book a WHERE (a.id IN :ids) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    List<Book> findAllWithPublisherByIdIn(Collection<Long> ids, String title, String genre, Sort sort);

    @Query("SELECT a FROM Book a WHERE (a.authorId = :authorId) AND (a.publishedAt IS NOT NULL) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    Page<Book> fetchPageByAuthorIdPublishedAtIsNotNull(Pageable pageable, Long authorId, String title, String genre);

    @Query("SELECT a FROM Book a WHERE (a.genre = :genre) AND (a.title LIKE CONCAT('%', :title, '%'))")
    Page<Book> fetchPageByGenre(Pageable pageable, String genre, String title);

    @Query("SELECT a FROM Book a WHERE (a.title = :title) AND (a.genre LIKE CONCAT('%', :genre, '%'))")
    Page<Book> fetchPageByTitle(Pageable pageable, String title, String genre);

    @Query("SELECT a.id FROM Book a")
    Page<Long> fetchPageOfIds(Pageable pageable);

    @Query("SELECT a.id FROM Book a WHERE a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%')")
    Page<Long> fetchPageOfIds(Pageable pageable, String title, String genre);

    @Query("SELECT a.id FROM Book a WHERE (a.authorId = :authorId) AND (a.publishedAt IS NOT NULL) AND (a.title LIKE CONCAT('%', :title, '%') OR a.genre LIKE CONCAT('%', :genre, '%'))")
    Page<Long> fetchPageOfIdsByAuthorIdPublishedAtIsNotNull(Pageable pageable, Long authorId, String title, String genre);

    @Query("SELECT a.id FROM Book a WHERE (a.genre = :genre) AND (a.title LIKE CONCAT('%', :title, '%'))")
    Page<Long> fetchPageOfIdsByGenre(Pageable pageable, String genre, String title);

    @Query("SELECT a.id FROM Book a WHERE (a.title = :title) AND (a.genre LIKE CONCAT('%', :genre, '%'))")
    Page<Long> fetchPageOfIdsByTitle(Pageable pageable, String title, String genre);

}
