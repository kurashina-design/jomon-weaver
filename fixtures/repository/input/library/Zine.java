package example.library.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Zine {
    @Id
    @Column(name = "zine_key")
    private Long key;
    /* [REPOSITORY] {
        "SEARCHABLE_FIELDS": ["title", "summary"],
        "SERVICE_PAGINATION": [{"searchable_fields": true}],
        "PAGINATION": [
            {"identifier": true, "by_fields": ["issue"], "searchable_fields": ["summary"]},
            {"by_fields": ["issue"], "searchable_fields": ["summary"]}
        ],
        "SERVICE_PAGINATION_COMBINATIONS": [
            {"by_fields": ["title", "issue"], "searchable_fields": [false], "include_empty": false}
        ]
    } [/REPOSITORY] */
    private String title;
    private String summary;
    private Integer issue;
}
