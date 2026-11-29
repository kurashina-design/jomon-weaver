package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Zine {
    @Id
    private Long key;
    /* [REPOSITORY] {
        "SEARCHABLE_FIELDS": ["title", "summary"],
        "SERVICE_PAGINATION": [{"searchable_fields": true}]
    } [/REPOSITORY] */
    private String title;
    private String summary;
}
