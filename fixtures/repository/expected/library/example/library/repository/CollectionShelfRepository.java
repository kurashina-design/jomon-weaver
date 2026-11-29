package example.library.repository;

import example.library.domain.CollectionShelf;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


@Repository
public interface CollectionShelfRepository extends JpaRepository<CollectionShelf, Long> {

    /* {'by_fields': ['label'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM CollectionShelf a WHERE a.label = :label")
    CollectionShelf findByLabel(String label);

}
