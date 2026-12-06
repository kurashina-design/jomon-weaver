package example.library;

import example.library.domain.Author;
import example.library.domain.Book;
import example.library.domain.Publisher;
import example.library.resource.BookResponse;
import example.library.service.BookService;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.IntStream;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = GeneratedLibraryRuntimeTest.LibraryApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:jomon-library;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.properties.hibernate.globally_quoted_identifiers=true",
                "spring.data.jpa.repositories.bootstrap-mode=default",
                "spring.jpa.properties.hibernate.session_factory.statement_inspector="
                        + "example.library.GeneratedLibraryRuntimeTest$SqlCapture"
        })
class GeneratedLibraryRuntimeTest {
    @SpringBootApplication(scanBasePackages = "example.library.service")
    static class LibraryApplication {}

    public static class SqlCapture implements StatementInspector {
        private static final List<String> STATEMENTS = new CopyOnWriteArrayList<>();

        @Override
        public String inspect(String sql) {
            STATEMENTS.add(sql.toLowerCase(Locale.ROOT).replace("\"", ""));
            return sql;
        }
    }

    @Autowired private ApplicationContext context;
    @Autowired private BookService books;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transactions;

    @BeforeEach
    void insertLibrary() {
        transactions.executeWithoutResult(status -> {
            entityManager.createQuery("delete from Book").executeUpdate();
            entityManager.createQuery("delete from Author").executeUpdate();
            entityManager.createQuery("delete from Publisher").executeUpdate();
            var seriesAuthor = author(10L, "Series Author");
            var soloAuthor = author(20L, "Solo Author");
            var publisher = new Publisher();
            ReflectionTestUtils.setField(publisher, "id", 30L);
            ReflectionTestUtils.setField(publisher, "name", "Library Press");
            entityManager.persist(publisher);
            book(1L, "Atlas", "travel, maps", "2025-01-10", seriesAuthor, publisher);
            book(2L, "Atlas", "travel, maps", "2025-03-10", seriesAuthor, publisher);
            book(3L, "Botany", "science", "2025-02-10", seriesAuthor, publisher);
            book(4L, "Draft", "travel", null, seriesAuthor, publisher);
            book(5L, "Solo", "history", "2025-04-10", soloAuthor, publisher);
        });
        SqlCapture.STATEMENTS.clear();
    }

    @Test
    void startsWithAllGeneratedRepositories() {
        assertThat(context.getBeansOfType(org.springframework.data.jpa.repository.JpaRepository.class)).hasSize(7);
    }

    @Test
    void findsOneBookAndSelectsOnlyTheRequestedAssociation() {
        assertThat(books.findByAuthorId(20L).getId()).isEqualTo(5L);
        var authorOnly = books.findByAuthorId(20L, List.of("title", "author"));
        assertThat(authorOnly.getTitle()).isEqualTo("Solo");
        assertThat(authorOnly.getAuthor()).isNotNull();
        assertThat(authorOnly.getPublisher()).isNull();
        var publisherOnly = books.findByAuthorId(20L, List.of("title", "publisher"));
        assertThat(publisherOnly.getTitle()).isEqualTo("Solo");
        assertThat(publisherOnly.getPublisher()).isNotNull();
        assertThat(publisherOnly.getAuthor()).isNull();
    }

    @Test
    void listsBooksInMixedDirectionSortOrder() {
        var result = books.findAllByAuthorIdIn(List.of(10L), List.of("id", "title", "publishedAt"),
                List.of("title", "-publishedAt"));
        assertThat(result).extracting(BookResponse::getId).containsExactly(2L, 1L, 3L, 4L);
    }

    @Test
    void searchesDeclaredFieldsWithLike() {
        var result = books.findAllByAuthorId(10L, "map", List.of("id"), List.of("id"));
        assertThat(result).extracting(BookResponse::getId).containsExactly(1L, 2L);
        var byTitle = books.findAllByAuthorId(10L, "tan", List.of("id"), List.of("id"));
        assertThat(byTitle).extracting(BookResponse::getId).containsExactly(3L);
    }

    @Test
    void copiesOnlySelectedPropertiesAndParsesACommaSeparatedField() {
        var result = books.findByAuthorId(20L, List.of("genre", "author.name"));
        assertThat(result.getTitle()).isNull();
        assertThat(result.getGenre()).containsExactly("history");
        assertThat(result.getAuthor().getName()).isEqualTo("Solo Author");
        assertThat(result.getAuthor().getId()).isNull();
        assertThat(result.getPublisher()).isNull();
    }

    @Test
    void pagesIdsThenLoadsTheGraphWithTheSameSort() {
        var sort = Sort.by(Sort.Order.asc("title"), Sort.Order.desc("publishedAt"));
        var fields = List.of("id", "title", "author", "publisher");
        var page = books.paginationByAuthorIdPublishedAtIsNotNull(PageRequest.of(0, 2, sort), 10L, "", fields);
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(BookResponse::getId).containsExactly(2L, 1L);
        assertThat(page.getContent()).allSatisfy(book -> {
            assertThat(book.getAuthor()).isNotNull();
            assertThat(book.getPublisher()).isNotNull();
        });
        var statements = List.copyOf(SqlCapture.STATEMENTS);
        int ids = sqlIndex(statements, "select \\w+\\.id from book ");
        int reload = sqlIndex(statements, "from book .*join .*\\.id in \\(");
        assertThat(ids).as("ID-only SQL: %s", statements).isGreaterThanOrEqualTo(0);
        assertThat(reload).as("graph reload SQL: %s", statements).isGreaterThan(ids);
        var next = books.paginationByAuthorIdPublishedAtIsNotNull(PageRequest.of(1, 2, sort), 10L, "", fields);
        assertThat(next.getTotalElements()).isEqualTo(3);
        assertThat(next.getContent()).extracting(BookResponse::getId).containsExactly(3L);
    }

    private static int sqlIndex(List<String> statements, String regex) {
        var pattern = java.util.regex.Pattern.compile(regex);
        return IntStream.range(0, statements.size()).filter(i -> pattern.matcher(statements.get(i)).find())
                .findFirst().orElse(-1);
    }

    private Author author(long id, String name) {
        var author = new Author();
        ReflectionTestUtils.setField(author, "id", id);
        ReflectionTestUtils.setField(author, "name", name);
        entityManager.persist(author);
        return author;
    }

    private void book(long id, String title, String genre, String publishedAt, Author author, Publisher publisher) {
        var book = new Book();
        ReflectionTestUtils.setField(book, "id", id);
        ReflectionTestUtils.setField(book, "title", title);
        ReflectionTestUtils.setField(book, "genre", genre);
        ReflectionTestUtils.setField(book, "publishedAt", publishedAt);
        ReflectionTestUtils.setField(book, "authorId", author.getId());
        ReflectionTestUtils.setField(book, "author", author);
        ReflectionTestUtils.setField(book, "publisher", publisher);
        entityManager.persist(book);
    }
}
