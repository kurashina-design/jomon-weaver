package example.library;

import example.library.domain.Author;
import example.library.domain.Book;
import example.library.domain.Publisher;
import example.library.resource.BookResponse;
import example.library.service.AuthorService;
import example.library.service.BookService;
import example.library.service.PublisherService;
import example.library.support.Pagination;
import example.library.support.QueryFields;
import example.library.support.QueryFieldsArgumentResolver;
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
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = GeneratedLibraryRuntimeTest.LibraryApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:jomon-library;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.properties.hibernate.hbm2ddl.halt_on_error=true",
                "spring.data.jpa.repositories.bootstrap-mode=default",
                "spring.jpa.properties.hibernate.session_factory.statement_inspector="
                        + "example.library.GeneratedLibraryRuntimeTest$SqlCapture"
        })
class GeneratedLibraryRuntimeTest {
    private static final String INTERNAL_NOTE = "Fictional cataloguing note";

    @SpringBootApplication(scanBasePackages = {"example.library.service", "example.library.support"})
    @Import({LibraryController.class, UserMvcConfiguration.class})
    static class LibraryApplication {}

    @RestController
    static class LibraryController {
        private final BookService books;

        LibraryController(BookService books) {
            this.books = books;
        }

        @GetMapping("/book")
        BookResponse book(@QueryFields List<String> fields) {
            return books.findByAuthorId(20L, fields);
        }

        @GetMapping("/book/limited-fields")
        BookResponse bookWithLimitedFields(@QueryFields(excluding = "author.internalNote") List<String> fields) {
            return books.findByAuthorId(20L, fields);
        }

        @GetMapping("/book/without-title")
        BookResponse bookWithoutTitle(@QueryFields(excluding = {"title", "genre"}) List<String> fields) {
            return books.findByAuthorId(20L, fields);
        }

        @GetMapping("/books")
        Pagination<BookResponse> books(Pageable pageable, @QueryFields List<String> fields) {
            return books.paginationByAuthorIdPublishedAtIsNotNull(pageable, 10L, "", fields);
        }

        @GetMapping("/fields")
        List<String> fields(@QueryFields(excluding = {"user.profile.*", "author"}) List<String> fields) {
            return fields;
        }
    }

