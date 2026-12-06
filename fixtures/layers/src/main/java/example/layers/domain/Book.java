package example.layers.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Book {
    @Id
    private Long id;

    /* [REPOSITORY] {
        "SERVICE_FIND_BY": [{"by_fields": ["title"]}]
    } [/REPOSITORY] */
    private String title;
}
