package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Book {
    @Id
    private Long id;
    /* [REPOSITORY] {
        "ENTITY_GRAPH_FIELDS": ["publisher", "author"],
        "SEARCHABLE_FIELDS": ["title", "genre"],
        "SERVICE_FIND_BY": [{"by_fields": ["authorId"]}],
        "SERVICE_FIND_ALL": [
            {"by_fields": ["authorId"], "searchable_fields": true, "sort": true}
        ],
        "SERVICE_FIND_ALL_IN": [{"in_field": "authorId", "sort": true}],
        "SERVICE_PAGINATION": [{
            "by_fields": ["authorId"],
            "is_not_nulls": ["publishedAt"],
            "searchable_fields": true
        }, {"by_fields": ["title"], "searchable_fields": true},
           {"by_fields": ["genre"], "searchable_fields": true}]
    } [/REPOSITORY] */
    private String title;
    private String genre;
    private Long authorId;
    private String publishedAt;
    @ManyToOne
    private Author author;
    @ManyToOne
    private Publisher publisher;
}
