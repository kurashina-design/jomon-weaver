package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

@Entity
public class Publisher {
    @Id
    private Long id;
    /* [REPOSITORY] {
        "FIND_BY": [{"by_fields": ["imprint"]}, {"by_fields": ["catalogCode"]}],
        "SERVICE_FIND_BY": [
            {"by_fields": ["name", "country"]},
            {"by_fields": ["name"], "is_nulls": ["retiredAt"], "optional": false},
            {"by_fields": ["id"]}
        ],
        "SERVICE_FIND_ONE_BY": [
            {"by_fields": ["name"], "is_nulls": ["retiredAt"], "optional": true},
            {"by_not_fields": ["country"], "is_not_nulls": ["retiredAt"]}
        ],
        "FIND_ALL": [{"by_not_fields": ["country"], "is_nulls": ["retiredAt"]}],
        "FIND_ALL_IN": [{"not_in_field": "country"}]
    } [/REPOSITORY] */
    private String name;
    private String country;
    private String retiredAt;
    private String imprint;
    private UUID catalogCode;
}
