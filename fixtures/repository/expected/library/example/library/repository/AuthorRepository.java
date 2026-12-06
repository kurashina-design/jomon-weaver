package example.library.repository;

import example.library.domain.Author;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;


@Repository
public interface AuthorRepository extends JpaRepository<Author, Long> {

    @Query("SELECT a FROM Author a WHERE a.name = :name")
    Author findByName(String name);

    @EntityGraph(attributePaths = { "books.publisher", "books.author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE a.id = :id")
    Author findWithBooksById(Long id);

    @EntityGraph(attributePaths = { "books.publisher", "books.author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE a.name = :name")
    Author findWithBooksByName(String name);

    @EntityGraph(attributePaths = { "books.author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE a.penName = :penName")
    Author findWithBooksByPenName(String penName);

    @EntityGraph(attributePaths = { "books.publisher" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE a.penName = :penName")
    List<Author> findAllWithBooksByPenName(String penName, Sort sort);

    @EntityGraph(attributePaths = { "books.author" }, type = EntityGraph.EntityGraphType.FETCH)
    @Query("SELECT a FROM Author a WHERE (a.penName IN :penNames) AND (a.name LIKE CONCAT('%', :name, '%'))")
    List<Author> findAllWithBooksByPenNameIn(Collection<String> penNames, String name, Sort sort);

}
