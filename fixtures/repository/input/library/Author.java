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
        "SERVICE_FIND_BY": [{"by_fields": ["name"]}],
        "FIND_BY": [{"by_fields": ["penName"], "entity_graphs": ["books.author"]}]
    } [/REPOSITORY] */
    private String name;
    private String penName;
    @OneToMany
    private List<Book> books;
}
