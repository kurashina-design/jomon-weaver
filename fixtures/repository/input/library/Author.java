package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import java.util.List;

@Entity
public class Author {
    @Id
    private Long id;
    /* [REPOSITORY] {
        "ENTITY_GRAPH_FIELDS": ["books.publisher", "books.author"],
        "PLURALITY": [{"field": "books", "plural_field": "books", "singular_field": "book"}],
        "SERVICE_FIND_BY": [{"by_fields": ["name"]}]
    } [/REPOSITORY] */
    private String name;
    @OneToMany
    private List<Book> books;
}
