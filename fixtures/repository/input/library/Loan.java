package example.library.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Loan {
    @Id
    private Long id;
    /* [REPOSITORY] {
        "ENTITY_GRAPH_FIELDS": false,
        "FETCH_PAGE": true,
        "BASIC_SAVE": true,
        "BASIC_FIND_ALL": false
    } [/REPOSITORY] */
    private String borrower;
}
