package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Book {
    @Id
    private Long id;
    /* [REPOSITORY] {
        "ENTITY_GRAPH_FIELDS": ["author"],
        "SEARCHABLE_FIELDS": ["title"],
        "SERVICE_FIND_BY": [{"by_fields": ["authorId"]}],
        "SERVICE_PAGINATION": [{"searchable_fields": true}]
    } [/REPOSITORY] */
    private String title;
    private Long authorId;
    @ManyToOne
    private Author author;
}
