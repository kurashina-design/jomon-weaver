package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import java.util.List;

@Entity
@lombok.Getter
public class Author {
    @Id
    private Long id;
    /* [REPOSITORY] {
        "FIND_WITH_DEPENDENCIES_BY_ID_RAW": true,
        "ENTITY_GRAPH_FIELDS": ["books.publisher", "books.author"],
        "PLURALITY": [{"field": "books", "plural_field": "books", "singular_field": "book"}],
        "SERVICE_FIND_BY": [{"by_fields": ["name"]}],
        "FIND_BY": [{"by_fields": ["penName"], "entity_graphs": ["books.author"]}, {"by_fields": ["id"]}],
        "FIND_ALL": [{"by_fields": ["penName"], "entity_graphs": ["books.publisher"], "sort": true}],
        "FIND_ALL_IN": [
            {"in_field": "penName", "entity_graphs": ["books.author"], "searchable_fields": ["name"], "sort": true}
        ]
    } [/REPOSITORY] */
    private String name;
    private String penName;
    @OneToMany(fetch = FetchType.LAZY)
    private List<Book> books;
}
