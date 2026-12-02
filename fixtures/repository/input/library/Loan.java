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
        "BASIC_SAVE_ALL": true,
        "SHARED_SERVICE": true,
        "BASIC_FIND_ALL": false,
        "EXISTS_BY": [{"by_fields": ["borrower"]}],
        "COUNT_BY": [{"is_not_nulls": ["borrower"]}],
        "DELETE_BY": [{"is_nulls": ["borrower"]}],
        "FIND_ONE_BY": [{"by_fields": ["borrower"], "optional": true}],
        "FIND_FIRST_BY": [{"order_by": [{"field": "id", "direction": "desc"}], "optional": true}],
        "MAX": [{"number_field": "id", "by_fields": ["borrower"]}]
    } [/REPOSITORY] */
    private String borrower;
}