    static class UserMvcConfiguration implements WebMvcConfigurer {
        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(new HandlerInterceptor() {
                @Override
                public boolean preHandle(jakarta.servlet.http.HttpServletRequest request,
                                         jakarta.servlet.http.HttpServletResponse response, Object handler) {
                    response.setHeader("X-Fixture-Configurer", "active");
                    return true;
                }
            });
        }
    }

    public static class SqlCapture implements StatementInspector {
        private static final List<String> STATEMENTS = new CopyOnWriteArrayList<>();

        @Override
        public String inspect(String sql) {
            STATEMENTS.add(sql.toLowerCase(Locale.ROOT).replace("\"", ""));
            return sql;
        }
    }

    @Autowired private ApplicationContext context;
    @Autowired private WebApplicationContext webContext;
    @Autowired private BookService books;
    @Autowired private AuthorService authors;
    @Autowired private PublisherService publishers;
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
    void resolvesHttpFieldsAlongsideTheApplicationsOwnConfigurer() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(webContext).build();
        mvc.perform(get("/book").param("fields", "id,title,author[id,name]"))
                .andExpect(status().isOk()).andExpect(header().string("X-Fixture-Configurer", "active"))
                .andExpect(jsonPath("$.id").value(5)).andExpect(jsonPath("$.title").value("Solo"))
                .andExpect(jsonPath("$.author.id").value(20)).andExpect(jsonPath("$.author.name").value("Solo Author"))
                .andExpect(jsonPath("$.publisher").doesNotExist());
        SqlCapture.STATEMENTS.clear();
        mvc.perform(get("/book").param("fields", "id,title"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Solo"))
                .andExpect(jsonPath("$.author").doesNotExist()).andExpect(jsonPath("$.publisher").doesNotExist());
        assertThat(SqlCapture.STATEMENTS).anyMatch(sql -> sql.contains("from book "));
        assertThat(SqlCapture.STATEMENTS).noneMatch(sql -> sql.matches("(?s).*\\b(from|join)\\s+(author|publisher)\\b.*"));
    }

    @Test
    void resolvesNestedPathsExcludesWholeSubtreesAndRejectsInvalidInput() throws Exception {
        var resolver = new QueryFieldsArgumentResolver();
        assertThat(resolver.normalizeBracketFields("id,user[id, profile[image]]"))
                .containsExactly("id", "user.id", "user.profile.image");
        for (String invalid : List.of("id,author[name", "author[]", "author.name]", "id,,title")) {
            assertThatIllegalArgumentException().isThrownBy(() -> resolver.normalizeBracketFields(invalid));
        }
        var mvc = MockMvcBuilders.webAppContextSetup(webContext).build();
        mvc.perform(get("/fields").param("fields", "id,user[id,profile[image],profile],author,author[name],authorId"))
                .andExpect(status().isOk())
                .andExpect(content().json("[\"authorId\",\"id\",\"user.id\",\"-user.profile\",\"-author\"]", true));
        mvc.perform(get("/fields")).andExpect(status().isOk())
                .andExpect(content().json("[\"-user.profile\",\"-author\"]", true));
        mvc.perform(get("/fields").param("fields", "id,-title")).andExpect(status().isBadRequest());
        mvc.perform(get("/fields").param("fields", "user[-id]")).andExpect(status().isBadRequest());
        mvc.perform(get("/book").param("fields", "id,author[name")).andExpect(status().isBadRequest());
    }

    @Test
    void comparesQueryFieldsExcludingWithResponseMetadataExclusions() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(webContext).build();
        String path = "/book/limited-fields";
        for (String parentOrAll : List.of("author", "author[ALL]", "title,author")) {
            mvc.perform(get(path).param("fields", parentOrAll))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.author.name").value("Solo Author"))
                    .andExpect(jsonPath("$.author.internalNote").doesNotHaveJsonPath());
        }
        var parent = mvc.perform(get("/book").param("fields", "author"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.author.name").value("Solo Author"));
        var explicit = mvc.perform(get("/book").param("fields", "author[name,internalNote]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.author.name").value("Solo Author"));
        if (Boolean.getBoolean("fixture.responseExclusions")) {
            parent.andExpect(jsonPath("$.author.internalNote").doesNotHaveJsonPath());
            explicit.andExpect(jsonPath("$.author.internalNote").doesNotHaveJsonPath());
        } else {
            parent.andExpect(jsonPath("$.author.internalNote").value(INTERNAL_NOTE));
            explicit.andExpect(jsonPath("$.author.internalNote").value(INTERNAL_NOTE));
        }

        mvc.perform(get(path).param("fields", "author[internalNote]"))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("No selectable fields remain after exclusions"));
        mvc.perform(get(path).param("fields", "author[name,internalNote]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.author.name").value("Solo Author"))
                .andExpect(jsonPath("$.author.internalNote").doesNotHaveJsonPath());
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").value("Solo"))
                .andExpect(jsonPath("$.author").doesNotHaveJsonPath());
    }

    @Test
    void appliesQueryFieldsExcludingToTheDefaultFields() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(webContext).build();
        String path = "/book/without-title";
        for (var request : List.of(get(path), get(path).param("fields", "ALL"))) {
            mvc.perform(request)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(5))
                    .andExpect(jsonPath("$.title").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$.genre").doesNotHaveJsonPath());
        }
        mvc.perform(get("/book"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Solo"))
                .andExpect(jsonPath("$.genre[0]").value("history"));
        mvc.perform(get(path).param("fields", "title")).andExpect(status().isBadRequest());
        mvc.perform(get(path).param("fields", "id,author[name]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.title").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.author.name").value("Solo Author"));
    }

    @Test
    void paginationKeepsSpringsZeroBasedPageNumbersAndTheRequestSortForm() {
        Sort sort = Sort.by(Sort.Order.asc("title"), Sort.Order.desc("publishedAt"));
        var first = PageRequest.of(0, 10, sort);
        var empty = Pagination.of(new PageImpl<>(List.of(), first, 0), List.<Integer>of());
        assertThat(empty.getNumber()).isZero();
        assertThat(empty.getTotalPages()).isZero();
        assertThat(empty.isHasNext()).isFalse();
        assertThat(empty.isHasPrevious()).isFalse();
        assertThat(empty.getSort()).isEqualTo("title,-publishedAt");
        var last = Pagination.of(new PageImpl<>(IntStream.rangeClosed(11, 20).boxed().toList(), first.withPage(1), 20),
                List.of("eleven"));
        assertThat(last.getNumber()).isOne();
        assertThat(last.getSize()).isEqualTo(10);
        assertThat(last.getTotalElements()).isEqualTo(20);
        assertThat(last.getTotalPages()).isEqualTo(2);
        assertThat(last.isHasNext()).isFalse();
        assertThat(last.isHasPrevious()).isTrue();
        assertThat(last.getContent()).containsExactly("eleven");
        assertThat(Pagination.of(new PageImpl<>(List.of(1), PageRequest.of(0, 10), 1), List.of(1)).getSort()).isNull();
    }

    @Test
    void servesPaginationAsJsonWithZeroBasedPageNumbers() throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(webContext).build();
        mvc.perform(get("/books").param("page", "1").param("size", "2")
                        .param("sort", "title,asc").param("fields", "id,title"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true))
                .andExpect(jsonPath("$.sort").value("title"))
                .andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/books").param("page", "5").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.sort").doesNotHaveJsonPath());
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
    void keepsServiceResultsForFoundAndMissingRows() {
        assertThat(books.findByAuthorId(20L)).isNotNull();
        assertThat(books.findByAuthorId(99L)).isNull();
        assertThat(books.findByAuthorId(99L, List.of("title", "author"))).isNull();
        assertThat(authors.findWithBooksById(20L)).isNotNull();
        assertThat(authors.findWithBooksById(99L)).isNull();
        assertThat(publishers.findByNameAndRetiredAtIsNull("Library Press")).isNotNull();
        assertThat(publishers.findByNameAndRetiredAtIsNull("Unknown")).isNull();
        assertThat(publishers.findByName("Library Press")).isNotNull();
        assertThat(publishers.findByName("Unknown")).isNull();
        assertThat(publishers.findByCountryNotAndRetiredAtIsNotNull("Unknown")).isNull();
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
    void treatsAMissingOrBlankSearchTermAsNoSearch() {
        transactions.executeWithoutResult(status -> entityManager
                .createQuery("update Book b set b.title = null, b.genre = null where b.id = 4").executeUpdate());
        for (String none : java.util.Arrays.asList(null, "", "   ")) {
            assertThat(books.findAllByAuthorId(10L, none, List.of("id"), List.of("id")))
                    .as("term %s", none).extracting(BookResponse::getId).containsExactly(1L, 2L, 3L, 4L);
        }
        assertThat(books.paginationByAuthorIdPublishedAtIsNotNull(PageRequest.of(0, 10), 10L, null, List.of("id"))
                .getTotalElements()).isEqualTo(3);
        assertThat(books.findAllByAuthorId(10L, " tan ", List.of("id"), List.of("id")))
                .extracting(BookResponse::getId).containsExactly(3L);
    }

    @Test
    void matchesWildcardCharactersLiterally() {
        transactions.executeWithoutResult(status -> entityManager
                .createQuery("update Book b set b.title = '100% Atlas_!' where b.id = 2").executeUpdate());
        for (String literal : List.of("%", "_", "!", "0% A", "s_!")) {
            assertThat(books.findAllByAuthorId(10L, literal, List.of("id"), List.of("id")))
                    .as("term %s", literal).extracting(BookResponse::getId).containsExactly(2L);
        }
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
        ReflectionTestUtils.setField(author, "internalNote", INTERNAL_NOTE);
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
