package example.library.domain;

import jakarta.persistence.Entity;

@Entity
/* [REPOSITORY] {
    "SERVICE_FIND_BY": [{"by_fields": ["label"]}],
    "SEARCHABLE_FIELDS": true,
    "SEARCHABLE_FIELDS_OPTIONS": {"exclusion": ["zone"]},
    "SERVICE_PAGINATION": [{"searchable_fields": true}]
} [/REPOSITORY] */
public class CollectionShelf extends AbstractNamedRecord {
    private String zone;
    private String aisle;
}
