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

    Optional<Publisher> findByNameAndRetiredAtIsNull(String name);

    @Query("SELECT a FROM Publisher a WHERE a.catalogCode = :catalogCode")
    Publisher findByCatalogCode(UUID catalogCode);

    @Query("SELECT a FROM Publisher a WHERE a.country = :country AND a.name = :name")
    Publisher findByCountryAndName(String country, String name);

    Publisher findByCountryNotAndRetiredAtIsNotNull(String country);

    @Query("SELECT a FROM Publisher a WHERE a.imprint = :imprint")
    Publisher findByImprint(String imprint);

    @Query("SELECT a FROM Publisher a WHERE a.name = :name")
    Publisher findByName(String name);

    @Query("SELECT a FROM Publisher a WHERE (a.country != :country) AND (a.retiredAt IS NULL)")
    List<Publisher> findAllByCountryNotRetiredAtIsNull(String country);

    @Query("SELECT a FROM Publisher a WHERE a.country NOT IN :countries")
    List<Publisher> findAllByCountryNotIn(Collection<String> countries);

}
