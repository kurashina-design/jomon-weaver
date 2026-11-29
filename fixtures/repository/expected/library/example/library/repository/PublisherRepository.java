package example.library.repository;

import example.library.domain.Publisher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;


@Repository
public interface PublisherRepository extends JpaRepository<Publisher, Long> {

    /* {'v2_extension': 'SERVICE_FIND_ONE_BY', 'by_fields': ['name'], 'is_nulls': ['retiredAt'], 'optional': True} */
    Optional<Publisher> findByNameAndRetiredAtIsNull(String name);

    /* {'by_fields': ['country', 'name'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM Publisher a WHERE a.country = :country AND a.name = :name")
    Publisher findByCountryAndName(String country, String name);

    /* {'v2_extension': 'SERVICE_FIND_ONE_BY', 'by_not_fields': ['country'], 'is_not_nulls': ['retiredAt']} */
    Publisher findByCountryNotAndRetiredAtIsNotNull(String country);

    /* {'by_fields': ['name'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM Publisher a WHERE a.name = :name")
    Publisher findByName(String name);

}
