package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Publisher {
    @Id
    private Long id;
    /* [REPOSITORY] {
        "SERVICE_FIND_BY": [
            {"by_fields": ["name", "country"]},
            {"by_fields": ["name"]},
            {"by_fields": ["id"]}
        ]
    } [/REPOSITORY] */
    private String name;
    private String country;
}
