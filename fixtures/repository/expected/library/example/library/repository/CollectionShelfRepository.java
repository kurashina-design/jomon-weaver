package example.library.repository;

import example.library.domain.CollectionShelf;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


@Repository
public interface CollectionShelfRepository extends JpaRepository<CollectionShelf, Long> {

    /* {'by_fields': ['label'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM CollectionShelf a WHERE a.label = :label")
    CollectionShelf findByLabel(String label);

    /* {'identifier': False, 'searchable_fields': ['aisle', 'zone', 'label'], 'entity_graph_collection': None, 'searchable_field_length': 3} */
    @Query("SELECT a FROM CollectionShelf a WHERE a.aisle LIKE CONCAT('%', :aisle, '%') OR a.zone LIKE CONCAT('%', :zone, '%') OR a.label LIKE CONCAT('%', :label, '%')")
    Page<CollectionShelf> fetchPage(Pageable pageable, String aisle, String zone, String label);

    /* {'identifier': True, 'searchable_fields': ['aisle', 'zone', 'label'], 'entity_graph_collection': None, 'searchable_field_length': 3} */
    @Query("SELECT a.id FROM CollectionShelf a WHERE a.aisle LIKE CONCAT('%', :aisle, '%') OR a.zone LIKE CONCAT('%', :zone, '%') OR a.label LIKE CONCAT('%', :label, '%')")
    Page<Long> fetchPageOfIds(Pageable pageable, String aisle, String zone, String label);

}
