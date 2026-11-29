package example.library.repository;

import example.library.domain.Publisher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


@Repository
public interface PublisherRepository extends JpaRepository<Publisher, Long> {

    /* {'by_fields': ['country', 'name'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM Publisher a WHERE a.country = :country AND a.name = :name")
    Publisher findByCountryAndName(String country, String name);

    /* {'by_fields': ['name'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM Publisher a WHERE a.name = :name")
    Publisher findByName(String name);

}
