package example.library.repository;

import example.library.domain.Publisher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;


@Repository
public interface PublisherRepository extends JpaRepository<Publisher, Long> {

    /* {'v2_extension': 'SERVICE_FIND_ONE_BY', 'by_fields': ['name'], 'is_nulls': ['retiredAt'], 'optional': True} */
    Optional<Publisher> findByNameAndRetiredAtIsNull(String name);

    /* {'by_fields': ['catalogCode'], 'entity_graph_collection': None} */
    @Query("SELECT a FROM Publisher a WHERE a.catalogCode = :catalogCode")
    Publisher findByCatalogCode(UUID catalogCode);

    /* {'by_fields': ['country', 'name'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM Publisher a WHERE a.country = :country AND a.name = :name")
    Publisher findByCountryAndName(String country, String name);

    /* {'v2_extension': 'SERVICE_FIND_ONE_BY', 'by_not_fields': ['country'], 'is_not_nulls': ['retiredAt']} */
    Publisher findByCountryNotAndRetiredAtIsNotNull(String country);

    /* {'by_fields': ['imprint'], 'entity_graph_collection': None} */
    @Query("SELECT a FROM Publisher a WHERE a.imprint = :imprint")
    Publisher findByImprint(String imprint);

    /* {'by_fields': ['name'], 'entity_graphs': False, 'entity_graph_collection': None} */
    @Query("SELECT a FROM Publisher a WHERE a.name = :name")
    Publisher findByName(String name);

    /* {'by_not_fields': ['country'], 'is_nulls': ['retiredAt'], 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a FROM Publisher a WHERE (a.country != :country) AND (a.retiredAt IS NULL)")
    List<Publisher> findAllByCountryNotRetiredAtIsNull(String country);

    /* {'not_in_field': 'country', 'entity_graph_collection': None, 'searchable_field_length': 0} */
    @Query("SELECT a FROM Publisher a WHERE a.country NOT IN :countries")
    List<Publisher> findAllByCountryNotIn(Collection<String> countries);

}
